package me.shop;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.EnumMap;
import java.util.Map;

/** Sell prices: automatic (shop price * sell-fraction), overridden by sell.yml. */
public class SellPrices {

    private final Map<Material, Double> prices = new EnumMap<>(Material.class);
    private final double defaultPrice;

    public SellPrices(ShopPlugin plugin) {
        double fraction = plugin.getConfig().getDouble("sell-fraction", 0.5);
        this.defaultPrice = Math.max(0, plugin.getConfig().getDouble("default-sell-price", 1.0));

        ConfigurationSection cats = plugin.shopConfig().getConfigurationSection("categories");
        if (cats != null) {
            for (String cat : cats.getKeys(false)) {
                ConfigurationSection items = cats.getConfigurationSection(cat + ".items");
                if (items == null) continue;
                for (String key : items.getKeys(false)) {
                    ShopItem item = ShopItem.parse(items, key);
                    if (item == null || item.givesShards() || item.entity != null) continue;
                    if (item.money <= 0 || item.shards > 0) continue;
                    prices.merge(item.material, item.money * fraction, Math::max);
                }
            }
        }

        YamlConfiguration sell = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "sell.yml"));
        for (String key : sell.getKeys(false)) {
            Material m = Material.matchMaterial(key);
            if (m == null) {
                plugin.getLogger().warning("Unknown material in sell.yml: " + key);
                continue;
            }
            prices.put(m, sell.getDouble(key));
        }
    }

    /**
     * Price for one item. Every item can be sold: if it has no price anywhere it gets
     * default-sell-price. A price of 0 in sell.yml makes an item unsellable.
     */
    public double price(Material m) {
        if (m.isAir() || !m.isItem()) return 0;
        return prices.getOrDefault(m, defaultPrice);
    }
}
