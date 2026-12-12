package me.zathmc.vaults;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

// Same rules for every player, regardless of ping
final class MovementGuard implements Listener {
    private final ZathMcVaults plugin;
    private final Map<UUID, Location> safe = new HashMap<>();

    MovementGuard(ZathMcVaults plugin) {
        this.plugin = plugin;
    }

    private boolean ignored(Player p) {
        return !plugin.getConfig().getBoolean("movement-guard.enabled", true)
                || p.getGameMode() == GameMode.CREATIVE
                || p.getGameMode() == GameMode.SPECTATOR
                || p.hasPermission("zathmc.guard.bypass");
    }

    private boolean solidBelow(Location l) {
        return l.clone().subtract(0, 0.2, 0).getBlock().getType().isSolid();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!e.hasChangedPosition() || ignored(p)) return;
        Location to = e.getTo();
        World world = to.getWorld();

        if (!world.getWorldBorder().isInside(to) && world.getWorldBorder().isInside(e.getFrom())) {
            e.setTo(e.getFrom());
            return;
        }
        if (to.getY() < world.getMinHeight() - 5
                && plugin.getConfig().getBoolean("movement-guard.void-rescue", true)
                && !plugin.getConfig().getStringList("movement-guard.void-disabled-worlds")
                        .contains(world.getName())) {
            Location back = safe.get(p.getUniqueId());
            if (back == null || !world.equals(back.getWorld()) || !solidBelow(back)) {
                back = world.getSpawnLocation();
            }
            p.setFallDistance(0);
            e.setTo(back);
            return;
        }
        if (p.isOnGround() && solidBelow(to)) safe.put(p.getUniqueId(), to.clone());
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        String cause = e.getCause().name();
        boolean risky = cause.equals("ENDER_PEARL") || cause.equals("CHORUS_FRUIT")
                || cause.equals("CONSUMABLE_EFFECT");
        if (risky && !ignored(e.getPlayer())
                && !e.getTo().getWorld().getWorldBorder().isInside(e.getTo())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        safe.remove(e.getPlayer().getUniqueId());
    }
}
