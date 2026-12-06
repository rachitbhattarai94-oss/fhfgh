package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Drop items in, close the menu, get paid. Unsellable items are handed back. */
public final class SellGui extends Gui {
    private final Player player;

    public SellGui(DonutEconomy plugin, Player player) {
        super(plugin);
        this.player = player;
        int rows = Math.max(1, Math.min(6, plugin.getConfig().getInt("sell.gui-rows", 5)));
        inv = Bukkit.createInventory(this, rows * 9,
                plugin.lang().component(plugin.getConfig().getString("sell.gui-title", "Sell")));
    }

    @Override public void click(InventoryClickEvent e) { /* free-for-all: players move items in/out */ }
    @Override public boolean allowsDrag() { return true; }

    @Override
    public void close(InventoryCloseEvent e) {
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemStack it : inv.getContents()) if (it != null && !it.getType().isAir()) stacks.add(it);
        inv.clear();
        sell(plugin, player, stacks);
    }

    static double value(DonutEconomy plugin, ItemStack it) {
        if (it == null || it.getType().isAir() || it.hasItemMeta()) return 0;   // only plain items sell
        return plugin.getConfig().getDouble("sell.prices." + it.getType().name(), 0)
                * plugin.getConfig().getDouble("sell.multiplier", 1.0) * it.getAmount();
    }

    /** Sells every sellable stack, gives the rest back, pays the player. */
    static void sell(DonutEconomy plugin, Player p, List<ItemStack> stacks) {
        double total = 0;
        int count = 0;
        List<ItemStack> back = new ArrayList<>();
        for (ItemStack it : stacks) {
            double v = value(plugin, it);
            if (v > 0) { total += v; count += it.getAmount(); }
            else back.add(it);
        }
        for (ItemStack it : back) Util.give(p, it);
        EconomyManager eco = plugin.economy();
        if (total > 0) {
            eco.give(Currency.MONEY, p.getUniqueId(), Util.round2(total));
            plugin.lang().send(p, "sell-success", "count", count, "amount", eco.format(Currency.MONEY, total));
        } else {
            plugin.lang().send(p, "sell-nothing");
        }
    }
}
