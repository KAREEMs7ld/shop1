package me.shop;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Keeps track of who is "in combat" and for how long. */
public class CombatManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final List<String> DEFAULT_BLOCKED =
            List.of("tpa", "tpahere", "tpaccept", "tpyes", "rtp", "randomtp");

    private final ShopPlugin plugin;
    private final Map<UUID, Long> until = new HashMap<>();

    public CombatManager(ShopPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public boolean enabled() {
        return plugin.getConfig().getBoolean("combat.enabled", true);
    }

    public int seconds() {
        return Math.max(1, plugin.getConfig().getInt("combat.seconds", 20));
    }

    public boolean killOnLogout() {
        return plugin.getConfig().getBoolean("combat.kill-on-logout", true);
    }

    public List<String> blockedCommands() {
        List<String> list = plugin.getConfig().isList("combat.blocked-commands")
                ? plugin.getConfig().getStringList("combat.blocked-commands")
                : DEFAULT_BLOCKED;
        return list.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
    }

    /** Start (or refresh) the combat timer. */
    public void tag(Player p) {
        if (!enabled() || p.hasPermission("shop.combat.bypass") || p.hasMetadata("NPC")) return;
        boolean already = isTagged(p);
        until.put(p.getUniqueId(), System.currentTimeMillis() + seconds() * 1000L);
        if (!already) {
            p.sendMessage(MM.deserialize("<red>You are in combat! Don't log out for <white>" + seconds()
                    + "s<red>, and you can't use tpa, rtp or the shop."));
        }
    }

    public boolean isTagged(Player p) {
        if (!enabled()) return false;
        Long t = until.get(p.getUniqueId());
        return t != null && t > System.currentTimeMillis();
    }

    public int remaining(Player p) {
        Long t = until.get(p.getUniqueId());
        if (t == null) return 0;
        return (int) Math.max(0, (t - System.currentTimeMillis() + 999) / 1000);
    }

    public void clear(UUID id) {
        until.remove(id);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = until.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            if (en.getValue() <= now) {
                it.remove();
                if (p != null) p.sendMessage(MM.deserialize("<green>You are no longer in combat."));
            } else if (p != null) {
                int left = (int) ((en.getValue() - now + 999) / 1000);
                p.sendActionBar(MM.deserialize("<red>Combat: <white>" + left + "s"));
            }
        }
    }
}
