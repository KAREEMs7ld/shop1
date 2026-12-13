package me.shop;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class Economy {

    public static final String MONEY = "money";
    public static final String SHARDS = "shards";

    private final ShopPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public Economy(ShopPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "balances.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    public static boolean isCurrency(String s) {
        return MONEY.equalsIgnoreCase(s) || SHARDS.equalsIgnoreCase(s);
    }

    private String path(UUID id, String cur) {
        return id + "." + cur;
    }

    public double get(UUID id, String cur) {
        double def = cur.equals(SHARDS)
                ? plugin.getConfig().getDouble("starting-shards", 0)
                : plugin.getConfig().getDouble("starting-balance", 0);
        return data.getDouble(path(id, cur), def);
    }

    public double get(UUID id) {
        return get(id, MONEY);
    }

    public void set(UUID id, String cur, double amount) {
        data.set(path(id, cur), Math.max(0, amount));
    }

    public void add(UUID id, String cur, double amount) {
        set(id, cur, get(id, cur) + amount);
    }

    public boolean has(UUID id, String cur, double amount) {
        return get(id, cur) >= amount;
    }

    public boolean withdraw(UUID id, String cur, double amount) {
        if (!has(id, cur, amount)) return false;
        set(id, cur, get(id, cur) - amount);
        return true;
    }

    public void save() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save balances.yml: " + e.getMessage());
        }
    }

    public String format(String cur, double v) {
        String num = v == Math.floor(v) ? String.format("%,d", (long) v) : String.format("%,.2f", v);
        if (cur.equals(SHARDS)) return num + " " + plugin.getConfig().getString("shards-name", "shards");
        return plugin.getConfig().getString("currency-symbol", "$") + num;
    }

    /** Number only, e.g. 12,500 (no symbol / currency name). */
    public String plain(double v) {
        return v == Math.floor(v) ? String.format("%,d", (long) v) : String.format("%,.2f", v);
    }

    public String format(double v) {
        return format(MONEY, v);
    }
}
