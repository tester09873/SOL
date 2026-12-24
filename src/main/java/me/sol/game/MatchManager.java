package me.sol.game;

import me.sol.Main;
import me.sol.Messages;
import me.sol.lobby.LobbyManager;
import me.sol.world.SpawnFinder;
import me.sol.world.WorldFiles;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** One match at a time: create the world, place players, clean up. Main thread only. */
public final class MatchManager implements Listener {
    private final Main plugin;
    private final Messages messages;
    private final LobbyManager lobby;
    private final Set<UUID> players = new LinkedHashSet<>();

    private GameState state = GameState.WAITING;
    private World world;
    private BukkitTask timer;
    private BossBar bar;
    private int size, nextChunk, loadedChunks;

    public MatchManager(Main plugin, Messages messages, LobbyManager lobby) {
        this.plugin = plugin;
        this.messages = messages;
        this.lobby = lobby;
    }

    public boolean busy() { return state != GameState.WAITING; }
    public GameState state() { return state; }

    public void begin(Set<UUID> joining) {
        if (busy()) return;
        players.clear();
        players.addAll(joining);
        state = GameState.WORLD_GENERATION;
        forEachPlayer(p -> messages.send(p, "generating"));

        WorldCreator creator = new WorldCreator(WorldFiles.MATCH_PREFIX + System.currentTimeMillis());
        long seed = plugin.getConfig().getLong("world.seed", 0);
        if (seed != 0) creator.seed(seed);
        world = creator.createWorld();
        if (world == null) {
            forEachPlayer(p -> messages.send(p, "match-failed"));
            end();
            return;
        }
        size = Math.max(32, plugin.getConfig().getInt("world.size", 96)) / 32 * 32;
        world.getWorldBorder().setCenter(0, 0);
        world.getWorldBorder().setSize(size);

        nextChunk = 0;
        loadedChunks = 0;
        for (int i = 0; i < 4; i++) loadNext(world);
    }

    private void loadNext(World target) {
        int side = size / 16;
        if (target != world || nextChunk >= side * side) return;
        int n = nextChunk++;
        target.getChunkAtAsync(n % side - side / 2, n / side - side / 2, true).whenComplete((chunk, error) -> {
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (target != world) return;
                if (error != null) {
                    plugin.getLogger().warning("Chunk generation failed: " + error.getMessage());
                    forEachPlayer(p -> messages.send(p, "match-failed"));
                    end();
                    return;
                }
                chunk.addPluginChunkTicket(plugin);
                if (++loadedChunks == side * side) prepare();
                else loadNext(target);
            });
        });
    }

    private void prepare() {
        state = GameState.PREPARATION;
        players.removeIf(id -> Bukkit.getPlayer(id) == null);
        if (players.isEmpty()) {
            end();
            return;
        }
        List<Location> spawns = SpawnFinder.find(world, size, players.size());
        int i = 0;
        for (UUID id : players) {
            Player player = Bukkit.getPlayer(id);
            reset(player);
            player.teleport(spawns.get(i++));
        }
        gather();
    }

    private void gather() {
        state = GameState.GATHERING;
        int total = Math.max(5, plugin.getConfig().getInt("game.initial-gathering-time", 60));
        bar = BossBar.bossBar(messages.get("gathering-bar", "seconds", total), 1f,
                BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        forEachPlayer(p -> {
            messages.send(p, "match-start");
            p.showBossBar(bar);
        });
        int[] left = {total};
        timer = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (--left[0] <= 0) {
                // Stage 4 starts the letter rounds here
                end();
                return;
            }
            bar.name(messages.get("gathering-bar", "seconds", left[0]));
            bar.progress((float) left[0] / total);
        }, 20L, 20L);
    }

    /** Safe to call at any time, including while the server is stopping. */
    public void end() {
        if (!busy() || state == GameState.CLEANUP) return;
        state = GameState.CLEANUP;
        if (timer != null) timer.cancel();
        timer = null;
        forEachPlayer(p -> {
            if (bar != null) p.hideBossBar(bar);
            messages.send(p, "match-over");
        });
        bar = null;

        World old = world;
        world = null;
        if (old != null) {
            Location back = lobby.spawn() != null ? lobby.spawn() : Bukkit.getWorlds().get(0).getSpawnLocation();
            for (Player player : new ArrayList<>(old.getPlayers())) {
                if (player.isDead()) player.spigot().respawn();
                reset(player);
                player.teleport(back);
            }
            old.removePluginChunkTickets(plugin);
            Path folder = old.getWorldFolder().toPath();
            if (!Bukkit.unloadWorld(old, false)) {
                plugin.getLogger().warning("Could not unload " + old.getName() + "; it is removed on next start.");
            } else if (plugin.isEnabled()) {
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> WorldFiles.delete(plugin, folder));
            } else {
                WorldFiles.delete(plugin, folder);
            }
        }
        players.clear();
        state = GameState.WAITING;
    }

    private void reset(Player player) {
        player.closeInventory();
        player.getInventory().clear();
        player.setGameMode(GameMode.SURVIVAL);
        player.setHealth(20);
        player.setFoodLevel(20);
        player.setFireTicks(0);
        player.setFallDistance(0);
        for (PotionEffect effect : player.getActivePotionEffects()) player.removePotionEffect(effect.getType());
    }

    private boolean inMatch(Player player) {
        return players.contains(player.getUniqueId());
    }

    private void remove(Player player) {
        players.remove(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
        // Next tick: the death or quit must finish first
        if (players.isEmpty() && plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> {
            if (players.isEmpty()) end();
        });
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!inMatch(player)) return;
        messages.send(player, "eliminated");
        remove(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (!inMatch(player)) return;
        if (world != null && player.getWorld().equals(world)) player.getInventory().clear();
        remove(player);
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        if (world != null && event.getFrom().getWorld().equals(world)) event.setCancelled(true);
    }

    private void forEachPlayer(java.util.function.Consumer<Player> action) {
        for (UUID id : players) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) action.accept(player);
        }
    }
}
