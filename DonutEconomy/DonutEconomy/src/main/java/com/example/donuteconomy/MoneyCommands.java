package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;

public final class MoneyCommands {
    private MoneyCommands() {}

    /** Shared by /pay and /shards pay. */
    static void transfer(DonutEconomy plugin, Player p, String targetName, String amtText, Currency cur) {
        Lang lang = plugin.lang();
        EconomyManager eco = plugin.economy();
        UUID target = eco.findUuid(targetName).orElse(null);
        if (target == null) { lang.send(p, "player-not-found", "player", targetName); return; }
        if (target.equals(p.getUniqueId())) { lang.send(p, "pay-self"); return; }
        OptionalDouble parsed = Util.parseAmount(amtText);
        if (parsed.isEmpty() || parsed.getAsDouble() <= 0) { lang.send(p, "invalid-amount"); return; }
        double amt = cur == Currency.SHARDS ? Math.floor(parsed.getAsDouble()) : Util.round2(parsed.getAsDouble());
        double min = cur == Currency.MONEY ? plugin.getConfig().getDouble("pay.minimum", 1) : 1;
        if (amt < min) { lang.send(p, "pay-minimum", "amount", eco.format(cur, min)); return; }
        if (!eco.take(cur, p.getUniqueId(), amt)) { lang.send(p, "not-enough", "currency", eco.name(cur)); return; }
        eco.give(cur, target, amt);
        lang.send(p, "pay-sent", "amount", eco.format(cur, amt), "player", eco.nameOf(target));
        Player online = Bukkit.getPlayer(target);
        if (online != null) lang.send(online, "pay-received", "amount", eco.format(cur, amt), "player", p.getName());
    }

    private static void showBalance(BaseCommand cmd, CommandSender s, String[] a, Currency cur, String selfKey, String otherKey) {
        if (a.length == 0) {
            Player p = cmd.player(s);
            if (p == null) return;
            cmd.lang().send(s, selfKey, "amount", cmd.eco().format(cur, cmd.eco().get(cur, p.getUniqueId())));
            return;
        }
        UUID id = cmd.eco().findUuid(a[0]).orElse(null);
        if (id == null) { cmd.lang().send(s, "player-not-found", "player", a[0]); return; }
        cmd.lang().send(s, otherKey, "player", cmd.eco().nameOf(id), "amount", cmd.eco().format(cur, cmd.eco().get(cur, id)));
    }

    // ------------------------------------------------------------------

    static final class Balance extends BaseCommand {
        Balance(DonutEconomy p) { super(p, "balance", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            showBalance(this, s, a, Currency.MONEY, "balance-self", "balance-other");
        }
        @Override protected List<String> tab(CommandSender s, String[] a) {
            return a.length == 1 ? match(online(), a[0]) : List.of();
        }
    }

    static final class Pay extends BaseCommand {
        Pay(DonutEconomy p) { super(p, "pay", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            Player p = player(s);
            if (p == null) return;
            if (a.length < 2) { usage(s, "/" + label + " <player> <amount>"); return; }
            transfer(plugin, p, a[0], a[1], Currency.MONEY);
        }
        @Override protected List<String> tab(CommandSender s, String[] a) {
            return a.length == 1 ? match(online(), a[0]) : List.of();
        }
    }

    static final class Baltop extends BaseCommand {
        Baltop(DonutEconomy p) { super(p, "baltop", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            List<Map.Entry<UUID, EconomyManager.Account>> top = eco().top(plugin.getConfig().getInt("baltop.size", 10));
            if (top.isEmpty()) { lang().send(s, "baltop-empty"); return; }
            lang().send(s, "baltop-header");
            int rank = 1;
            for (Map.Entry<UUID, EconomyManager.Account> e : top)
                lang().send(s, "baltop-line", "rank", rank++, "player", e.getValue().name,
                        "amount", eco().format(Currency.MONEY, e.getValue().money));
        }
    }

    static final class Shards extends BaseCommand {
        Shards(DonutEconomy p) { super(p, "shards", "donuteconomy.use"); }

        @Override protected void run(CommandSender s, String label, String[] a) {
            if (a.length > 0 && a[0].equalsIgnoreCase("pay")) {
                Player p = player(s);
                if (p == null) return;
                if (a.length < 3) { usage(s, "/" + label + " pay <player> <amount>"); return; }
                transfer(plugin, p, a[1], a[2], Currency.SHARDS);
                return;
            }
            showBalance(this, s, a, Currency.SHARDS, "shards-self", "shards-other");
        }
        @Override protected List<String> tab(CommandSender s, String[] a) {
            if (a.length == 1) {
                List<String> opts = new ArrayList<>(online());
                opts.add("pay");
                return match(opts, a[0]);
            }
            if (a.length == 2 && a[0].equalsIgnoreCase("pay")) return match(online(), a[1]);
            return List.of();
        }
    }
}
