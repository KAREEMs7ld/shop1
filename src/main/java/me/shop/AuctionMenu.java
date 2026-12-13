package me.shop;

import me.shop.AuctionHouse.Listing;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class AuctionMenu implements InventoryHolder {

    public enum Mode { BROWSE, MINE }

    public static final int PER_PAGE = 45;
    public static final int PREV_SLOT = 45;
    public static final int TOGGLE_SLOT = 46;
    public static final int INFO_SLOT = 49;
    public static final int CLOSE_SLOT = 52;
    public static final int NEXT_SLOT = 53;

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final ShopPlugin plugin;
    private final Player viewer;
    private final Mode mode;
    private final int page;
    private final int pages;
    private final List<Listing> shown;
    private final Inventory inventory;

    public AuctionMenu(ShopPlugin plugin, Player viewer, Mode mode, int page) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.mode = mode;

        List<Listing> all = mode == Mode.BROWSE
                ? plugin.auctionHouse().active()
                : plugin.auctionHouse().byPlayer(viewer.getUniqueId());

        this.pages = Math.max(1, (int) Math.ceil(all.size() / (double) PER_PAGE));
        this.page = Math.max(0, Math.min(page, pages - 1));
        int from = this.page * PER_PAGE;
        this.shown = new ArrayList<>(all.subList(from, Math.min(all.size(), from + PER_PAGE)));

        String title = (mode == Mode.BROWSE ? "Auction House" : "Your listings") + " (" + (this.page + 1) + "/" + pages + ")";
        this.inventory = Bukkit.createInventory(this, 54, Component.text(title));
        build();
    }

    public Mode mode() { return mode; }
    public int page() { return page; }
    public int pages() { return pages; }

    public Listing listingAt(int slot) {
        return slot >= 0 && slot < shown.size() ? shown.get(slot) : null;
    }

    private void build() {
        Economy eco = plugin.economy();

        for (int i = 0; i < shown.size(); i++) {
            inventory.setItem(i, listingIcon(shown.get(i)));
        }

        if (page > 0) inventory.setItem(PREV_SLOT, named(Material.ARROW, "<yellow>Previous page"));
        if (page < pages - 1) inventory.setItem(NEXT_SLOT, named(Material.ARROW, "<yellow>Next page"));
        inventory.setItem(CLOSE_SLOT, named(Material.RED_STAINED_GLASS_PANE, "<red>Close"));
        inventory.setItem(TOGGLE_SLOT, named(mode == Mode.BROWSE ? Material.CHEST : Material.ENDER_CHEST,
                mode == Mode.BROWSE ? "<gold>Your listings" : "<gold>Browse auctions"));

        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta m = book.getItemMeta();
        m.displayName(plain("<gold>Info"));
        List<Component> lore = new ArrayList<>();
        lore.add(plain("<gray>Money: <green>" + eco.format(Economy.MONEY, eco.get(viewer.getUniqueId(), Economy.MONEY))));
        lore.add(Component.empty());
        lore.add(plain("<gray>Sell the item in your hand:"));
        lore.add(plain("<white>/ah sell <price>"));
        m.lore(lore);
        book.setItemMeta(m);
        inventory.setItem(INFO_SLOT, book);
    }

    private ItemStack listingIcon(Listing l) {
        Economy eco = plugin.economy();
        ItemStack icon = l.item.clone();
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.empty());
        lore.add(plain("<gray>Price: <green>" + eco.format(l.price)));
        lore.add(plain("<gray>Seller: <white>" + l.sellerName));
        lore.add(l.expired() ? plain("<red>Expired") : plain("<gray>Expires in: <white>" + timeLeft(l.expires)));
        boolean own = l.seller.equals(viewer.getUniqueId());
        lore.add(plain(own ? "<yellow>Click to take back" : "<yellow>Click to buy"));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private static String timeLeft(long expires) {
        long minutes = Math.max(0, (expires - System.currentTimeMillis()) / 60000);
        return (minutes / 60) + "h " + (minutes % 60) + "m";
    }

    private ItemStack named(Material mat, String mini) {
        ItemStack item = new ItemStack(mat);
        ItemMeta m = item.getItemMeta();
        m.displayName(plain(mini));
        item.setItemMeta(m);
        return item;
    }

    private static Component plain(String mini) {
        return MM.deserialize(mini).decoration(TextDecoration.ITALIC, false);
    }

    public void open() {
        viewer.openInventory(inventory);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
