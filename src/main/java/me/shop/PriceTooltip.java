package me.shop;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemLore;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.util.adventure.AdventureSerializer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCursorItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PriceTooltip extends PacketListenerAbstract implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final ShopPlugin plugin;
    private final boolean showStack;
    private final String lineFormat;
    private final String stackFormat;

    private final Map<UUID, Integer> protectedTop = new ConcurrentHashMap<>();
    private final Map<String, Material> materials = new ConcurrentHashMap<>();

    public PriceTooltip(ShopPlugin plugin) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
        this.showStack = plugin.getConfig().getBoolean("sell-tooltip.show-stack-total", true);
        this.lineFormat = plugin.getConfig().getString("sell-tooltip.line", "<gray>Sell price: <green>%price%");
        this.stackFormat = plugin.getConfig().getString("sell-tooltip.stack-line", "<gray>Stack of %amount%: <green>%total%");
    }

    public void register() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        var holder = e.getInventory().getHolder();
        if (holder instanceof ShopMenu || holder instanceof AuctionMenu) {
            protectedTop.put(e.getPlayer().getUniqueId(), e.getInventory().getSize());
        } else {
            protectedTop.remove(e.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        protectedTop.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        protectedTop.remove(e.getPlayer().getUniqueId());
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        var type = event.getPacketType();
        if (type == PacketType.Play.Server.SET_SLOT) {
            var packet = new WrapperPlayServerSetSlot(event);
            if (skipSlot(event, packet.getWindowId(), packet.getSlot())) return;
            if (addLine(packet.getItem())) event.markForReEncode(true);

        } else if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            var packet = new WrapperPlayServerWindowItems(event);
            int top = skippedTop(event, packet.getWindowId());
            boolean changed = false;
            List<ItemStack> items = packet.getItems();
            for (int i = top; i < items.size(); i++) {
                changed |= addLine(items.get(i));
            }
            var carried = packet.getCarriedItem();
            if (carried.isPresent()) changed |= addLine(carried.get());
            if (changed) {
                packet.setItems(items);
                event.markForReEncode(true);
            }

        } else if (type == PacketType.Play.Server.SET_CURSOR_ITEM) {
            var packet = new WrapperPlayServerSetCursorItem(event);
            if (addLine(packet.getStack())) event.markForReEncode(true);

        } else if (type == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            var packet = new WrapperPlayServerSetPlayerInventory(event);
            if (addLine(packet.getStack())) event.markForReEncode(true);
        }
    }

    private int skippedTop(PacketSendEvent event, int windowId) {
        if (windowId <= 0) return 0;
        if (!(event.getPlayer() instanceof Player p)) return 0;
        return protectedTop.getOrDefault(p.getUniqueId(), 0);
    }

    private boolean skipSlot(PacketSendEvent event, int windowId, int slot) {
        return windowId > 0 && slot >= 0 && slot < skippedTop(event, windowId);
    }

    private boolean addLine(ItemStack item) {
        if (item == null || item.isEmpty()) return false;

        Material mat = material(item);
        if (mat == null) return false;
        double each = plugin.sellPrices().price(mat);
        if (each <= 0) return false;

        Economy eco = plugin.economy();
        int amount = Math.max(1, item.getAmount());

        List<Component> lines = new ArrayList<>(item.getComponent(ComponentTypes.LORE)
                .map(ItemLore::getLines).orElse(List.of()));
        lines.add(toPacketComponent(lineFormat.replace("%price%", eco.format(each))));
        if (showStack && amount > 1) {
            lines.add(toPacketComponent(stackFormat
                    .replace("%amount%", String.valueOf(amount))
                    .replace("%total%", eco.format(each * amount))));
        }
        item.setComponent(ComponentTypes.LORE, new ItemLore(lines));
        return true;
    }

    private Material material(ItemStack item) {
        String key = item.getType().getName().getKey();
        Material cached = materials.get(key);
        if (cached == null) {
            Material m = Material.matchMaterial(key);
            cached = m == null ? Material.AIR : m;
            materials.put(key, cached);
        }
        return cached == Material.AIR ? null : cached;
    }

    private static Component toPacketComponent(String mini) {
        net.kyori.adventure.text.Component c = MM.deserialize(mini).decoration(TextDecoration.ITALIC, false);
        return AdventureSerializer.serializer().fromJson(GsonComponentSerializer.gson().serialize(c));
    }
}
