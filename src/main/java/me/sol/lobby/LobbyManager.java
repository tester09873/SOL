package me.sol.lobby;

import me.sol.Main;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public final class LobbyManager {
    private final Main plugin;

    public LobbyManager(Main plugin) { this.plugin = plugin; }

    /** Null until /sol setlobby has been used. */
    public Location spawn() {
        var config = plugin.getConfig();
        World world = Bukkit.getWorld(config.getString("lobby.world", ""));
        if (world == null) return null;
        return new Location(world, config.getDouble("lobby.x"), config.getDouble("lobby.y"),
                config.getDouble("lobby.z"), (float) config.getDouble("lobby.yaw"),
                (float) config.getDouble("lobby.pitch"));
    }

    public boolean isLobby(World world) {
        return world.getName().equals(plugin.getConfig().getString("lobby.world", ""));
    }

    public void setSpawn(Location at) {
        var config = plugin.getConfig();
        config.set("lobby.world", at.getWorld().getName());
        config.set("lobby.x", at.getX());
        config.set("lobby.y", at.getY());
        config.set("lobby.z", at.getZ());
        config.set("lobby.yaw", at.getYaw());
        config.set("lobby.pitch", at.getPitch());
        plugin.saveConfig();
    }
}
