package me.sol.command;

import me.sol.Main;
import me.sol.Messages;
import me.sol.game.MatchManager;
import me.sol.game.QueueManager;
import me.sol.lobby.LobbyManager;
import me.sol.lobby.NpcManager;
import me.sol.probe.HostProbe;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SolCommand implements TabExecutor {
    private static final Map<String, String> PERMISSIONS = new LinkedHashMap<>();
    static {
        for (String s : new String[]{"join", "leave", "info"}) PERMISSIONS.put(s, "sol.player");
        for (String s : new String[]{"start", "stop"}) PERMISSIONS.put(s, "sol.moderator");
        for (String s : new String[]{"forcestart", "setlobby", "setnpc", "reload", "probe"}) PERMISSIONS.put(s, "sol.admin");
    }

    private final Main plugin;
    private final Messages messages;
    private final QueueManager queue;
    private final LobbyManager lobby;
    private final NpcManager npc;
    private final HostProbe probe;
    private final MatchManager match;

    public SolCommand(Main plugin, Messages messages, QueueManager queue, LobbyManager lobby,
                      NpcManager npc, HostProbe probe, MatchManager match) {
        this.match = match;
        this.plugin = plugin;
        this.messages = messages;
        this.queue = queue;
        this.lobby = lobby;
        this.npc = npc;
        this.probe = probe;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "info" : args[0].toLowerCase();
        String permission = PERMISSIONS.get(sub);
        if (permission == null) {
            sender.sendMessage("Use /sol " + String.join(", ", PERMISSIONS.keySet()));
            return true;
        }
        if (!sender.hasPermission(permission)) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (List.of("join", "leave", "setlobby", "setnpc").contains(sub) && !(sender instanceof Player)) {
            messages.send(sender, "players-only");
            return true;
        }
        switch (sub) {
            case "join" -> queue.join((Player) sender);
            case "leave" -> queue.leave((Player) sender, true);
            case "info" -> sender.sendMessage("Stand on the Letter " + plugin.getPluginMeta().getVersion()
                    + " | " + queue.state() + " | queue " + queue.size() + "/" + queue.max()
                    + " | world size " + plugin.getConfig().getInt("world.size"));
            case "start" -> {
                if (queue.start()) sender.sendMessage("Countdown running.");
                else messages.send(sender, "not-enough");
            }
            case "forcestart" -> {
                if (!queue.forceStart()) messages.send(sender, "not-enough");
            }
            case "stop" -> {
                queue.stop();
                match.end();
                sender.sendMessage("Queue and match stopped.");
            }
            case "setlobby" -> {
                lobby.setSpawn(((Player) sender).getLocation());
                messages.send(sender, "lobby-set");
            }
            case "setnpc" -> {
                npc.place(((Player) sender).getLocation());
                messages.send(sender, "npc-set");
            }
            case "reload" -> {
                plugin.reloadConfig();
                messages.reload();
                sender.sendMessage("Configuration reloaded.");
            }
            case "probe" -> {
                int size = plugin.getConfig().getInt("world.size", 96);
                if (args.length > 1) {
                    try {
                        size = Integer.parseInt(args[1]);
                    } catch (NumberFormatException e) {
                        sender.sendMessage("Size must be a number, for example /sol probe 96");
                        return true;
                    }
                }
                if (match.busy()) messages.send(sender, "match-busy");
                else probe.start(sender, size);
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return PERMISSIONS.entrySet().stream()
                    .filter(e -> sender.hasPermission(e.getValue()) && e.getKey().startsWith(args[0].toLowerCase()))
                    .map(Map.Entry::getKey).toList();
        }
        return List.of();
    }
}
