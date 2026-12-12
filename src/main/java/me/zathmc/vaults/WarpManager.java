package me.zathmc.vaults;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

final class WarpManager implements TabExecutor, Listener {
    private record Pending(Location start, BukkitTask task) {}

    private final ZathMcVaults plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<UUID, Pending> pending = new HashMap<>();

    WarpManager(ZathMcVaults plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "warps.yml");
        data = YamlConfiguration.loadConfiguration(file);
        names().forEach(this::register);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) {
            Text.send(sender, "&cUsage: /" + label + " <name>");
            Text.send(sender, "&eWarps: &f" + String.join(", ", allowed(sender)));
            return true;
        }
        String name = args[0].toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z0-9_-]{1,32}")) {
            Text.send(sender, "&cUse letters, numbers, _ or - only.");
            return true;
        }
        if (command.getName().equals("remwarp")) {
            if (!names().contains(name)) {
                Text.send(sender, "&cWarp not found.");
                return true;
            }
            data.set("warps." + name, null);
            store();
            Bukkit.getPluginManager().removePermission(node(name));
            Text.send(sender, "&aWarp and its permission removed.");
            return true;
        }
        if (!(sender instanceof Player p)) {
            Text.send(sender, "&cPlayers only.");
            return true;
        }
        if (command.getName().equals("makewarp")) {
            Location l = p.getLocation();
            String path = "warps." + name + ".";
            data.set(path + "world", l.getWorld().getName());
            data.set(path + "x", l.getX());
            data.set(path + "y", l.getY());
            data.set(path + "z", l.getZ());
            data.set(path + "yaw", l.getYaw());
            data.set(path + "pitch", l.getPitch());
            store();
            register(name);
            Text.send(p, "&aWarp created. Permission: &f" + node(name));
        } else if (!names().contains(name)) {
            Text.send(p, "&cWarp not found.");
        } else if (!p.hasPermission(node(name))) {
            Text.send(p, "&cYou don't have permission for this warp.");
        } else {
            countdown(p, name);
        }
        return true;
    }

    private void countdown(Player p, String name) {
        abort(p, false);
        Location start = p.getLocation();
        BukkitTask task = new BukkitRunnable() {
            int left = plugin.getConfig().getInt("warp-delay", 5);

            @Override
            public void run() {
                if (moved(start, p.getLocation())) {
                    abort(p, true);
                } else if (left > 0) {
                    String bar = plugin.getConfig().getString("warp-actionbar", "");
                    p.sendActionBar(Text.c(bar.replace("%seconds%", String.valueOf(left--))));
                } else {
                    cancel();
                    pending.remove(p.getUniqueId());
                    teleport(p, name);
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
        pending.put(p.getUniqueId(), new Pending(start, task));
    }

    private void teleport(Player p, String name) {
        ConfigurationSection s = data.getConfigurationSection("warps." + name);
        World world = s == null ? null : Bukkit.getWorld(s.getString("world", ""));
        if (world == null) {
            Text.send(p, "&cThis warp is no longer available.");
            return;
        }
        p.teleport(new Location(world, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                (float) s.getDouble("yaw"), (float) s.getDouble("pitch")));
        p.sendActionBar(Text.c("&aTeleported!"));
    }

    private void abort(Player p, boolean notify) {
        Pending old = pending.remove(p.getUniqueId());
        if (old == null) return;
        old.task().cancel();
        if (notify) p.sendActionBar(Text.c("&cTeleport cancelled, you moved!"));
    }

    private boolean moved(Location a, Location b) {
        return !a.getWorld().equals(b.getWorld()) || a.distanceSquared(b) > 0.04;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        Pending p = pending.get(e.getPlayer().getUniqueId());
        if (p != null && moved(p.start(), e.getTo())) abort(e.getPlayer(), true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        abort(e.getPlayer(), false);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        abort(e.getEntity(), false);
    }

    private String node(String name) {
        return "zathmc.warp." + name;
    }

    private void register(String name) {
        if (Bukkit.getPluginManager().getPermission(node(name)) == null) {
            Bukkit.getPluginManager().addPermission(new Permission(node(name), PermissionDefault.OP));
        }
    }

    private Set<String> names() {
        ConfigurationSection s = data.getConfigurationSection("warps");
        return s == null ? Set.of() : s.getKeys(false);
    }

    private List<String> allowed(CommandSender s) {
        return names().stream().filter(n -> s.hasPermission(node(n))).toList();
    }

    private void store() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save warps.yml: " + e.getMessage());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (args.length != 1 || c.getName().equals("makewarp")) return List.of();
        return allowed(s).stream().filter(n -> n.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }
}
