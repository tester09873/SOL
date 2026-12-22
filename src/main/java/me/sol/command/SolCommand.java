package me.sol.command;

import me.sol.Main;
import me.sol.probe.HostProbe;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.List;

public final class SolCommand implements TabExecutor {
    private final Main plugin;
    private final HostProbe probe;

    public SolCommand(Main plugin, HostProbe probe) {
        this.plugin = plugin;
        this.probe = probe;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "info" : args[0].toLowerCase();
        if (sub.equals("info")) {
            sender.sendMessage("Stand on the Letter " + plugin.getPluginMeta().getVersion()
                    + " | world size " + plugin.getConfig().getInt("world.size")
                    + " | max players " + plugin.getConfig().getInt("server.max-players"));
            return true;
        }
        if (!sender.hasPermission("sol.admin")) {
            sender.sendMessage("You do not have permission to do that.");
            return true;
        }
        switch (sub) {
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage("Configuration reloaded.");
            }
            case "probe" -> {
                int size = plugin.getConfig().getInt("world.size", 128);
                if (args.length > 1) {
                    try {
                        size = Integer.parseInt(args[1]);
                    } catch (NumberFormatException e) {
                        sender.sendMessage("Size must be a number, for example /sol probe 128");
                        return true;
                    }
                }
                probe.start(sender, size);
            }
            default -> sender.sendMessage("Use /sol info, /sol reload or /sol probe [size]");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = sender.hasPermission("sol.admin")
                    ? List.of("info", "reload", "probe") : List.of("info");
            return options.stream().filter(o -> o.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("probe")) return List.of("64", "128", "200");
        return List.of();
    }
}
