package me.zathmc.vaults;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class KeyManager implements TabExecutor {
    private final ZathMcVaults plugin;
    private final File file;
    private final YamlConfiguration data;

    KeyManager(ZathMcVaults plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "keys.yml");
        data = YamlConfiguration.loadConfiguration(file);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equals("zsend")) {
            if (args.length == 0) {
                Text.send(sender, "&cUsage: /zsend <message> (%player% %key% %amount% \\n)");
                return true;
            }
            plugin.getConfig().set("key-message", String.join(" ", args));
            plugin.saveConfig();
            Text.send(sender, "&aMessage saved. Preview:");
            Text.send(sender, String.join(" ", args).replace("\\n", "\n"));
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
            Text.send(sender, "&eKeys: &f" + String.join(", ", names()));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("save")) {
            save(sender, args[1].toLowerCase(Locale.ROOT));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("remove")) {
            data.set("keys." + args[1].toLowerCase(Locale.ROOT), null);
            store();
            Text.send(sender, "&aKey removed.");
        } else if (args.length == 1) {
            give(sender, args[0].toLowerCase(Locale.ROOT));
        } else {
            Text.send(sender, "&cUsage: /zkey <name> | save <name> | remove <name> | list");
        }
        return true;
    }

    private void save(CommandSender sender, String name) {
        if (!(sender instanceof Player p)) {
            Text.send(sender, "&cPlayers only.");
            return;
        }
        ItemStack item = p.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            Text.send(p, "&cHold an item in your hand first.");
            return;
        }
        if (!name.matches("[a-z0-9_-]+") || Set.of("save", "remove", "list").contains(name)) {
            Text.send(p, "&cInvalid key name.");
            return;
        }
        data.set("keys." + name, item.clone());
        store();
        Text.send(p, "&aSaved key &f" + name);
    }

    private void give(CommandSender sender, String name) {
        ItemStack item = data.getItemStack("keys." + name);
        if (item == null) {
            Text.send(sender, "&cThat key does not exist.");
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.getInventory().addItem(item.clone()).values()
                    .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        }
        String message = plugin.getConfig().getString("key-message", "")
                .replace("%player%", sender.getName())
                .replace("%key%", name)
                .replace("%amount%", String.valueOf(item.getAmount()))
                .replace("\\n", "\n");
        Bukkit.broadcast(Text.c(message));
    }

    private Set<String> names() {
        ConfigurationSection s = data.getConfigurationSection("keys");
        return s == null ? Set.of() : s.getKeys(false);
    }

    private void store() {
        try {
            data.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save keys.yml: " + e.getMessage());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (!c.getName().equals("zkey") || args.length != 1) return List.of();
        List<String> out = new ArrayList<>(names());
        out.addAll(List.of("save", "remove", "list"));
        out.removeIf(n -> !n.startsWith(args[0].toLowerCase(Locale.ROOT)));
        return out;
    }
}
