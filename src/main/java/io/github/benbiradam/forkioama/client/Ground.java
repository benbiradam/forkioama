package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.Forkioama;
import io.github.benbiradam.forkioama.core.Region;
import io.github.benbiradam.forkioama.core.Relief;
import io.github.benbiradam.forkioama.core.Rough;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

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

    private static String dimension;
    private static ClientLevel looked;
    private static volatile Path folder;
    private static final Map<Long, Region> REGIONS = new LinkedHashMap<>(64, 0.75f, true);
    private static final Map<Long, Rough> ROUGH = new HashMap<>(); // with REGIONS as their lock
    private static final Set<Long> ASKED = Collections.synchronizedSet(new HashSet<>()); // regions everybody else has been asked about
    private static final Map<Long, Integer> LOOKED = new HashMap<>();
    private static int ticks;
    private static int ring;
    private static int place;
    private static Elsewhere elsewhere;
    /** There is more to be known of the piece asked for last: ask for it again. */
    static volatile boolean unfinished;

    /** Somebody looks at the map: loaded ground is looked at more often. */
    static volatile long watched;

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

    /** Region of a block for a map that shows eight blocks or more as one point: without filling the memory with whole ones. Only on the thread for files. */
    private static Rough rough(Path folder, int blockX, int blockZ) {
        long key = key(Math.floorDiv(blockX, Region.SIZE), Math.floorDiv(blockZ, Region.SIZE));
        Region live;
        synchronized (REGIONS) {
            live = REGIONS.get(key);
            Rough known = live == null ? ROUGH.get(key) : null;
            if (known != null) return known;
        }
        if (live != null) return Rough.of(live);
        Rough made = Rough.of(Region.load(file(folder, key)));
        synchronized (REGIONS) {
            if (folder == Ground.folder) ROUGH.put(key, made);
        }
        return made;
    }

    static void tick(ClientLevel level, Player player) {
        if (looked != level) {
            close();
            looked = level;
            dimension = Game.dimension(level);
            folder = Worlds.folder(dimension);
        }
        ticks++;
        boolean open = System.nanoTime() - watched < 500_000_000L;
        int again = open ? 60 : AGAIN;
        int budget = Settings.CHUNKS_A_TICK.get() * (open ? 5 : 1);
        int widest = Math.max(4, Math.min(64, Game.view()));
        int px = Game.chunkX(player);
        int pz = Game.chunkZ(player);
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
                if (++ring > widest) ring = 0;
            }
            Integer before = LOOKED.get(key(x, z));
            if (before != null && ticks - before < again || !level.hasChunk(x, z)) continue;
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
            LOOKED.remove(key(x0 >> 4, z0 >> 4));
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
                int bottom = Game.bottom(level);
                BlockState state = chunk.getBlockState(p.set(x, y, z));
                int kind = Game.kind(state, level, p);
                while (kind == Kind.NONE && !solid(state) && y > bottom) { // glass, torches: what is under them
                    state = chunk.getBlockState(p.set(x, --y, z));
                    kind = Game.kind(state, level, p);
                }
                if (kind == Kind.NONE && !solid(state)) continue;
                r.set(x, z, y, colour(level, chunk, p, state, kind, x, y, z));
            }
        }
    }

    /** The floor of the Nether: the first ground below the first air under its roof. */
    private static int under(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos p, int x, int z) {
        int y = Game.bottom(level) + level.dimensionType().logicalHeight() - 6;
        int bottom = Game.bottom(level);
        while (y > bottom && !chunk.getBlockState(p.set(x, y, z)).isAir()) y--;
        while (y > bottom && chunk.getBlockState(p.set(x, y, z)).isAir()) y--;
        return y;
    }

    /** A block of another mod that has forgotten to say which colour it has on a map, but fills its place. */
    static boolean solid(BlockState state) {
        if (state.isAir() || !state.canOcclude()) return false;
        Skin skin = Skin.of(state);
        return skin != null && skin.cover() > 0.6;
    }

    /** From the block's own picture, or -1 when there is none or it is not wanted. */
    static int painted(BlockState state, int biome) {
        if (!Settings.TEXTURES.get() || !state.getFluidState().isEmpty()) return -1;
        Skin skin = Skin.of(state);
        return skin == null ? -1 : Relief.shade(skin.with(skin.tint() < 0 || biome == -1 ? 0xFFFFFF : biome), 1);
    }

    private static int colour(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos p, BlockState state, int kind, int x, int y, int z) {
        if (kind == Kind.WATER) {
            int deep = 0;
            while (deep < 12 && !chunk.getBlockState(p.set(x, y - deep - 1, z)).getFluidState().isEmpty()) deep++;
            return colour(kind, level.getBlockTint(p.set(x, y, z), BiomeColors.WATER_COLOR_RESOLVER), deep, true);
        }
        Skin skin = Settings.TEXTURES.get() ? Skin.of(state) : null;
        int own = skin == null ? -1 : painted(state, skin.tint() < 0 ? -1 : Game.tint(state, level, p.set(x, y, z), skin.tint()));
        if (own != -1) return own;
        int tint = kind == Kind.GRASS ? level.getBlockTint(p.set(x, y, z), BiomeColors.GRASS_COLOR_RESOLVER) : kind == Kind.LEAVES ? level.getBlockTint(p.set(x, y, z), BiomeColors.FOLIAGE_COLOR_RESOLVER) : Game.colour(kind);
        return colour(kind, tint, 0, true);
    }

    /**
     * @param tint what the biome makes of it, or the colour of the kind itself
     * @param deep blocks of water below the first
     */
    static int colour(int kind, int tint, int deep, boolean biome) {
        if (kind == Kind.WATER) return Relief.shade(tint, 1.05 - Math.max(0, Math.min(12, deep)) * 0.035);
        return Relief.shade(tint, !biome ? 0.92 : kind == Kind.GRASS ? 0.86 : kind == Kind.LEAVES ? 0.66 : 0.92);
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
        String where = dimension;
        ClientLevel level = Minecraft.getInstance().level;
        if (elsewhere == null && level != null && level == looked) elsewhere = new Elsewhere(level);
        Elsewhere others = elsewhere;
        boolean first = !unfinished;
        FILES.execute(() -> {
            boolean good = false;
            try {
                relief.step = step;
                boolean far = step >= Rough.STEP;
                Arrays.fill(relief.guessed, false);
                relief.originX = Math.floorDiv(centreX, step) * step - Relief.N / 2 * step;
                relief.originZ = Math.floorDiv(centreZ, step) * step - Relief.N / 2 * step;
                JourneyMapTiles tiles = Settings.JOURNEYMAP.get() ? JourneyMapTiles.of(where) : null;
                int sea = 62;
                if (tiles != null) tiles.begin(first ? 300_000_000L : 900_000_000L);
                unfinished = others != null && others.any() && !ask(others, at, relief, first ? 400_000_000L : 1_200_000_000L);
                // region by region, so that none is loaded twice
                int cells = Math.max(1, Region.SIZE / step);
                for (int bz = 0; bz < Relief.N; bz += cells - Math.floorMod((relief.originZ + bz * step) / step, cells)) {
                    for (int bx = 0; bx < Relief.N; bx += cells - Math.floorMod((relief.originX + bx * step) / step, cells)) {
                        Region r = far ? null : region(at, relief.originX + bx * step, relief.originZ + bz * step);
                        Rough q = far ? rough(at, relief.originX + bx * step, relief.originZ + bz * step) : null;
                        int ex = Math.min(Relief.N, bx + cells - Math.floorMod((relief.originX + bx * step) / step, cells));
                        int ez = Math.min(Relief.N, bz + cells - Math.floorMod((relief.originZ + bz * step) / step, cells));
                        for (int z = bz; z < ez; z++) {
                            for (int x = bx; x < ex; x++) {
                                int wx = relief.originX + x * step + step / 2;
                                int wz = relief.originZ + z * step + step / 2;
                                int i = z * Relief.N + x;
                                int y = far ? q.height(wx, wz) : r.height(wx, wz);
                                relief.height[i] = y;
                                relief.colour[i] = far ? q.colour(wx, wz) : r.colour(wx, wz);
                                if (y != Relief.UNKNOWN || tiles == null) continue;
                                int c = far ? tiles.rough(wx, wz) : tiles.colour(wx, wz);
                                if (c < 0) continue;
                                relief.height[i] = sea; // JourneyMap's picture has no heights: they are carried on from the ground about it
                                relief.guessed[i] = true;
                                relief.colour[i] = c;
                            }
                        }
                    }
                }
                if (tiles != null && tiles.late()) unfinished = true;
                relief.settle(sea);
                relief.light();
                good = true;
            } catch (RuntimeException e) {
                Forkioama.LOG.error("The ground could not be put together", e);
            } finally {
                done.accept(good);
            }
        });
    }

    /**
     * Asks everybody else who may know the ground of a piece, from its middle outwards, for about as long as is given.
     *
     * @return whether there was time for all of it
     */
    private static boolean ask(Elsewhere others, Path at, Relief relief, long nanos) {
        long until = System.nanoTime() + nanos;
        int blocks = Relief.N * relief.step;
        List<int[]> corners = new ArrayList<>();
        for (int z = Math.floorDiv(relief.originZ, Region.SIZE); z * Region.SIZE < relief.originZ + blocks; z++) {
            for (int x = Math.floorDiv(relief.originX, Region.SIZE); x * Region.SIZE < relief.originX + blocks; x++) corners.add(new int[] {x * Region.SIZE, z * Region.SIZE});
        }
        double mx = relief.originX + (blocks - Region.SIZE) / 2.0;
        double mz = relief.originZ + (blocks - Region.SIZE) / 2.0;
        corners.sort(Comparator.comparingDouble(c -> Math.hypot(c[0] - mx, c[1] - mz)));
        for (int[] c : corners) {
            long key = key(Math.floorDiv(c[0], Region.SIZE), Math.floorDiv(c[1], Region.SIZE));
            if (ASKED.contains(key)) continue;
            if (System.nanoTime() > until || at != folder) return false;
            ASKED.add(key);
            others.add(region(at, c[0], c[1]), c[0], c[1]);
            boolean many;
            synchronized (REGIONS) {
                ROUGH.remove(key);
                many = REGIONS.size() > KEPT * 2;
            }
            if (many) save(false);
        }
        return true;
    }

    private static void save(boolean all) {
        if (folder == null) return;
        Path at = folder;
        boolean write = Settings.REMEMBER.get();
        synchronized (REGIONS) {
            if (all) ROUGH.clear();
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
                if (!all && over-- <= 0) continue;
                if (!all) {
                    ROUGH.put(e.getKey(), Rough.of(r));
                    if (!write) ASKED.remove(e.getKey()); // nobody has written it down
                }
                it.remove();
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
        ASKED.clear();
        dimension = null;
        looked = null;
        folder = null;
        elsewhere = null;
        unfinished = false;
        ring = place = 0;
    }
}
