package com.example.donuteconomy;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** category == null -> main menu, otherwise the item list of that category. */
public final class ShopGui extends Gui {
    private record Entry(Material mat, double price, Currency cur) {}

    private final String category;
    private final Map<Integer, String> categorySlots = new HashMap<>();
    private final Map<Integer, Entry> entries = new HashMap<>();

    public ShopGui(DonutEconomy plugin, String category) {
        super(plugin);
        this.category = category;
        if (category == null) buildMain(); else buildCategory();
    }

    private void buildMain() {
        FileConfiguration c = plugin.getConfig();
        Lang lang = plugin.lang();
        int rows = Math.max(1, Math.min(6, c.getInt("shop.rows", 3)));
        inv = Bukkit.createInventory(this, rows * 9, lang.component(c.getString("shop.title", "Shop")));
        ConfigurationSection cats = c.getConfigurationSection("shop.categories");
        if (cats == null) return;
        for (String key : cats.getKeys(false)) {
            ConfigurationSection s = cats.getConfigurationSection(key);
            if (s == null) continue;
            int slot = s.getInt("slot", -1);
            if (slot < 0 || slot >= inv.getSize()) continue;
            Material icon = Material.matchMaterial(s.getString("icon", "CHEST"));
            if (icon == null) icon = Material.CHEST;
            inv.setItem(slot, item(icon, lang.component(s.getString("name", key)), lang.list(s.getStringList("lore"))));
            categorySlots.put(slot, key);
        }
    }

    private void buildCategory() {
        FileConfiguration c = plugin.getConfig();
        Lang lang = plugin.lang();
        EconomyManager eco = plugin.economy();
        ConfigurationSection s = c.getConfigurationSection("shop.categories." + category);
        String title = s == null ? "Shop" : s.getString("title", s.getString("name", category));
        inv = Bukkit.createInventory(this, 54, lang.component(title));
        ConfigurationSection items = s == null ? null : s.getConfigurationSection("items");
        int slot = 0;
        if (items != null) {
            for (String key : items.getKeys(false)) {
                if (slot >= 45) break;
                Material m = Material.matchMaterial(key);
                if (m == null) { plugin.getLogger().warning("Shop: unknown material " + key); continue; }
                double price = items.getDouble(key + ".price");
                Currency cur = Currency.parse(items.getString(key + ".currency", "money"));
                if (cur == null) cur = Currency.MONEY;
                List<Component> lore = lang.list(c.getStringList("shop.lore"),
                        "price", eco.format(cur, price), "price64", eco.format(cur, price * 64));
                inv.setItem(slot, item(m, null, lore));
                entries.put(slot++, new Entry(m, price, cur));
            }
        }
        inv.setItem(49, item(Material.ARROW, lang.component(c.getString("shop.back-name", "Back")), null));
    }

    @Override
    public void click(InventoryClickEvent e) {
        e.setCancelled(true);
        if (e.getClickedInventory() != inv) return;
        Player p = (Player) e.getWhoClicked();
        int slot = e.getSlot();

        if (category == null) {
            String key = categorySlots.get(slot);
            if (key != null) later(() -> p.openInventory(new ShopGui(plugin, key).getInventory()));
            return;
        }
        if (slot == 49) { later(() -> p.openInventory(new ShopGui(plugin, null).getInventory())); return; }

        Entry en = entries.get(slot);
        if (en == null) return;
        int qty = e.isShiftClick() ? 64 : 1;
        double cost = en.price() * qty;
        EconomyManager eco = plugin.economy();
        if (!eco.take(en.cur(), p.getUniqueId(), cost)) {
            plugin.lang().send(p, "not-enough", "currency", eco.name(en.cur()));
            return;
        }
        Util.give(p, new ItemStack(en.mat(), qty));
        plugin.lang().send(p, "shop-bought", "qty", qty, "item", Util.pretty(en.mat()), "price", eco.format(en.cur(), cost));
    }
}
