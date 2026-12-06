package com.example.donuteconomy;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

public final class GuiCommands {
    private GuiCommands() {}

    /** /sell  (GUI)   /sell hand   /sell all */
    static final class Sell extends BaseCommand {
        Sell(DonutEconomy p) { super(p, "sell", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            Player p = player(s);
            if (p == null) return;
            String sub = a.length > 0 ? a[0].toLowerCase() : "";
            PlayerInventory inv = p.getInventory();
            switch (sub) {
                case "hand" -> {
                    ItemStack hand = inv.getItemInMainHand();
                    if (hand.getType().isAir()) { lang().send(p, "sell-nothing"); return; }
                    inv.setItemInMainHand(null);
                    SellGui.sell(plugin, p, List.of(hand));
                }
                case "all" -> {
                    List<ItemStack> sellable = new ArrayList<>();
                    ItemStack[] contents = inv.getStorageContents();
                    for (int i = 0; i < contents.length; i++) {
                        if (SellGui.value(plugin, contents[i]) > 0) { sellable.add(contents[i]); inv.setItem(i, null); }
                    }
                    SellGui.sell(plugin, p, sellable);
                }
                default -> p.openInventory(new SellGui(plugin, p).getInventory());
            }
        }
        @Override protected List<String> tab(CommandSender s, String[] a) {
            return a.length == 1 ? match(List.of("hand", "all"), a[0]) : List.of();
        }
    }

    static final class Shop extends BaseCommand {
        Shop(DonutEconomy p) { super(p, "shop", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            Player p = player(s);
            if (p == null) return;
            p.openInventory(new ShopGui(plugin, null).getInventory());
        }
    }

    /** /ah   /ah sell <price>   /ah collect */
    static final class Auction extends BaseCommand {
        Auction(DonutEconomy p) { super(p, "auction", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            Player p = player(s);
            if (p == null) return;
            if (a.length == 0) { p.openInventory(new AhGui(plugin, p, 0).getInventory()); return; }
            switch (a[0].toLowerCase()) {
                case "sell", "list" -> {
                    if (a.length < 2) { usage(s, "/" + label + " sell <price>"); return; }
                    OptionalDouble price = Util.parseAmount(a[1]);
                    if (price.isEmpty() || price.getAsDouble() <= 0) { lang().send(p, "invalid-amount"); return; }
                    plugin.auctions().create(p, Util.round2(price.getAsDouble()));
                }
                case "collect" -> {
                    int n = plugin.auctions().collect(p);
                    if (n > 0) lang().send(p, "ah-collected", "count", n);
                    else lang().send(p, "ah-nothing-to-collect");
                }
                default -> usage(s, "/" + label + " [sell <price> | collect]");
            }
        }
        @Override protected List<String> tab(CommandSender s, String[] a) {
            return a.length == 1 ? match(List.of("sell", "collect"), a[0]) : List.of();
        }
    }
}
