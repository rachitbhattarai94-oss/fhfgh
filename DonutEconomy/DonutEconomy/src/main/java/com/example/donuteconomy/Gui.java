package com.example.donuteconomy;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** Base class for every menu. Menus are locked by default (clicks cancelled). */
public abstract class Gui implements InventoryHolder {
    protected final DonutEconomy plugin;
    protected Inventory inv;

    protected Gui(DonutEconomy plugin) { this.plugin = plugin; }

    @Override public Inventory getInventory() { return inv; }

    public void click(InventoryClickEvent e) { e.setCancelled(true); }
    public boolean allowsDrag() { return false; }
    public void close(InventoryCloseEvent e) { }

    /** Run next tick (safe way to open/close inventories from a click handler). */
    protected void later(Runnable r) { Bukkit.getScheduler().runTask(plugin, r); }

    protected static ItemStack item(Material m, Component name, List<Component> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (name != null) meta.displayName(name);
        if (lore != null && !lore.isEmpty()) meta.lore(lore);
        meta.addItemFlags(ItemFlag.values());
        it.setItemMeta(meta);
        return it;
    }
}
