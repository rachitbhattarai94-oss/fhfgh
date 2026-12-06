package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class DonutEconomy extends JavaPlugin implements Listener {
    private Lang lang;
    private EconomyManager economy;
    private AuctionManager auctions;
    private CommandRegistry commands;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        lang = new Lang(this);
        economy = new EconomyManager(this);
        economy.load();
        auctions = new AuctionManager(this);
        auctions.load();
        commands = new CommandRegistry(this);
        commands.registerAll();

        Bukkit.getPluginManager().registerEvents(new GuiListener(), this);
        Bukkit.getPluginManager().registerEvents(this, this);

        Bukkit.getScheduler().runTaskTimer(this, () -> auctions.expire(), 20L * 60, 20L * 60);
        Bukkit.getScheduler().runTaskTimer(this, () -> economy.save(), 20L * 300, 20L * 300);
    }

    @Override
    public void onDisable() {
        if (economy != null) economy.save();
        if (auctions != null) auctions.save();
        if (commands != null) commands.unregisterAll();
    }

    /** Re-reads config.yml and re-registers commands under their (possibly new) names. */
    public void reloadAll() {
        reloadConfig();
        commands.registerAll();
        commands.refreshClients();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        economy.ensure(p.getUniqueId(), p.getName());
        int n = auctions.pendingCount(p.getUniqueId());
        if (n > 0) Bukkit.getScheduler().runTaskLater(this, () -> lang.send(p, "ah-pending-join", "count", n), 40L);
    }

    public Lang lang() { return lang; }
    public EconomyManager economy() { return economy; }
    public AuctionManager auctions() { return auctions; }
}
