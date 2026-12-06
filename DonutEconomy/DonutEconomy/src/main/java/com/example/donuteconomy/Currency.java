package com.example.donuteconomy;

public enum Currency {
    MONEY("money"), SHARDS("shards");

    public final String id;

    Currency(String id) { this.id = id; }

    /** Returns null when the text isn't a currency id. */
    public static Currency parse(String s) {
        if (s == null) return null;
        for (Currency c : values()) if (c.id.equalsIgnoreCase(s)) return c;
        return null;
    }
}
