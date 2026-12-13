package me.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;

/** One product in a shop category, parsed from shop.yml. */
public class ShopItem {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    public final Material material;
    public final EntityType entity;   // only for spawners
    public final String name;         // MiniMessage, may be null
    public final double money;
    public final double shards;
    public final double giveShards;   // > 0 means "this product gives shards instead of an item"

    private ShopItem(Material material, EntityType entity, String name, double money, double shards, double giveShards) {
        this.material = material;
        this.entity = entity;
        this.name = name;
        this.money = money;
        this.shards = shards;
        this.giveShards = giveShards;
    }

    /** Returns null if the entry is invalid. */
    public static ShopItem parse(ConfigurationSection items, String key) {
        if (items == null) return null;

        if (items.isConfigurationSection(key)) {
            ConfigurationSection s = items.getConfigurationSection(key);
            Material mat = Material.matchMaterial(s.getString("material", key));
            if (mat == null || !mat.isItem()) return null;
            EntityType ent = null;
            String e = s.getString("entity");
            if (e != null) {
                try {
                    ent = EntityType.valueOf(e.toUpperCase());
                } catch (IllegalArgumentException ex) {
                    return null;
                }
            }
            return new ShopItem(mat, ent, s.getString("name"),
                    s.getDouble("money"), s.getDouble("shards"), s.getDouble("give-shards"));
        }

        Material mat = Material.matchMaterial(key);
        if (mat == null || !mat.isItem()) return null;
        return new ShopItem(mat, null, null, items.getDouble(key), 0, 0);
    }

    /** Priced in BOTH money and shards = the player pays with ONE of them (their choice), never both. */
    public boolean either() {
        return money > 0 && shards > 0 && !givesShards();
    }

    public boolean givesShards() {
        return giveShards > 0;
    }

    public String displayName() {
        if (name != null) return name;
        if (entity != null) return pretty(entity.name()) + " Spawner";
        return pretty(material.name());
    }

    /** The item the player receives (or the icon shown in the menu). */
    public ItemStack create(int amount) {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();

        if (material == Material.SPAWNER && entity != null && meta instanceof BlockStateMeta bsm
                && bsm.getBlockState() instanceof CreatureSpawner cs) {
            cs.setSpawnedType(entity);
            bsm.setBlockState(cs);
        }
        if (name != null || entity != null) {
            meta.displayName(MM.deserialize(name != null ? name : "<white>" + displayName())
                    .decoration(TextDecoration.ITALIC, false));
        }
        item.setItemMeta(meta);
        return item;
    }

    public static String pretty(String enumName) {
        String s = enumName.toLowerCase().replace('_', ' ');
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
