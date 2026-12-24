package me.sol;

import me.sol.command.SolCommand;
import me.sol.game.MatchManager;
import me.sol.game.QueueManager;
import me.sol.world.WorldFiles;
import me.sol.lobby.LobbyManager;
import me.sol.lobby.LobbyProtection;
import me.sol.lobby.NpcManager;
import me.sol.probe.HostProbe;
import org.bukkit.plugin.java.JavaPlugin;

public final class Main extends JavaPlugin {
    private HostProbe probe;
    private QueueManager queue;
    private MatchManager match;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Messages messages = new Messages(this);
        probe = new HostProbe(this);
        queue = new QueueManager(this, messages);
        LobbyManager lobby = new LobbyManager(this);
        NpcManager npc = new NpcManager(this, messages, queue);
        match = new MatchManager(this, messages, lobby);
        queue.setMatch(match);
        WorldFiles.deleteLeftovers(this);

        var plugins = getServer().getPluginManager();
        plugins.registerEvents(probe, this);
        plugins.registerEvents(npc, this);
        plugins.registerEvents(match, this);
        plugins.registerEvents(new LobbyProtection(lobby, queue, messages), this);

        SolCommand command = new SolCommand(this, messages, queue, lobby, npc, probe, match);
        getCommand("sol").setExecutor(command);
        getCommand("sol").setTabCompleter(command);
        getLogger().info("StandOnLetter enabled (Stage 3).");
    }

    @Override
    public void onDisable() {
        if (queue != null) queue.shutdown();
        if (match != null) match.end();
        if (probe != null) probe.shutdown();
    }
}
