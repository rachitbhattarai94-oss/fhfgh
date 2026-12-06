package com.example.donuteconomy;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Paged auction house. Click to buy (with confirmation), right-click your own listing to cancel. */
public final class AhGui extends Gui {
    private static final int PER_PAGE = 45;

    private final Player viewer;
    private final int page;
    private final int pages;
    private final List<AuctionManager.Listing> shown = new ArrayList<>();

    public AhGui(DonutEconomy plugin, Player viewer, int page) {
        super(plugin);
        this.viewer = viewer;
        FileConfiguration c = plugin.getConfig();
        Lang lang = plugin.lang();

        List<AuctionManager.Listing> all = plugin.auctions().all();
        this.pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        this.page = Math.max(0, Math.min(page, pages - 1));

        inv = Bukkit.createInventory(this, 54,
                lang.component(c.getString("auction.title", "Auction House"), "page", this.page + 1, "pages", pages));

        int start = this.page * PER_PAGE, end = Math.min(all.size(), start + PER_PAGE);
        for (int i = start; i < end; i++) {
            AuctionManager.Listing l = all.get(i);
            inv.setItem(shown.size(), display(plugin, l, l.seller().equals(viewer.getUniqueId())));
            shown.add(l);
        }

        ItemStack filler = item(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "), null);
        for (int s = 45; s < 54; s++) inv.setItem(s, filler);
        if (this.page > 0) inv.setItem(45, item(Material.ARROW, lang.component(c.getString("auction.buttons.previous", "Previous")), null));
        if (this.page < pages - 1) inv.setItem(53, item(Material.ARROW, lang.component(c.getString("auction.buttons.next", "Next")), null));
        inv.setItem(49, item(Material.BOOK, lang.component(c.getString("auction.buttons.page", "Page {page}/{pages}"),
                "page", this.page + 1, "pages", pages), null));
    }

    static ItemStack display(DonutEconomy plugin, AuctionManager.Listing l, boolean own) {
        ItemStack it = l.item().clone();
        ItemMeta meta = it.getItemMeta();
        List<Component> lore = meta.hasLore() && meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        lore.addAll(plugin.lang().list(plugin.getConfig().getStringList(own ? "auction.lore-own" : "auction.lore"),
                "price", plugin.economy().format(Currency.MONEY, l.price()),
                "seller", l.sellerName(),
                "time", Util.timeLeft(l.expires() - System.currentTimeMillis())));
        meta.lore(lore);
        it.setItemMeta(meta);
        return it;
    }

    @Override
    public void click(InventoryClickEvent e) {
        e.setCancelled(true);
        if (e.getClickedInventory() != inv) return;
        int slot = e.getSlot();

        if (slot == 45 && page > 0) { later(() -> viewer.openInventory(new AhGui(plugin, viewer, page - 1).getInventory())); return; }
        if (slot == 53 && page < pages - 1) { later(() -> viewer.openInventory(new AhGui(plugin, viewer, page + 1).getInventory())); return; }
        if (slot < 0 || slot >= shown.size()) return;

        AuctionManager.Listing l = shown.get(slot);
        if (l.seller().equals(viewer.getUniqueId())) {
            if (e.isRightClick()) {
                if (plugin.auctions().cancel(viewer, l.id())) plugin.lang().send(viewer, "ah-cancelled");
                later(() -> viewer.openInventory(new AhGui(plugin, viewer, page).getInventory()));
            } else {
                plugin.lang().send(viewer, "ah-right-click-cancel");
            }
            return;
        }
        later(() -> viewer.openInventory(new Confirm(plugin, viewer, l, page).getInventory()));
    }

    /** "Are you sure?" screen. */
    public static final class Confirm extends Gui {
        private final Player viewer;
        private final AuctionManager.Listing listing;
        private final int page;

        public Confirm(DonutEconomy plugin, Player viewer, AuctionManager.Listing listing, int page) {
            super(plugin);
            this.viewer = viewer;
            this.listing = listing;
            this.page = page;
            FileConfiguration c = plugin.getConfig();
            Lang lang = plugin.lang();
            inv = Bukkit.createInventory(this, 27, lang.component(c.getString("auction.confirm-title", "Confirm")));
            inv.setItem(13, display(plugin, listing, false));
            inv.setItem(11, item(Material.LIME_STAINED_GLASS_PANE, lang.component(c.getString("auction.buttons.confirm", "Confirm")), null));
            inv.setItem(15, item(Material.RED_STAINED_GLASS_PANE, lang.component(c.getString("auction.buttons.cancel", "Cancel")), null));
        }

        @Override
        public void click(InventoryClickEvent e) {
            e.setCancelled(true);
            if (e.getClickedInventory() != inv) return;
            if (e.getSlot() == 11) {
                later(() -> { plugin.auctions().buy(viewer, listing.id()); viewer.closeInventory(); });
            } else if (e.getSlot() == 15) {
                later(() -> viewer.openInventory(new AhGui(plugin, viewer, page).getInventory()));
            }
        }
    }
}
