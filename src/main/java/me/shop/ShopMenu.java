package me.shop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** 4-row shop GUI (18 slots for categories/products). category == null means the main menu. */
public class ShopMenu implements InventoryHolder {

    public static final int BACK_SLOT = 27;
    public static final int INFO_SLOT = 31;
    private static final int FIRST_SLOT = 9;   // rows 2-3: slots 9..26
    private static final int ITEM_SLOTS = 18;
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final ShopPlugin plugin;
    private final String category;
    private final Inventory inventory;

    public ShopMenu(ShopPlugin plugin, String category) {
        this.plugin = plugin;
        this.category = category;

        String title = category == null
                ? plugin.shopConfig().getString("main-title", "Shop")
                : plugin.shopConfig().getString("categories." + category + ".title", category + " - shop");
        this.inventory = Bukkit.createInventory(this, 36, Component.text(title));
        build();
    }

    public boolean isMain() {
        return category == null;
    }

    public String category() {
        return category;
    }

    public ConfigurationSection section() {
        return isMain()
                ? plugin.shopConfig().getConfigurationSection("categories")
                : plugin.shopConfig().getConfigurationSection("categories." + category + ".items");
    }

    /** Config key (category name or product name) sitting in this slot, or null. */
    public String keyAt(int slot) {
        if (slot < FIRST_SLOT || slot >= FIRST_SLOT + ITEM_SLOTS) return null;
        ConfigurationSection section = section();
        if (section == null) return null;
        List<String> keys = new ArrayList<>(section.getKeys(false));
        int index = slot - FIRST_SLOT;
        return index < keys.size() ? keys.get(index) : null;
    }

    private void build() {
        ConfigurationSection section = section();
        if (section != null) {
            int slot = FIRST_SLOT;
            for (String key : section.getKeys(false)) {
                if (slot >= FIRST_SLOT + ITEM_SLOTS) break;
                ItemStack icon = isMain() ? categoryIcon(key) : productIcon(section, key);
                inventory.setItem(slot++, icon);
            }
        }

        ItemStack back = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta bm = back.getItemMeta();
        bm.displayName(plain(isMain() ? "<red>Close" : "<red>Back"));
        back.setItemMeta(bm);
        inventory.setItem(BACK_SLOT, back);
    }

    private ItemStack categoryIcon(String key) {
        String path = "categories." + key;
        Material mat = Material.matchMaterial(plugin.shopConfig().getString(path + ".icon", "CHEST"));
        if (mat == null) mat = Material.CHEST;
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(plugin.shopConfig().getString(path + ".name", key)));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack productIcon(ConfigurationSection items, String key) {
        ShopItem product = ShopItem.parse(items, key);
        if (product == null) {
            plugin.getLogger().warning("Invalid shop entry: " + items.getCurrentPath() + "." + key);
            ItemStack barrier = new ItemStack(Material.BARRIER);
            ItemMeta m = barrier.getItemMeta();
            m.displayName(plain("<red>Invalid entry: " + key));
            barrier.setItemMeta(m);
            return barrier;
        }

        Economy eco = plugin.economy();
        ItemStack item = product.create(1);
        ItemMeta meta = item.getItemMeta();
        if (product.givesShards()) {
            meta.displayName(MM.deserialize(product.displayName()).decoration(TextDecoration.ITALIC, false));
        }
        List<Component> lore = new ArrayList<>();
        if (product.givesShards()) lore.add(plain("<gray>Gives: <light_purple>" + eco.format(Economy.SHARDS, product.giveShards)));
        if (product.either()) {
            lore.add(plain("<gray>Left click: <green>" + eco.format(Economy.MONEY, product.money)));
            lore.add(plain("<gray>Right click: <light_purple>" + eco.format(Economy.SHARDS, product.shards)));
            lore.add(plain("<dark_gray>(pay with one of them)"));
        } else {
            if (product.money > 0) lore.add(plain("<gray>Price: <green>" + eco.format(Economy.MONEY, product.money)));
            if (product.shards > 0) lore.add(plain("<gray>Price: <light_purple>" + eco.format(Economy.SHARDS, product.shards)));
        }
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public void open(Player player) {
        Economy eco = plugin.economy();
        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta km = book.getItemMeta();
        km.displayName(plain("<gold>Info"));
        List<Component> lore = new ArrayList<>();
        lore.add(plain("<gray>Money: <green>" + eco.format(Economy.MONEY, eco.get(player.getUniqueId(), Economy.MONEY))));
        lore.add(plain("<gray>Shards: <light_purple>" + eco.format(Economy.SHARDS, eco.get(player.getUniqueId(), Economy.SHARDS))));
        lore.add(Component.empty());
        lore.add(plain("<gray>Left click: <white>buy 1"));
        lore.add(plain("<gray>Right click: <white>buy 16"));
        lore.add(plain("<gray>Shift click: <white>buy 64"));
        lore.add(Component.empty());
        lore.add(plain("<gray>Spawners: <green>left = money<gray>, <light_purple>right = shards"));
        km.lore(lore);
        book.setItemMeta(km);
        inventory.setItem(INFO_SLOT, book);

        player.openInventory(inventory);
    }

    private static Component plain(String mini) {
        return MM.deserialize(mini).decoration(TextDecoration.ITALIC, false);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
