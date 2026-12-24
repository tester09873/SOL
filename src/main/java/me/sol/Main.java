package me.sol;

import me.sol.command.SolCommand;
import me.sol.game.QueueManager;
import me.sol.lobby.LobbyManager;
import me.sol.lobby.LobbyProtection;
import me.sol.lobby.NpcManager;
import me.sol.probe.HostProbe;
import org.bukkit.plugin.java.JavaPlugin;

public final class Main extends JavaPlugin {
    private HostProbe probe;
    private QueueManager queue;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Messages messages = new Messages(this);
        probe = new HostProbe(this);
        queue = new QueueManager(this, messages);
        LobbyManager lobby = new LobbyManager(this);
        NpcManager npc = new NpcManager(this, messages, queue);

        var plugins = getServer().getPluginManager();
        plugins.registerEvents(probe, this);
        plugins.registerEvents(npc, this);
        plugins.registerEvents(new LobbyProtection(lobby, queue, messages), this);

        SolCommand command = new SolCommand(this, messages, queue, lobby, npc, probe);
        getCommand("sol").setExecutor(command);
        getCommand("sol").setTabCompleter(command);
        getLogger().info("StandOnLetter enabled (Stage 2).");
    }

    @Override
    public void onDisable() {
        if (queue != null) queue.shutdown();
        if (probe != null) probe.shutdown();
    }
}
