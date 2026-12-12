package me.zathmc.vaults;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

final class ServerCommands implements TabExecutor {
    private final ZathMcVaults plugin;
    private final CommandThrottle throttle;
    private final VaultManager vaults;
    private boolean restarting;

    ServerCommands(ZathMcVaults plugin, CommandThrottle throttle, VaultManager vaults) {
        this.plugin = plugin;
        this.throttle = throttle;
        this.vaults = vaults;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName()) {
            case "zkeyall" -> keyAll(sender, "keyall");
            case "zkeyallop" -> keyAll(sender, "keyallop");
            case "zrestart" -> restart(sender);
        }
        return true;
    }

    private void keyAll(CommandSender sender, String path) {
        plugin.getConfig().getStringList(path).forEach(throttle::queueConsole);
        Text.send(sender, "&aKey commands queued.");
    }

    private void restart(CommandSender sender) {
        if (restarting) {
            Text.send(sender, "&cA restart is already running.");
            return;
        }
        restarting = true;
        if (sender instanceof Player admin) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!p.equals(admin)) p.teleport(admin.getLocation());
            }
        }
        new BukkitRunnable() {
            int left = plugin.getConfig().getInt("restart-countdown", 10);

            @Override
            public void run() {
                if (left > 0) {
                    Bukkit.broadcast(Text.c("&cServer restarting in &f" + left-- + "s"));
                    return;
                }
                cancel();
                vaults.closeAll();
                Bukkit.savePlayers();
                Bukkit.getWorlds().forEach(World::save);
                Bukkit.spigot().restart();
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        return List.of();
    }
}
