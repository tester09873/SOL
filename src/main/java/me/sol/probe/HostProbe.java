package me.sol.probe;

import me.sol.Main;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Temporary benchmark: create a world, load it, remove every block, restore it, delete it. */
public final class HostProbe implements Listener {
    private static final String PREFIX = "sol_probe_";

    private final Main plugin;
    private World world;
    private CommandSender sender;
    private BukkitTask task;

    private int size, min, chunkMin, chunkCount, nextChunk, loadedChunks;
    private short[][] columns;
    private final List<BlockData> palette = new ArrayList<>();
    private final Map<BlockData, Short> ids = new HashMap<>();
    private int column;
    private boolean restoring;
    private long phaseStart, lastTick, worstGap, blocks;

    public HostProbe(Main plugin) {
        this.plugin = plugin;
    }

    public void start(CommandSender who, int requested) {
        if (world != null) {
            who.sendMessage("A probe is already running.");
            return;
        }
        sender = who;
        int max = plugin.getConfig().getInt("probe.max-size", 256);
        // Whole chunks only
        size = Math.max(32, Math.min(requested, max)) / 32 * 32;
        Runtime rt = Runtime.getRuntime();
        report("Java " + Runtime.version() + ", Minecraft " + Bukkit.getMinecraftVersion()
                + ", CPUs " + rt.availableProcessors() + ", max heap " + mb(rt.maxMemory()) + " MB");
        report("Creating a test world. The server may freeze for a moment.");

        long t = System.nanoTime();
        world = new WorldCreator(PREFIX + System.currentTimeMillis()).createWorld();
        if (world == null) {
            report("FAILED: this host did not allow a new world.");
            return;
        }
        report("World created in " + seconds(t) + " s. Generating " + size + " x " + size + "...");

        min = world.getMinHeight();
        chunkMin = -(size / 32);
        chunkCount = (size / 16) * (size / 16);
        nextChunk = 0;
        loadedChunks = 0;
        phaseStart = System.nanoTime();
        int parallel = Math.max(1, plugin.getConfig().getInt("probe.parallel-chunks", 4));
        for (int i = 0; i < parallel; i++) loadNext(world);
    }

    private void loadNext(World target) {
        if (target != world || nextChunk >= chunkCount) return;
        int n = nextChunk++;
        int side = size / 16;
        world.getChunkAtAsync(chunkMin + n % side, chunkMin + n / side, true).whenComplete((chunk, error) -> {
            // Run on the main thread on the next tick, which also avoids deep recursion
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (target != world) return;
                if (error != null) {
                    report("FAILED while generating: " + error.getMessage());
                    finish();
                    return;
                }
                chunk.addPluginChunkTicket(plugin);
                if (++loadedChunks == chunkCount) {
                    report("Generated " + chunkCount + " chunks in " + seconds(phaseStart)
                            + " s. Heap used " + usedMb() + " MB.");
                    startBlockPass(false);
                } else {
                    loadNext(target);
                }
            });
        });
    }

    private void startBlockPass(boolean restore) {
        restoring = restore;
        if (!restore) {
            columns = new short[size * size][];
            palette.clear();
            ids.clear();
        }
        column = 0;
        blocks = 0;
        worstGap = 0;
        lastTick = 0;
        phaseStart = System.nanoTime();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void tick() {
        long now = System.nanoTime();
        if (lastTick != 0) worstGap = Math.max(worstGap, now - lastTick);
        lastTick = now;
        long budget = Math.max(1, plugin.getConfig().getInt("probe.ms-per-tick", 20)) * 1_000_000L;

        while (column < columns.length && System.nanoTime() - now < budget) {
            int x = column % size - size / 2;
            int z = column / size - size / 2;
            if (restoring) restoreColumn(x, z);
            else wipeColumn(x, z);
            column++;
        }
        if (column < columns.length) return;

        task.cancel();
        report((restoring ? "Restore: " : "Wipe: ") + blocks + " blocks in " + seconds(phaseStart)
                + " s. Longest tick gap " + worstGap / 1_000_000 + " ms. Heap used " + usedMb() + " MB.");
        if (restoring) {
            report("Probe finished. Send these lines to Claude.");
            finish();
        } else {
            startBlockPass(true);
        }
    }

    private void wipeColumn(int x, int z) {
        int top = world.getHighestBlockYAt(x, z);
        short[] saved = new short[Math.max(0, top - min + 1)];
        for (int i = 0; i < saved.length; i++) {
            Block block = world.getBlockAt(x, min + i, z);
            if (block.getType().isAir()) continue;
            // Id 0 means air, so ids start at 1
            saved[i] = ids.computeIfAbsent(block.getBlockData(), data -> {
                palette.add(data);
                return (short) palette.size();
            });
            block.setType(Material.AIR, false);
            blocks++;
        }
        columns[column] = saved;
    }

    private void restoreColumn(int x, int z) {
        short[] saved = columns[column];
        for (int i = 0; i < saved.length; i++) {
            if (saved[i] == 0) continue;
            world.getBlockAt(x, min + i, z).setBlockData(palette.get(saved[i] - 1), false);
            blocks++;
        }
    }

    @EventHandler
    public void onPhysics(BlockPhysicsEvent event) {
        if (event.getBlock().getWorld().equals(world)) event.setCancelled(true);
    }

    @EventHandler
    public void onFlow(BlockFromToEvent event) {
        if (event.getBlock().getWorld().equals(world)) event.setCancelled(true);
    }

    public void shutdown() {
        if (world != null) finish();
    }

    private void finish() {
        if (task != null) task.cancel();
        World old = world;
        world = null;
        columns = null;
        palette.clear();
        ids.clear();
        if (old == null) return;

        old.removePluginChunkTickets(plugin);
        String name = old.getName();
        Path folder = old.getWorldFolder().toPath();
        if (!Bukkit.unloadWorld(old, false)) {
            report("Could not unload " + name + ". Delete it by hand.");
            return;
        }
        // Safety: only ever delete a folder that is clearly our test world
        Path leaf = folder.getFileName();
        if (leaf == null || !leaf.toString().startsWith(PREFIX)) {
            report("Not deleting unexpected folder " + folder);
            return;
        }
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> delete(folder));
        } else {
            delete(folder);
        }
    }

    private void delete(Path folder) {
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            plugin.getLogger().info("Deleted test world " + folder.getFileName());
        } catch (IOException e) {
            plugin.getLogger().warning("Could not delete " + folder + ": " + e.getMessage());
        }
    }

    private void report(String message) {
        plugin.getLogger().info("[probe] " + message);
        if (sender instanceof org.bukkit.entity.Player player && player.isOnline()) {
            player.sendMessage("[probe] " + message);
        }
    }

    private static long mb(long bytes) {
        return bytes / (1024 * 1024);
    }

    private static long usedMb() {
        Runtime rt = Runtime.getRuntime();
        return mb(rt.totalMemory() - rt.freeMemory());
    }

    private static String seconds(long since) {
        return String.format("%.1f", (System.nanoTime() - since) / 1e9);
    }
}
