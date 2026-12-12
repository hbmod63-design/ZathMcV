package me.zathmc.vaults;

import java.util.Objects;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class ZathMcVaults extends JavaPlugin {
    private VaultManager vaults;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        CommandThrottle throttle = new CommandThrottle(this);
        vaults = new VaultManager(this);
        WarpManager warps = new WarpManager(this);

        for (Listener l : new Listener[]{throttle, vaults, warps, new MovementGuard(this)}) {
            getServer().getPluginManager().registerEvents(l, this);
        }
        bind(new ServerCommands(this, throttle, vaults), "zrestart", "zkeyall", "zkeyallop");
        bind(new KeyManager(this), "zkey", "zsend");
        bind(warps, "makewarp", "remwarp", "warp");
        bind(vaults, "pv");
    }

    @Override
    public void onDisable() {
        if (vaults != null) vaults.closeAll();
    }

    private void bind(TabExecutor executor, String... names) {
        for (String name : names) {
            PluginCommand command = Objects.requireNonNull(getCommand(name));
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
    }
}
