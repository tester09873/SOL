package me.sol.world;

import me.sol.Main;
import org.bukkit.Bukkit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/** Deletes temporary worlds. Refuses any folder that does not have one of our prefixes. */
public final class WorldFiles {
    public static final String MATCH_PREFIX = "sol_match_";
    private static final String PROBE_PREFIX = "sol_probe_";

    private WorldFiles() {}

    private static boolean temporary(Path folder) {
        Path leaf = folder.getFileName();
        return leaf != null && (leaf.toString().startsWith(MATCH_PREFIX)
                || leaf.toString().startsWith(PROBE_PREFIX));
    }

    /** Removes worlds left behind by a crash. */
    public static void deleteLeftovers(Main plugin) {
        Path parent = Bukkit.getWorlds().get(0).getWorldFolder().toPath().getParent();
        if (parent == null) return;
        try (Stream<Path> folders = Files.list(parent)) {
            folders.filter(f -> temporary(f) && Bukkit.getWorld(f.getFileName().toString()) == null)
                    .toList().forEach(f -> delete(plugin, f));
        } catch (IOException e) {
            plugin.getLogger().warning("Could not look for old worlds: " + e.getMessage());
        }
    }

    public static void delete(Main plugin, Path folder) {
        if (!temporary(folder)) {
            plugin.getLogger().warning("Not deleting unexpected folder " + folder);
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            plugin.getLogger().info("Deleted world " + folder.getFileName());
        } catch (IOException e) {
            plugin.getLogger().warning("Could not delete " + folder + ": " + e.getMessage());
        }
    }
}
