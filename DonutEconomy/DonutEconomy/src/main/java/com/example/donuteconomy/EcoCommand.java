package com.example.donuteconomy;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * Admin command:
 *   /eco give|take|set <money|shards> <player> <amount>
 *   /eco name <money|shards> <name>        -> rename a currency
 *   /eco symbol <money|shards> <symbol>
 *   /eco cmdname <commandkey> <newname>    -> rename a command
 *   /eco config get|set <path> [value]     -> change ANY config value
 *   /eco reload
 */
public final class EcoCommand extends BaseCommand {
    public EcoCommand(DonutEconomy p) { super(p, "eco", "donuteconomy.admin"); }

    private void help(CommandSender s, String label) { lang().send(s, "eco-help", "label", label); }

    @Override
    protected void run(CommandSender s, String label, String[] a) {
        if (a.length == 0) { help(s, label); return; }
        switch (a[0].toLowerCase()) {
            case "give", "take", "set" -> balanceOp(s, label, a);
            case "reload" -> { plugin.reloadAll(); lang().send(s, "eco-reloaded"); }
            case "name" -> currencyField(s, label, a, "name");
            case "symbol" -> currencyField(s, label, a, "symbol");
            case "cmdname" -> cmdName(s, label, a);
            case "config" -> config(s, label, a);
            default -> help(s, label);
        }
    }

    private void balanceOp(CommandSender s, String label, String[] a) {
        if (a.length < 4) { help(s, label); return; }
        Currency cur = Currency.parse(a[1]);
        if (cur == null) { help(s, label); return; }
        UUID id = eco().findUuid(a[2]).orElse(null);
        if (id == null) { lang().send(s, "player-not-found", "player", a[2]); return; }
        OptionalDouble amt = Util.parseAmount(a[3]);
        if (amt.isEmpty() || amt.getAsDouble() < 0) { lang().send(s, "invalid-amount"); return; }
        double v = amt.getAsDouble();
        String formatted = eco().format(cur, v);
        switch (a[0].toLowerCase()) {
            case "give" -> { eco().give(cur, id, v); lang().send(s, "eco-given", "amount", formatted, "player", eco().nameOf(id)); }
            case "take" -> { eco().set(cur, id, eco().get(cur, id) - v); lang().send(s, "eco-taken", "amount", formatted, "player", eco().nameOf(id)); }
            default -> { eco().set(cur, id, v); lang().send(s, "eco-set", "amount", formatted, "player", eco().nameOf(id)); }
        }
    }

    private void currencyField(CommandSender s, String label, String[] a, String field) {
        if (a.length < 3) { help(s, label); return; }
        Currency cur = Currency.parse(a[1]);
        if (cur == null) { help(s, label); return; }
        setConfig(s, "currency." + cur.id + "." + field, String.join(" ", Arrays.copyOfRange(a, 2, a.length)));
    }

    private void cmdName(CommandSender s, String label, String[] a) {
        if (a.length < 3) { help(s, label); return; }
        ConfigurationSection cmds = plugin.getConfig().getConfigurationSection("commands");
        if (cmds == null || !cmds.isConfigurationSection(a[1]) || !a[2].matches("[A-Za-z0-9_-]+")) {
            lang().send(s, "eco-bad-command");
            return;
        }
        setConfig(s, "commands." + a[1] + ".name", a[2].toLowerCase());
    }

    private void config(CommandSender s, String label, String[] a) {
        if (a.length < 3) { help(s, label); return; }
        if (a[1].equalsIgnoreCase("get")) {
            s.sendMessage(Component.text(a[2] + " = " + plugin.getConfig().get(a[2])));
        } else if (a[1].equalsIgnoreCase("set") && a.length >= 4) {
            setConfig(s, a[2], String.join(" ", Arrays.copyOfRange(a, 3, a.length)));
        } else {
            help(s, label);
        }
    }

    private void setConfig(CommandSender s, String path, String value) {
        plugin.getConfig().set(path, parseValue(value));
        plugin.saveConfig();
        plugin.reloadAll();
        lang().send(s, "eco-updated", "path", path, "value", value);
    }

    private static Object parseValue(String v) {
        try {
            if (v.equalsIgnoreCase("true")) return true;
            if (v.equalsIgnoreCase("false")) return false;
            if (v.matches("-?\\d+")) {
                long l = Long.parseLong(v);
                return (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) ? (Object) (int) l : (Object) l;
            }
            if (v.matches("-?\\d*\\.\\d+")) return Double.parseDouble(v);
        } catch (NumberFormatException ignored) { }
        return v;
    }

    @Override
    protected List<String> tab(CommandSender s, String[] a) {
        FileConfiguration c = plugin.getConfig();
        if (a.length == 1)
            return match(List.of("give", "take", "set", "reload", "name", "symbol", "cmdname", "config"), a[0]);
        String sub = a[0].toLowerCase();
        List<String> currencies = List.of("money", "shards");
        switch (sub) {
            case "give", "take", "set" -> {
                if (a.length == 2) return match(currencies, a[1]);
                if (a.length == 3) return match(online(), a[2]);
            }
            case "name", "symbol" -> { if (a.length == 2) return match(currencies, a[1]); }
            case "cmdname" -> {
                ConfigurationSection cmds = c.getConfigurationSection("commands");
                if (a.length == 2 && cmds != null) return match(cmds.getKeys(false), a[1]);
            }
            case "config" -> {
                if (a.length == 2) return match(List.of("get", "set"), a[1]);
                if (a.length == 3) return match(c.getKeys(true).stream().filter(k -> !c.isConfigurationSection(k)).toList(), a[2]);
            }
            default -> { }
        }
        return List.of();
    }
}
