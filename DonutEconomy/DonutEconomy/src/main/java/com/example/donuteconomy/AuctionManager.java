package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class AuctionManager {
    public record Listing(String id, UUID seller, String sellerName, double price, ItemStack item, long expires) {}

    private final DonutEconomy plugin;
    private final File file;
    private final Map<String, Listing> listings = new LinkedHashMap<>();
    private final Map<UUID, List<ItemStack>> pending = new HashMap<>();

    public AuctionManager(DonutEconomy plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "auctions.yml");
    }

    // ---------- persistence ----------

    public void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection ls = y.getConfigurationSection("listings");
        if (ls != null) {
            for (String id : ls.getKeys(false)) {
                ItemStack item = ls.getItemStack(id + ".item");
                String seller = ls.getString(id + ".seller");
                if (item == null || seller == null) continue;
                try {
                    listings.put(id, new Listing(id, UUID.fromString(seller), ls.getString(id + ".seller-name", "?"),
                            ls.getDouble(id + ".price"), item, ls.getLong(id + ".expires")));
                } catch (IllegalArgumentException ignored) { }
            }
        }
        ConfigurationSection ps = y.getConfigurationSection("pending");
        if (ps != null) {
            for (String u : ps.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(u);
                    List<ItemStack> list = new ArrayList<>();
                    for (Object o : ps.getList(u, List.of())) if (o instanceof ItemStack s) list.add(s);
                    if (!list.isEmpty()) pending.put(id, list);
                } catch (IllegalArgumentException ignored) { }
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Listing l : listings.values()) {
            String p = "listings." + l.id();
            y.set(p + ".seller", l.seller().toString());
            y.set(p + ".seller-name", l.sellerName());
            y.set(p + ".price", l.price());
            y.set(p + ".expires", l.expires());
            y.set(p + ".item", l.item());
        }
        for (Map.Entry<UUID, List<ItemStack>> e : pending.entrySet())
            if (!e.getValue().isEmpty()) y.set("pending." + e.getKey(), e.getValue());
        try { y.save(file); }
        catch (IOException ex) { plugin.getLogger().severe("Could not save auctions.yml: " + ex.getMessage()); }
    }

    // ---------- queries ----------

    /** Newest first. */
    public List<Listing> all() {
        List<Listing> list = new ArrayList<>(listings.values());
        list.sort((a, b) -> Long.compare(b.expires(), a.expires()));
        return list;
    }

    public int countBy(UUID id) {
        int n = 0;
        for (Listing l : listings.values()) if (l.seller().equals(id)) n++;
        return n;
    }

    public int pendingCount(UUID id) { return pending.getOrDefault(id, List.of()).size(); }

    // ---------- actions ----------

    public boolean create(Player p, double price) {
        FileConfiguration c = plugin.getConfig();
        Lang lang = plugin.lang();
        EconomyManager eco = plugin.economy();
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) { lang.send(p, "ah-no-item"); return false; }

        double min = c.getDouble("auction.min-price", 1), max = c.getDouble("auction.max-price", 1e12);
        if (price < min || price > max) {
            lang.send(p, "ah-price-range", "min", eco.format(Currency.MONEY, min), "max", eco.format(Currency.MONEY, max));
            return false;
        }
        int maxListings = c.getInt("auction.max-listings", 5);
        if (countBy(p.getUniqueId()) >= maxListings) { lang.send(p, "ah-max-listings", "max", maxListings); return false; }

        long duration = (long) (c.getDouble("auction.duration-hours", 48) * 3600_000L);
        String id = UUID.randomUUID().toString().substring(0, 8);
        ItemStack stored = hand.clone();
        p.getInventory().setItemInMainHand(null);
        listings.put(id, new Listing(id, p.getUniqueId(), p.getName(), price, stored, System.currentTimeMillis() + duration));
        save();
        lang.send(p, "ah-listed", "item", Util.itemName(stored), "amount", stored.getAmount(), "price", eco.format(Currency.MONEY, price));
        return true;
    }

    public boolean buy(Player buyer, String id) {
        Lang lang = plugin.lang();
        EconomyManager eco = plugin.economy();
        Listing l = listings.get(id);
        if (l == null) { lang.send(buyer, "ah-gone"); return false; }
        if (l.seller().equals(buyer.getUniqueId())) { lang.send(buyer, "ah-own"); return false; }
        if (!eco.take(Currency.MONEY, buyer.getUniqueId(), l.price())) {
            lang.send(buyer, "not-enough", "currency", eco.name(Currency.MONEY));
            return false;
        }
        listings.remove(id);
        double tax = plugin.getConfig().getDouble("auction.sale-tax-percent", 5);
        double payout = Util.round2(l.price() * (1 - tax / 100.0));
        eco.give(Currency.MONEY, l.seller(), payout);
        Util.give(buyer, l.item().clone());
        save();
        eco.save();

        String name = Util.itemName(l.item());
        lang.send(buyer, "ah-bought", "item", name, "amount", l.item().getAmount(), "price", eco.format(Currency.MONEY, l.price()));
        Player seller = Bukkit.getPlayer(l.seller());
        if (seller != null)
            lang.send(seller, "ah-sold", "item", name, "amount", l.item().getAmount(), "buyer", buyer.getName(),
                    "price", eco.format(Currency.MONEY, payout));
        return true;
    }

    public boolean cancel(Player p, String id) {
        Listing l = listings.get(id);
        if (l == null || !l.seller().equals(p.getUniqueId())) return false;
        listings.remove(id);
        Util.give(p, l.item().clone());
        save();
        return true;
    }

    /** Moves expired listings into the seller's collect box. */
    public void expire() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        Iterator<Listing> it = listings.values().iterator();
        while (it.hasNext()) {
            Listing l = it.next();
            if (l.expires() > now) continue;
            it.remove();
            pending.computeIfAbsent(l.seller(), k -> new ArrayList<>()).add(l.item());
            changed = true;
            Player seller = Bukkit.getPlayer(l.seller());
            if (seller != null) plugin.lang().send(seller, "ah-expired");
        }
        if (changed) save();
    }

    /** Gives back as much pending stuff as fits. Returns how many stacks were handed over. */
    public int collect(Player p) {
        List<ItemStack> list = pending.get(p.getUniqueId());
        if (list == null || list.isEmpty()) return 0;
        int given = 0;
        ListIterator<ItemStack> it = list.listIterator();
        while (it.hasNext()) {
            Map<Integer, ItemStack> left = p.getInventory().addItem(it.next());
            if (left.isEmpty()) { it.remove(); given++; }
            else { it.set(left.values().iterator().next()); break; }
        }
        if (list.isEmpty()) pending.remove(p.getUniqueId());
        save();
        return given;
    }
}
