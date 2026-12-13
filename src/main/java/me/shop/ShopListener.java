package me.shop;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;

public class ShopListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final ShopPlugin plugin;

    public ShopListener(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof ShopMenu) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof ShopMenu menu)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getInventory()) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;

        int slot = e.getSlot();

        if (slot == ShopMenu.BACK_SLOT) {
            if (menu.isMain()) player.closeInventory();
            else new ShopMenu(plugin, null).open(player);
            return;
        }

        String key = menu.keyAt(slot);
        if (key == null) return;

        if (menu.isMain()) {
            new ShopMenu(plugin, key).open(player);
            return;
        }

        ShopItem product = ShopItem.parse(menu.section(), key);
        if (product == null) return;

        if (product.either()) {
            // money OR shards: left click pays with money, right click pays with shards (always 1 item)
            buy(player, product, 1, e.isRightClick());
        } else {
            int amount = e.isShiftClick() ? 64 : (e.isRightClick() ? 16 : 1);
            buy(player, product, amount, false);
        }
        menu.open(player); // refresh balances on the book
    }

    private void buy(Player player, ShopItem product, int amount, boolean payWithShards) {
        if (plugin.combat().isTagged(player)) {
            player.sendMessage(MM.deserialize("<red>You can't buy from the shop while in combat! <white>("
                    + plugin.combat().remaining(player) + "s)"));
            return;
        }
        Economy eco = plugin.economy();
        UUID id = player.getUniqueId();
        double money = product.money * amount;
        double shards = product.shards * amount;
        if (product.either()) {          // charge only the currency the player picked
            if (payWithShards) money = 0;
            else shards = 0;
        }

        if (!eco.has(id, Economy.MONEY, money) || !eco.has(id, Economy.SHARDS, shards)) {
            player.sendMessage(MM.deserialize("<red>You can't afford that. Cost: <white>" + costText(eco, money, shards)));
            return;
        }

        eco.withdraw(id, Economy.MONEY, money);
        eco.withdraw(id, Economy.SHARDS, shards);

        if (product.givesShards()) {
            double gained = product.giveShards * amount;
            eco.add(id, Economy.SHARDS, gained);
            player.sendMessage(MM.deserialize("<green>Bought <light_purple>" + eco.format(Economy.SHARDS, gained)
                    + "<green> for <white>" + costText(eco, money, shards)));
            return;
        }

        int max = product.material.getMaxStackSize();
        int left = amount;
        while (left > 0) {
            int n = Math.min(left, max);
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(product.create(n));
            overflow.values().forEach(i -> player.getWorld().dropItem(player.getLocation(), i));
            left -= n;
        }
        player.sendMessage(MM.deserialize("<green>Bought <white>" + amount + "x " + stripTags(product.displayName())
                + "<green> for <white>" + costText(eco, money, shards)));
    }

    private String costText(Economy eco, double money, double shards) {
        StringBuilder sb = new StringBuilder();
        if (money > 0) sb.append(eco.format(Economy.MONEY, money));
        if (money > 0 && shards > 0) sb.append(" + ");
        if (shards > 0) sb.append(eco.format(Economy.SHARDS, shards));
        if (sb.length() == 0) sb.append("free");
        return sb.toString();
    }

    private String stripTags(String mini) {
        return MM.stripTags(mini);
    }
}
