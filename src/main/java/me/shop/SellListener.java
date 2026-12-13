package me.shop;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.block.Container;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;

public class SellListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final ShopPlugin plugin;

    public SellListener(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof SellMenu)) return;
        if (!(e.getPlayer() instanceof Player player)) return;

        Economy eco = plugin.economy();
        double total = 0;
        int sold = 0;
        int returned = 0;

        for (ItemStack item : e.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;
            double price = plugin.sellPrices().price(item.getType());
            if (price > 0 && !hasContents(item)) {
                total += price * item.getAmount();
                sold += item.getAmount();
            } else {
                // price 0, or a shulker box / bundle with items inside -> give it back
                returned += item.getAmount();
                Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
                overflow.values().forEach(i -> player.getWorld().dropItem(player.getLocation(), i));
            }
        }
        e.getInventory().clear();

        if (sold > 0) {
            eco.add(player.getUniqueId(), Economy.MONEY, total);
            player.sendMessage(MM.deserialize("<green>Sold <white>" + sold + " items<green> for <white>" + eco.format(total)));
        }
        if (returned > 0) {
            player.sendMessage(MM.deserialize("<yellow>" + returned + " item(s) were returned (unsellable, or a container with items inside)."));
        }
    }

    /** True for shulker boxes / bundles that still hold items, so selling them can't destroy the contents. */
    private boolean hasContents(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BundleMeta bundle && bundle.hasItems()) return true;
        if (meta instanceof BlockStateMeta bsm && bsm.hasBlockState() && bsm.getBlockState() instanceof Container c) {
            for (ItemStack s : c.getInventory().getContents()) {
                if (s != null && !s.getType().isAir()) return true;
            }
        }
        return false;
    }
}
