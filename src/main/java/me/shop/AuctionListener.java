package me.shop;

import me.shop.AuctionHouse.Listing;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class AuctionListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final ShopPlugin plugin;

    public AuctionListener(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof AuctionMenu) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof AuctionMenu menu)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getInventory()) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;

        int slot = e.getSlot();
        switch (slot) {
            case AuctionMenu.CLOSE_SLOT -> { player.closeInventory(); return; }
            case AuctionMenu.PREV_SLOT -> {
                if (menu.page() > 0) new AuctionMenu(plugin, player, menu.mode(), menu.page() - 1).open();
                return;
            }
            case AuctionMenu.NEXT_SLOT -> {
                if (menu.page() < menu.pages() - 1) new AuctionMenu(plugin, player, menu.mode(), menu.page() + 1).open();
                return;
            }
            case AuctionMenu.TOGGLE_SLOT -> {
                AuctionMenu.Mode other = menu.mode() == AuctionMenu.Mode.BROWSE ? AuctionMenu.Mode.MINE : AuctionMenu.Mode.BROWSE;
                new AuctionMenu(plugin, player, other, 0).open();
                return;
            }
            default -> { }
        }

        Listing l = menu.listingAt(slot);
        if (l == null) return;

        AuctionHouse ah = plugin.auctionHouse();
        Economy eco = plugin.economy();

        if (!ah.contains(l.id)) {
            player.sendMessage(MM.deserialize("<red>That listing is no longer available."));
            new AuctionMenu(plugin, player, menu.mode(), menu.page()).open();
            return;
        }

        if (l.seller.equals(player.getUniqueId())) {
            // take your own item back (cancel or claim after expiry)
            if (ah.remove(l.id)) {
                give(player, l.item);
                player.sendMessage(MM.deserialize("<green>You took your item back."));
            }
        } else {
            if (l.expired()) {
                player.sendMessage(MM.deserialize("<red>That listing has expired."));
            } else if (!eco.has(player.getUniqueId(), Economy.MONEY, l.price)) {
                player.sendMessage(MM.deserialize("<red>You need <white>" + eco.format(l.price) + "<red> to buy this."));
            } else if (ah.remove(l.id)) {   // remove first: only one buyer can ever win
                eco.withdraw(player.getUniqueId(), Economy.MONEY, l.price);
                double tax = plugin.getConfig().getDouble("auction.tax", 0.05);
                double payout = l.price * (1 - tax);
                eco.add(l.seller, Economy.MONEY, payout);
                give(player, l.item);
                player.sendMessage(MM.deserialize("<green>You bought the item for <white>" + eco.format(l.price)));
                Player seller = Bukkit.getPlayer(l.seller);
                if (seller != null) {
                    seller.sendMessage(MM.deserialize("<green>" + player.getName() + " bought your item. You received <white>"
                            + eco.format(payout)));
                }
            }
        }
        new AuctionMenu(plugin, player, menu.mode(), menu.page()).open();
    }

    private void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item.clone());
        overflow.values().forEach(i -> player.getWorld().dropItem(player.getLocation(), i));
    }
}
