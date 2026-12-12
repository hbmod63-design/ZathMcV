package me.zathmc.vaults;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;

final class CommandThrottle implements Listener {
    private record Pending(CommandSender sender, String line) {}

    private static final Set<String> BYPASS = Set.of("stop", "restart", "zrestart");
    private final Deque<Pending> queue = new ArrayDeque<>();
    private final boolean enabled;
    private final int perTick;
    private final int maxPerPlayer;
    private int used;

    CommandThrottle(ZathMcVaults plugin) {
        enabled = plugin.getConfig().getBoolean("throttle.enabled", true);
        perTick = Math.max(1, plugin.getConfig().getInt("throttle.commands-per-tick", 3));
        maxPerPlayer = plugin.getConfig().getInt("throttle.max-queue-per-player", 20);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    void queueConsole(String line) {
        queue.add(new Pending(Bukkit.getConsoleSender(), line));
    }

    private void tick() {
        used = 0;
        while (used < perTick && !queue.isEmpty()) {
            Pending p = queue.poll();
            if (p.sender() instanceof Player player && !player.isOnline()) continue;
            used++;
            Bukkit.dispatchCommand(p.sender(), p.line());
        }
    }

    private boolean shouldDelay(String line) {
        String label = line.split(" ", 2)[0].toLowerCase(Locale.ROOT);
        label = label.substring(label.indexOf(':') + 1);
        if (!enabled || BYPASS.contains(label)) return false;
        if (queue.isEmpty() && used < perTick) {
            used++;
            return false;
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent e) {
        String line = e.getMessage().substring(1);
        if (!shouldDelay(line)) return;
        e.setCancelled(true);
        long waiting = queue.stream().filter(p -> p.sender().equals(e.getPlayer())).count();
        if (waiting >= maxPerPlayer) {
            Text.send(e.getPlayer(), "&cYou are sending commands too fast.");
            return;
        }
        queue.add(new Pending(e.getPlayer(), line));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onConsoleCommand(ServerCommandEvent e) {
        if (!(e.getSender() instanceof ConsoleCommandSender)) return;
        if (!shouldDelay(e.getCommand())) return;
        e.setCancelled(true);
        queueConsole(e.getCommand());
    }
}
