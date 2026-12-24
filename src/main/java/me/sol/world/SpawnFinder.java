package me.sol.world;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.List;

/** Spreads players around a circle and finds dry, solid ground near each point. */
public final class SpawnFinder {
    private SpawnFinder() {}

    public static List<Location> find(World world, int size, int count) {
        List<Location> spawns = new ArrayList<>();
        int limit = size / 2 - 3;
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * i / count;
            int x = (int) Math.round(Math.cos(angle) * size * 0.35);
            int z = (int) Math.round(Math.sin(angle) * size * 0.35);
            Location spot = near(world, x, z, limit);
            if (spot == null) spot = platform(world, x, z);
            spawns.add(spot);
        }
        return spawns;
    }

    private static Location near(World world, int cx, int cz, int limit) {
        for (int r = 0; r <= 12; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = cx + dx, z = cz + dz;
                    if (Math.abs(x) > limit || Math.abs(z) > limit) continue;
                    Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
                    if (safe(ground)) return new Location(world, x + 0.5, ground.getY() + 1, z + 0.5);
                }
            }
        }
        return null;
    }

    private static boolean safe(Block ground) {
        Material type = ground.getType();
        if (!type.isSolid() || type == Material.MAGMA_BLOCK || type == Material.CACTUS) return false;
        Block feet = ground.getRelative(0, 1, 0);
        Block head = ground.getRelative(0, 2, 0);
        return feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid();
    }

    /** For ocean or lava: a small wooden platform above the surface. */
    private static Location platform(World world, int x, int z) {
        int y = world.getHighestBlockYAt(x, z) + 1;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getBlockAt(x + dx, y, z + dz).setType(Material.OAK_PLANKS);
            }
        }
        return new Location(world, x + 0.5, y + 1, z + 0.5);
    }
}
