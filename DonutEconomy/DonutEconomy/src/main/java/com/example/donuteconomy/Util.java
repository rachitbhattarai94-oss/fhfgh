package com.example.donuteconomy;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Locale;
import java.util.OptionalDouble;

public final class Util {
    private Util() {}

    /** Parses 500, 1,500, 2.5k, 1m, 3b, 1t */
    public static OptionalDouble parseAmount(String in) {
        if (in == null || in.isBlank()) return OptionalDouble.empty();
        String s = in.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("_", "");
        double mult = 1;
        switch (s.charAt(s.length() - 1)) {
            case 'k' -> mult = 1e3;
            case 'm' -> mult = 1e6;
            case 'b' -> mult = 1e9;
            case 't' -> mult = 1e12;
            default -> { }
        }
        if (mult != 1) s = s.substring(0, s.length() - 1);
        try {
            double v = Double.parseDouble(s) * mult;
            if (Double.isNaN(v) || Double.isInfinite(v)) return OptionalDouble.empty();
            return OptionalDouble.of(v);
        } catch (NumberFormatException e) {
            return OptionalDouble.empty();
        }
    }

    public static String compact(double v) {
        String[] suffix = {"", "K", "M", "B", "T"};
        double x = v;
        int i = 0;
        while (Math.abs(x) >= 1000 && i < suffix.length - 1) { x /= 1000; i++; }
        String num = String.format(Locale.US, "%.2f", x);
        if (num.contains(".")) num = num.replaceAll("0+$", "").replaceAll("\\.$", "");
        return num + suffix[i];
    }

    public static double round2(double v) { return Math.round(v * 100.0) / 100.0; }

    public static String timeLeft(long ms) {
        if (ms <= 0) return "0s";
        long s = ms / 1000, d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        if (m > 0) return m + "m";
        return s + "s";
    }

    public static String pretty(Material m) {
        StringBuilder sb = new StringBuilder();
        for (String p : m.name().toLowerCase(Locale.ROOT).split("_"))
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(' ');
        return sb.toString().trim();
    }

    public static String itemName(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        if (meta != null && meta.hasDisplayName() && meta.displayName() != null)
            return PlainTextComponentSerializer.plainText().serialize(meta.displayName());
        return pretty(it.getType());
    }

    public static void give(Player p, ItemStack it) {
        p.getInventory().addItem(it).values()
                .forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
    }
}
