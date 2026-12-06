package com.example.donuteconomy;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;

/** Reads every piece of text from config.yml so everything is renameable. */
public final class Lang {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final DonutEconomy plugin;

    public Lang(DonutEconomy plugin) { this.plugin = plugin; }

    /** Replaces global placeholders, then {key} pairs (values are escaped so they can't inject tags). */
    public String apply(String s, Object... pairs) {
        FileConfiguration c = plugin.getConfig();
        s = s.replace("{prefix}", c.getString("prefix", ""))
                .replace("{money}", c.getString("currency.money.name", "Money"))
                .replace("{shards}", c.getString("currency.shards.name", "Shards"))
                .replace("{money_symbol}", c.getString("currency.money.symbol", "$"))
                .replace("{shards_symbol}", c.getString("currency.shards.symbol", "✦"));
        ConfigurationSection cmds = c.getConfigurationSection("commands");
        if (cmds != null)
            for (String k : cmds.getKeys(false))
                s = s.replace("{cmd_" + k + "}", cmds.getString(k + ".name", k));
        for (int i = 0; i + 1 < pairs.length; i += 2)
            s = s.replace("{" + pairs[i] + "}", MM.escapeTags(String.valueOf(pairs[i + 1])));
        return s;
    }

    /** Any config text -> Component (italic off, good for item names/lore). */
    public Component component(String text, Object... pairs) {
        return MM.deserialize(apply(text, pairs)).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public List<Component> list(List<String> lines, Object... pairs) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(component(l, pairs));
        return out;
    }

    /** A message from the "messages:" section. */
    public Component msg(String key, Object... pairs) {
        String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null) raw = "<red>Missing message: " + key;
        return MM.deserialize(apply(raw, pairs));
    }

    public void send(CommandSender to, String key, Object... pairs) {
        to.sendMessage(msg(key, pairs));
    }
}
