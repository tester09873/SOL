package me.sol.game;

import me.sol.Main;
import me.sol.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Owns the queue and its single countdown timer. Main thread only. */
public final class QueueManager {
    private final Main plugin;
    private final Messages messages;
    private final Set<UUID> queue = new LinkedHashSet<>();
    private GameState state = GameState.WAITING;
    private BukkitTask timer;
    private MatchManager match;
    private int seconds;

    public QueueManager(Main plugin, Messages messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    public void setMatch(MatchManager match) { this.match = match; }

    public GameState state() { return match.busy() ? match.state() : state; }
    public int size() { return queue.size(); }
    public boolean contains(Player player) { return queue.contains(player.getUniqueId()); }
    public int min() { return Math.max(1, plugin.getConfig().getInt("server.min-players", 2)); }
    public int max() { return Math.max(min(), plugin.getConfig().getInt("server.max-players", 10)); }

    public void join(Player player) {
        if (contains(player)) {
            messages.send(player, "already-queued");
        } else if (match.busy()) {
            messages.send(player, "match-busy");
        } else if (state == GameState.STARTING
                && seconds <= plugin.getConfig().getInt("server.join-lock-seconds", 3)) {
            messages.send(player, "queue-locked");
        } else if (queue.size() >= max()) {
            messages.send(player, "queue-full");
        } else {
            queue.add(player.getUniqueId());
            messages.send(player, "joined", "count", size(), "max", max());
            if (state == GameState.WAITING && size() >= min()) startCountdown();
            showStatus();
        }
    }

    public void leave(Player player, boolean tell) {
        if (!queue.remove(player.getUniqueId())) {
            if (tell) messages.send(player, "not-queued");
            return;
        }
        if (tell) messages.send(player, "left");
        if (state == GameState.STARTING && size() < min()) {
            stopTimer();
            broadcast("cancelled");
        }
        showStatus();
    }

    public void toggle(Player player) {
        if (contains(player)) leave(player, true);
        else join(player);
    }

    /** Returns false if there are too few players. */
    public boolean start() {
        if (size() < min()) return false;
        if (state == GameState.WAITING) startCountdown();
        return true;
    }

    /** Testing aid: starts at once, even with one player. */
    public boolean forceStart() {
        if (queue.isEmpty()) return false;
        finish();
        return true;
    }

    public void stop() {
        broadcast("stopped");
        stopTimer();
        queue.clear();
    }

    public void shutdown() {
        stopTimer();
        queue.clear();
    }

    private void startCountdown() {
        stopTimer();
        state = GameState.STARTING;
        seconds = Math.max(1, plugin.getConfig().getInt("server.queue-countdown", 20));
        timer = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (--seconds <= 0) {
                finish();
                return;
            }
            showStatus();
            if (seconds <= 5) {
                forEachQueued(p -> p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f));
            }
        }, 20L, 20L);
    }

    private void finish() {
        stopTimer();
        Set<UUID> players = new LinkedHashSet<>(queue);
        queue.clear();
        match.begin(players);
    }

    private void stopTimer() {
        if (timer != null) timer.cancel();
        timer = null;
        state = GameState.WAITING;
    }

    public void showStatus() {
        forEachQueued(p -> p.sendActionBar(state == GameState.STARTING
                ? messages.get("countdown", "count", size(), "max", max(), "seconds", seconds)
                : messages.get("waiting", "count", size(), "max", max(), "min", min())));
    }

    private void broadcast(String key, Object... pairs) {
        forEachQueued(p -> messages.send(p, key, pairs));
    }

    private void forEachQueued(java.util.function.Consumer<Player> action) {
        for (UUID id : queue) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) action.accept(player);
        }
    }
}
