package me.sol;

import me.sol.command.SolCommand;
import me.sol.probe.HostProbe;
import org.bukkit.plugin.java.JavaPlugin;

public final class Main extends JavaPlugin {
    private HostProbe probe;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        probe = new HostProbe(this);
        getServer().getPluginManager().registerEvents(probe, this);
        SolCommand command = new SolCommand(this, probe);
        getCommand("sol").setExecutor(command);
        getCommand("sol").setTabCompleter(command);
        getLogger().info("StandOnLetter enabled (Stage 1).");
    }

    @Override
    public void onDisable() {
        if (probe != null) probe.shutdown();
    }
}
