package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Registers commands at runtime so their names can come from config.yml. */
public final class CommandRegistry {
    private final DonutEconomy plugin;
    private final List<BaseCommand> registered = new ArrayList<>();

    public CommandRegistry(DonutEconomy plugin) { this.plugin = plugin; }

    public void registerAll() {
        unregisterAll();
        List<BaseCommand> all = List.of(
                new MoneyCommands.Balance(plugin),
                new MoneyCommands.Pay(plugin),
                new MoneyCommands.Baltop(plugin),
                new MoneyCommands.Shards(plugin),
                new GuiCommands.Sell(plugin),
                new GuiCommands.Shop(plugin),
                new GuiCommands.Auction(plugin),
                new EcoCommand(plugin));
        CommandMap map = Bukkit.getCommandMap();
        for (BaseCommand c : all) {
            if (!plugin.getConfig().getBoolean("commands." + c.key() + ".enabled", true)) continue;
            map.register(plugin.getName().toLowerCase(Locale.ROOT), c);
            registered.add(c);
        }
    }

    public void unregisterAll() {
        CommandMap map = Bukkit.getCommandMap();
        for (BaseCommand c : registered) {
            c.unregister(map);
            map.getKnownCommands().values().removeIf(x -> x == c);
        }
        registered.clear();
    }

    /** Makes players' clients pick up renamed commands for tab-complete. */
    public void refreshClients() {
        try {
            Method m = Bukkit.getServer().getClass().getMethod("syncCommands");
            m.invoke(Bukkit.getServer());
        } catch (Exception ignored) { }
        for (Player p : Bukkit.getOnlinePlayers()) p.updateCommands();
    }
}
