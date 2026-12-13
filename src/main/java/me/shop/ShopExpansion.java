package me.shop;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

/**
 * PlaceholderAPI placeholders (work in TAB scoreboard, tablist, chat, ...):
 *   %shop_money%        -> $12,500
 *   %shop_shards%       -> 340
 *   %shop_money_raw%    -> 12500
 *   %shop_shards_raw%   -> 340
 *   %shop_shards_full%  -> 340 shards
 */
public class ShopExpansion extends PlaceholderExpansion {

    private final ShopPlugin plugin;

    public ShopExpansion(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "shop";
    }

    @Override
    public String getAuthor() {
        return "ShopPlugin";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null) return "";
        Economy eco = plugin.economy();
        double money = eco.get(player.getUniqueId(), Economy.MONEY);
        double shards = eco.get(player.getUniqueId(), Economy.SHARDS);

        return switch (params.toLowerCase()) {
            case "money" -> eco.format(Economy.MONEY, money);
            case "shards" -> eco.plain(shards);
            case "shards_full" -> eco.format(Economy.SHARDS, shards);
            case "money_raw" -> String.valueOf((long) money);
            case "shards_raw" -> String.valueOf((long) shards);
            default -> null;
        };
    }
}
