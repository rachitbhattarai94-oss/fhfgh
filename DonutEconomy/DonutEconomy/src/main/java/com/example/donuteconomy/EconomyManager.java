package com.example.donuteconomy;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class EconomyManager {
    public static final class Account {
        public String name = "?";
        public double money;
        public double shards;
    }

    private final DonutEconomy plugin;
    private final File file;
    private final Map<UUID, Account> accounts = new ConcurrentHashMap<>();

    public EconomyManager(DonutEconomy plugin) {
        this.plugin = plugin;
        plugin.getDataFolder().mkdirs();
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("players");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            try {
                Account a = new Account();
                a.name = s.getString(k + ".name", "?");
                a.money = s.getDouble(k + ".money");
                a.shards = s.getDouble(k + ".shards");
                accounts.put(UUID.fromString(k), a);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    public synchronized void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Account> e : accounts.entrySet()) {
            String p = "players." + e.getKey();
            y.set(p + ".name", e.getValue().name);
            y.set(p + ".money", e.getValue().money);
            y.set(p + ".shards", e.getValue().shards);
        }
        try { y.save(file); }
        catch (IOException ex) { plugin.getLogger().severe("Could not save data.yml: " + ex.getMessage()); }
    }

    public Account ensure(UUID id, String name) {
        Account a = accounts.computeIfAbsent(id, k -> {
            Account n = new Account();
            n.money = plugin.getConfig().getDouble("currency.money.starting-balance", 0);
            n.shards = plugin.getConfig().getDouble("currency.shards.starting-balance", 0);
            return n;
        });
        if (name != null) a.name = name;
        return a;
    }

    public double get(Currency c, UUID id) {
        Account a = accounts.get(id);
        if (a == null) return 0;
        return c == Currency.MONEY ? a.money : a.shards;
    }

    public void set(Currency c, UUID id, double v) {
        Account a = ensure(id, null);
        v = Math.max(0, v);
        if (c == Currency.MONEY) a.money = Util.round2(v);
        else a.shards = Math.floor(v);
    }

    public void give(Currency c, UUID id, double amt) { set(c, id, get(c, id) + amt); }

    public boolean take(Currency c, UUID id, double amt) {
        if (get(c, id) + 1e-9 < amt) return false;
        set(c, id, get(c, id) - amt);
        return true;
    }

    // ---- names & formatting (all from config) ----

    public String name(Currency c) { return plugin.getConfig().getString("currency." + c.id + ".name", c.id); }

    public String format(Currency c, double v) {
        String sym = plugin.getConfig().getString("currency." + c.id + ".symbol", "");
        boolean compact = plugin.getConfig().getBoolean("format.compact", true);
        String num;
        if (compact) num = Util.compact(v);
        else if (c == Currency.SHARDS) num = String.format(Locale.US, "%,d", (long) v);
        else num = String.format(Locale.US, "%,.2f", v);
        return sym + num;
    }

    // ---- lookups ----

    public Optional<UUID> findUuid(String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) return Optional.of(p.getUniqueId());
        for (Map.Entry<UUID, Account> e : accounts.entrySet())
            if (e.getValue().name.equalsIgnoreCase(name)) return Optional.of(e.getKey());
        return Optional.empty();
    }

    public String nameOf(UUID id) {
        Account a = accounts.get(id);
        return a == null ? "Unknown" : a.name;
    }

    public List<Map.Entry<UUID, Account>> top(int n) {
        return accounts.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue().money, a.getValue().money))
                .limit(n).toList();
    }
}
