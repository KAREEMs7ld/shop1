package me.shop;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Stores auction listings in ah.yml. */
public class AuctionHouse {

    public static class Listing {
        public final String id;
        public final UUID seller;
        public final String sellerName;
        public final ItemStack item;
        public final double price;
        public final long created;
        public final long expires;

        public Listing(String id, UUID seller, String sellerName, ItemStack item, double price, long created, long expires) {
            this.id = id;
            this.seller = seller;
            this.sellerName = sellerName;
            this.item = item;
            this.price = price;
            this.created = created;
            this.expires = expires;
        }

        public boolean expired() {
            return System.currentTimeMillis() >= expires;
        }
    }

    private final ShopPlugin plugin;
    private final File file;
    private final Map<String, Listing> listings = new LinkedHashMap<>();

    public AuctionHouse(ShopPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "ah.yml");
        load();
    }

    private void load() {
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = y.getConfigurationSection("listings");
        if (root == null) return;
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) continue;
            ItemStack item = s.getItemStack("item");
            String seller = s.getString("seller");
            if (item == null || seller == null) continue;
            try {
                listings.put(id, new Listing(id, UUID.fromString(seller), s.getString("seller-name", "?"),
                        item, s.getDouble("price"), s.getLong("created"), s.getLong("expires")));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Bad listing in ah.yml: " + id);
            }
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Listing l : listings.values()) {
            String p = "listings." + l.id + ".";
            y.set(p + "seller", l.seller.toString());
            y.set(p + "seller-name", l.sellerName);
            y.set(p + "item", l.item);
            y.set(p + "price", l.price);
            y.set(p + "created", l.created);
            y.set(p + "expires", l.expires);
        }
        try {
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save ah.yml: " + e.getMessage());
        }
    }

    public void add(Listing l) {
        listings.put(l.id, l);
        save();
    }

    /** @return true if the listing existed (so only one caller can ever win it). */
    public boolean remove(String id) {
        boolean removed = listings.remove(id) != null;
        if (removed) save();
        return removed;
    }

    public boolean contains(String id) {
        return listings.containsKey(id);
    }

    /** Non-expired listings, newest first. */
    public List<Listing> active() {
        List<Listing> out = new ArrayList<>();
        for (Listing l : listings.values()) if (!l.expired()) out.add(l);
        out.sort(Comparator.comparingLong((Listing l) -> l.created).reversed());
        return out;
    }

    /** All listings of one player (including expired ones), newest first. */
    public List<Listing> byPlayer(UUID id) {
        List<Listing> out = new ArrayList<>();
        for (Listing l : listings.values()) if (l.seller.equals(id)) out.add(l);
        out.sort(Comparator.comparingLong((Listing l) -> l.created).reversed());
        return out;
    }

    public int countBy(UUID id) {
        return byPlayer(id).size();
    }
}
