package me.shop;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class CombatListener implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final ShopPlugin plugin;

    public CombatListener(ShopPlugin plugin) {
        this.plugin = plugin;
    }

    /** Player hits player (melee, arrows, tridents, ...): both get tagged. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        Entity damager = e.getDamager();
        if (damager instanceof Player p) attacker = p;
        else if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) attacker = p;

        if (attacker == null || attacker.equals(victim)) return;
        plugin.combat().tag(victim);
        plugin.combat().tag(attacker);
    }

    /** Logging out while in combat = death. */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (!plugin.combat().isTagged(p)) return;
        plugin.combat().clear(p.getUniqueId());

        if (Bukkit.isStopping()) return;                                   // server shutdown
        if (e.getReason() == PlayerQuitEvent.QuitReason.KICKED) return;    // kicked by staff
        if (!plugin.combat().killOnLogout()) return;

        p.setHealth(0.0);
        Bukkit.broadcast(MM.deserialize("<red>" + p.getName() + " logged out in combat and died!"));
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        plugin.combat().clear(e.getPlayer().getUniqueId());
    }

    /** No /tpa, /rtp, ... while tagged. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!plugin.combat().isTagged(p)) return;

        String msg = e.getMessage();
        if (msg.length() < 2) return;
        String cmd = msg.substring(1).split(" ")[0].toLowerCase();
        int colon = cmd.indexOf(':');
        if (colon >= 0) cmd = cmd.substring(colon + 1);   // /essentials:tpa -> tpa

        if (plugin.combat().blockedCommands().contains(cmd)) {
            e.setCancelled(true);
            p.sendMessage(MM.deserialize("<red>You can't use /" + cmd + " while in combat! <white>("
                    + plugin.combat().remaining(p) + "s)"));
        }
    }
}
