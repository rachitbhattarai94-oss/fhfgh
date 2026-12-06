package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;

/** A command whose name, aliases and description come from config.yml. */
public abstract class BaseCommand extends Command {
    protected final DonutEconomy plugin;
    private final String key;

    protected BaseCommand(DonutEconomy plugin, String key, String permission) {
        super(nameOf(plugin, key));
        this.plugin = plugin;
        this.key = key;
        setAliases(plugin.getConfig().getStringList("commands." + key + ".aliases"));
        setDescription(plugin.getConfig().getString("commands." + key + ".description", ""));
        setPermission(permission);
    }

    private static String nameOf(DonutEconomy plugin, String key) {
        String n = plugin.getConfig().getString("commands." + key + ".name", key)
                .toLowerCase().replaceAll("[^a-z0-9_-]", "");
        return n.isEmpty() ? key : n;
    }

    public String key() { return key; }
    protected Lang lang() { return plugin.lang(); }
    protected EconomyManager eco() { return plugin.economy(); }

    protected abstract void run(CommandSender sender, String label, String[] args);

    protected List<String> tab(CommandSender sender, String[] args) { return List.of(); }

    @Override
    public final boolean execute(CommandSender sender, String label, String[] args) {
        String perm = getPermission();
        if (perm != null && !sender.hasPermission(perm)) {
            lang().send(sender, "no-permission");
            return true;
        }
        run(sender, label, args);
        return true;
    }

    @Override
    public final List<String> tabComplete(CommandSender sender, String alias, String[] args) {
        String perm = getPermission();
        if (perm != null && !sender.hasPermission(perm)) return List.of();
        return tab(sender, args);
    }

    protected Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        lang().send(s, "player-only");
        return null;
    }

    protected void usage(CommandSender s, String text) { lang().send(s, "usage", "usage", text); }

    protected static List<String> match(Collection<String> options, String typed) {
        String t = typed.toLowerCase();
        return options.stream().filter(o -> o.toLowerCase().startsWith(t)).sorted().toList();
    }

    protected static List<String> online() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
    }
}
