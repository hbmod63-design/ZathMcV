package me.zathmc.vaults;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

final class VaultManager implements TabExecutor, Listener {
    private static final class Holder implements InventoryHolder {
        final UUID owner;
        final int number;
        Inventory inventory;

        Holder(UUID owner, int number) {
            this.owner = owner;
            this.number = number;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final ZathMcVaults plugin;

    VaultManager(ZathMcVaults plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            Text.send(sender, "&cPlayers only.");
            return true;
        }
        int n = 0;
        try {
            if (args.length == 1) n = Integer.parseInt(args[0]);
        } catch (NumberFormatException ignored) {
        }
        if (n < 1 || n > 10) {
            Text.send(p, "&cUsage: /pv <1-10>");
        } else if (!p.hasPermission("zathmc.pv." + n)) {
            Text.send(p, "&cYou don't have permission for Vault " + n);
        } else {
            open(p, n);
        }
        return true;
    }

    private void open(Player p, int n) {
        p.closeInventory(); // saves any open vault first, prevents duplication
        Holder holder = new Holder(p.getUniqueId(), n);
        holder.inventory = Bukkit.createInventory(holder, 54, Text.c("&aVault " + n));
        File file = file(holder.owner);
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            if (file.exists()) yaml.load(file);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().log(Level.SEVERE, "Broken vault file " + file, e);
            Text.send(p, "&cYour vault could not be loaded. Contact an admin.");
            return;
        }
        List<?> list = yaml.getList("vault-" + n, List.of());
        for (int i = 0; i < Math.min(54, list.size()); i++) {
            if (list.get(i) instanceof ItemStack item) holder.inventory.setItem(i, item);
        }
        if (p.openInventory(holder.inventory) == null) return;
        p.playSound(p.getLocation(), "minecraft:block.barrel.open", 1f, 1f);
        Text.send(p, "&aVault " + n + " opened successfully");
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder holder)) return;
        if (!(e.getPlayer() instanceof Player p)) return;
        save(holder);
        p.playSound(p.getLocation(), "minecraft:block.barrel.close", 1f, 1f);
        Text.send(p, "&cVault " + holder.number + " closed successfully");
    }

    void closeAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Holder holder) {
                save(holder); // listeners don't run during onDisable
                p.closeInventory();
            }
        }
    }

    private File file(UUID owner) {
        return new File(plugin.getDataFolder(), "vaults/" + owner + ".yml");
    }

    private void save(Holder holder) {
        File file = file(holder.owner);
        File temp = new File(file.getPath() + ".tmp");
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            if (file.exists()) yaml.load(file);
            yaml.set("vault-" + holder.number, Arrays.asList(holder.inventory.getContents()));
            yaml.save(temp);
            Files.move(temp.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save " + file, e);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (args.length != 1) return List.of();
        return java.util.stream.IntStream.rangeClosed(1, 10)
                .filter(i -> s.hasPermission("zathmc.pv." + i))
                .mapToObj(String::valueOf)
                .filter(v -> v.startsWith(args[0]))
                .toList();
    }
}
