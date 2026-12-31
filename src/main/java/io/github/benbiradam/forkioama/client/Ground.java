package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.Forkioama;
import io.github.benbiradam.forkioama.core.Region;
import io.github.benbiradam.forkioama.core.Relief;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * The ground as this player has seen it. A few loaded chunks are looked at every tick, from the player outwards; what was seen is kept in regions of 256 x 256
 * blocks and written to disk, so that the map also knows the places that are not loaded. Reading and writing files happens on a thread of its own.
 */
public final class Ground {
    private static final int KEPT = 96;
    private static final int AGAIN = 20 * 20; // ticks until a chunk is looked at once more
    private static final ExecutorService FILES = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Forkioama ground");
        t.setDaemon(true);
        return t;
    });

    private static ResourceKey<Level> dimension;
    private static Path folder;
    private static final Map<Long, Region> REGIONS = new LinkedHashMap<>(64, 0.75f, true);
    private static final Map<Long, Integer> LOOKED = new HashMap<>();
    private static int ticks;
    private static int ring;
    private static int place;

    private Ground() {}

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    private static Path file(Path folder, long key) {
        return folder.resolve((int) (key >> 32) + "." + (int) key + ".ground");
    }

    /** Region of a block, from memory or from disk. May be called from any thread. */
    private static Region region(Path folder, int blockX, int blockZ) {
        long key = key(Math.floorDiv(blockX, Region.SIZE), Math.floorDiv(blockZ, Region.SIZE));
        synchronized (REGIONS) {
            Region r = REGIONS.get(key);
            if (r != null) return r;
        }
        Region loaded = Region.load(file(folder, key));
        synchronized (REGIONS) {
            if (folder != Ground.folder) return loaded; // the world has changed meanwhile
            Region other = REGIONS.putIfAbsent(key, loaded);
            return other == null ? loaded : other;
        }
    }

    static void tick(ClientLevel level, Player player) {
        if (dimension != level.dimension()) {
            close();
            dimension = level.dimension();
            folder = Worlds.folder(dimension);
        }
        ticks++;
        int budget = Settings.CHUNKS_A_TICK.get();
        int px = player.chunkPosition().x;
        int pz = player.chunkPosition().z;
        for (int tries = 0; budget > 0 && tries < 64; tries++) {
            // squares around the player, one after the other
            int side = ring * 2;
            int x = px;
            int z = pz;
            if (ring > 0) {
                int leg = place / side;
                int along = place % side;
                x += leg == 0 ? -ring + along : leg == 1 ? ring : leg == 2 ? ring - along : -ring;
                z += leg == 0 ? -ring : leg == 1 ? -ring + along : leg == 2 ? ring : ring - along;
            }
            if (++place >= Math.max(1, side * 4)) {
                place = 0;
                if (++ring > 16) ring = 0;
            }
            Integer before = LOOKED.get(key(x, z));
            if (before != null && ticks - before < AGAIN || !level.hasChunk(x, z)) continue;
            LOOKED.put(key(x, z), ticks);
            look(level, level.getChunk(x, z));
            budget--;
        }
        if (ticks % 600 == 0) {
            save(false);
            LOOKED.values().removeIf(t -> ticks - t > AGAIN * 4);
        }
    }

    /** Remembers the surface of one chunk. */
    private static void look(ClientLevel level, LevelChunk chunk) {
        int x0 = chunk.getPos().getMinBlockX();
        int z0 = chunk.getPos().getMinBlockZ();
        Path at = folder;
        long key = key(Math.floorDiv(x0, Region.SIZE), Math.floorDiv(z0, Region.SIZE));
        Region r;
        synchronized (REGIONS) {
            r = REGIONS.get(key);
        }
        if (r == null) { // from disk first, then this chunk once more
            LOOKED.remove(key(chunk.getPos().x, chunk.getPos().z));
            FILES.execute(() -> region(at, x0, z0));
            return;
        }
        boolean roof = level.dimensionType().hasCeiling();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = x0 + dx;
                int z = z0 + dz;
                int y = roof ? under(level, chunk, p, x, z) : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int bottom = level.getMinBuildHeight();
                BlockState state = chunk.getBlockState(p.set(x, y, z));
                MapColor kind = state.getMapColor(level, p);
                while (kind == MapColor.NONE && y > bottom) { // glass, torches: what is under them
                    state = chunk.getBlockState(p.set(x, --y, z));
                    kind = state.getMapColor(level, p);
                }
                if (kind == MapColor.NONE) continue;
                r.set(x, z, y, colour(level, chunk, p, kind, x, y, z));
            }
        }
    }

    /** The floor of the Nether: the first ground below the first air under its roof. */
    private static int under(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos p, int x, int z) {
        int y = level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 6;
        int bottom = level.getMinBuildHeight();
        while (y > bottom && !chunk.getBlockState(p.set(x, y, z)).isAir()) y--;
        while (y > bottom && chunk.getBlockState(p.set(x, y, z)).isAir()) y--;
        return y;
    }

    private static int colour(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos p, MapColor kind, int x, int y, int z) {
        if (kind == MapColor.WATER) {
            int deep = 0;
            while (deep < 12 && !chunk.getBlockState(p.set(x, y - deep - 1, z)).getFluidState().isEmpty()) deep++;
            return Relief.shade(level.getBlockTint(p.set(x, y, z), BiomeColors.WATER_COLOR_RESOLVER), 1.05 - deep * 0.035);
        }
        if (kind == MapColor.GRASS) return Relief.shade(level.getBlockTint(p.set(x, y, z), BiomeColors.GRASS_COLOR_RESOLVER), 0.86);
        if (kind == MapColor.PLANT) return Relief.shade(level.getBlockTint(p.set(x, y, z), BiomeColors.FOLIAGE_COLOR_RESOLVER), 0.66);
        return Relief.shade(kind.col, 0.92);
    }

    /**
     * Fills a relief with the ground about a place and lights it, on the thread for files.
     *
     * @param done called on that same thread when it is over; false when nothing came of it
     */
    static void fill(Relief relief, int centreX, int centreZ, int step, BooleanConsumer done) {
        Path at = folder;
        if (at == null || FILES.isShutdown()) {
            done.accept(false);
            return;
        }
        ResourceKey<Level> where = dimension;
        FILES.execute(() -> {
            boolean good = false;
            try {
                relief.step = step;
                relief.originX = Math.floorDiv(centreX, step) * step - Relief.N / 2 * step;
                relief.originZ = Math.floorDiv(centreZ, step) * step - Relief.N / 2 * step;
                JourneyMapTiles tiles = Settings.JOURNEYMAP.get() ? JourneyMapTiles.of(where) : null;
                int sea = 63;
                // region by region, so that none is loaded twice
                int cells = Math.max(1, Region.SIZE / step);
                for (int bz = 0; bz < Relief.N; bz += cells - Math.floorMod((relief.originZ + bz * step) / step, cells)) {
                    for (int bx = 0; bx < Relief.N; bx += cells - Math.floorMod((relief.originX + bx * step) / step, cells)) {
                        Region r = region(at, relief.originX + bx * step, relief.originZ + bz * step);
                        int ex = Math.min(Relief.N, bx + cells - Math.floorMod((relief.originX + bx * step) / step, cells));
                        int ez = Math.min(Relief.N, bz + cells - Math.floorMod((relief.originZ + bz * step) / step, cells));
                        for (int z = bz; z < ez; z++) {
                            for (int x = bx; x < ex; x++) {
                                int wx = relief.originX + x * step + step / 2;
                                int wz = relief.originZ + z * step + step / 2;
                                int i = z * Relief.N + x;
                                int y = r.height(wx, wz);
                                relief.height[i] = y;
                                relief.colour[i] = r.colour(wx, wz);
                                if (y != Relief.UNKNOWN || tiles == null) continue;
                                int c = tiles.colour(wx, wz);
                                if (c < 0) continue;
                                relief.height[i] = sea; // JourneyMap's picture has no heights: it lies flat
                                relief.colour[i] = c;
                            }
                        }
                    }
                }
                relief.light();
                good = true;
            } catch (RuntimeException e) {
                Forkioama.LOG.error("The ground could not be put together", e);
            } finally {
                done.accept(good);
            }
        });
    }

    private static void save(boolean all) {
        if (folder == null) return;
        Path at = folder;
        boolean write = Settings.REMEMBER.get();
        synchronized (REGIONS) {
            Iterator<Map.Entry<Long, Region>> it = REGIONS.entrySet().iterator();
            int over = REGIONS.size() - KEPT;
            while (it.hasNext()) { // the ones not used for longest come first
                Map.Entry<Long, Region> e = it.next();
                Region r = e.getValue();
                Path file = file(at, e.getKey());
                if (r.changed() && write) FILES.execute(() -> {
                    try {
                        r.save(file);
                    } catch (IOException x) {
                        Forkioama.LOG.warn("Could not write {}", file, x);
                    }
                });
                if (all || over-- > 0) it.remove();
            }
        }
    }

    /** The game ends: what is still to be written is written, but it does not take for ever. */
    static void finish() {
        close();
        FILES.shutdown();
        try {
            if (!FILES.awaitTermination(10, TimeUnit.SECONDS)) Forkioama.LOG.warn("Some of the ground seen last could not be written");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** The world is left. */
    static void close() {
        save(true);
        LOOKED.clear();
        dimension = null;
        folder = null;
        ring = place = 0;
    }
}
