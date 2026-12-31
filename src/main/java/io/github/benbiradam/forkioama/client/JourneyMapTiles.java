package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.benbiradam.forkioama.core.Names;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The day pictures JourneyMap has saved: 512 x 512 blocks each, one block to a point. They are only read, and only used where this mod has not been itself.
 * All of it happens on the thread for files.
 */
final class JourneyMapTiles {
    private static final int SIZE = 512;
    private static JourneyMapTiles last;
    private static Path lastFolder;

    private final Path folder;
    private final Map<Long, int[]> kept = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, int[]> eldest) {
            return size() > 24;
        }
    };

    /** The same seen from far away: one point for eight blocks, and when its file was written. */
    private record Small(int[] points, long time) {}

    private final Map<Long, Small> small = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Small> eldest) {
            return size() > 4096;
        }
    };
    private long until; // no new files after this moment
    private boolean late;

    private JourneyMapTiles(Path folder) {
        this.folder = folder;
    }

    /** Null when JourneyMap has nothing about this place. */
    static JourneyMapTiles of(String dimension) {
        Path folder = folder(dimension);
        if (folder == null) return null;
        if (!folder.equals(lastFolder)) {
            last = new JourneyMapTiles(folder);
            lastFolder = folder;
        }
        return last;
    }

    /** The folders JourneyMap may have made for this world: the one that is called just like it first, then the one used last. */
    static List<Path> worlds() {
        String single = Worlds.single();
        Path base = Worlds.game().resolve(Path.of("journeymap", "data", single != null ? "sp" : "mp"));
        List<Path> out = new ArrayList<>();
        if (!Files.isDirectory(base)) return out;
        String address = Worlds.address();
        Set<String> names = single != null ? Set.of(single) : Set.of(Names.journeyMapServer(Worlds.server(), address), Names.journeyMapServer(null, address));
        try (Stream<Path> all = Files.list(base)) {
            all.filter(p -> Files.isDirectory(p) && names.stream().anyMatch(n -> Names.journeyMapFolder(p.getFileName().toString(), n))).forEach(out::add);
        } catch (IOException e) {
            return out;
        }
        out.sort(Comparator.<Path, Boolean>comparing(p -> !names.contains(p.getFileName().toString())).thenComparing(p -> -Worlds.time(p)));
        return out;
    }

    private static Path folder(String dimension) {
        for (Path world : worlds()) {
            for (String name : Names.journeyMapDimension(Names.space(dimension), Names.path(dimension))) {
                Path day = world.resolve(name).resolve("day");
                if (Files.isDirectory(day)) return day;
            }
        }
        return null;
    }

    /** From now on this many nanoseconds may go into reading pictures for {@link #rough}. */
    void begin(long nanos) {
        until = System.nanoTime() + nanos;
        late = false;
    }

    /** Was there something left to read? */
    boolean late() {
        return late;
    }

    /** As {@link #colour}, for a map that shows eight blocks or more as one point. */
    int rough(int x, int z) {
        int rx = Math.floorDiv(x, SIZE);
        int rz = Math.floorDiv(z, SIZE);
        long key = (long) rx << 32 | rz & 0xFFFFFFFFL;
        Small s = small.get(key);
        if (s == null || System.nanoTime() > s.time + 30_000_000_000L) {
            if (System.nanoTime() > until) {
                late |= s == null;
                if (s == null) return -1;
            } else {
                int[] whole = read(folder.resolve(rx + "," + rz + ".png"));
                int[] points = new int[whole.length / 64];
                for (int i = 0; i < points.length; i++) points[i] = whole[(i / 64 * 8 + 4) * SIZE + i % 64 * 8 + 4];
                s = new Small(points, System.nanoTime());
                small.put(key, s);
            }
        }
        return s.points.length == 0 ? -1 : s.points[Math.floorMod(z, SIZE) / 8 * 64 + Math.floorMod(x, SIZE) / 8];
    }

    /** 0xRRGGBB, or -1 where the picture is empty. */
    int colour(int x, int z) {
        int rx = Math.floorDiv(x, SIZE);
        int rz = Math.floorDiv(z, SIZE);
        int[] tile = kept.computeIfAbsent((long) rx << 32 | rz & 0xFFFFFFFFL, k -> read(folder.resolve(rx + "," + rz + ".png")));
        return tile.length == 0 ? -1 : tile[Math.floorMod(z, SIZE) * SIZE + Math.floorMod(x, SIZE)];
    }

    private static int[] read(Path file) {
        if (!Files.isRegularFile(file)) return new int[0];
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
            if (image.getWidth() < SIZE || image.getHeight() < SIZE) return new int[0];
            int[] out = new int[SIZE * SIZE];
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int c = Game.get(image, x, y); // 0xAABBGGRR
                    out[y * SIZE + x] = c >>> 24 == 0 ? -1 : (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255;
                }
            }
            return out;
        } catch (IOException | RuntimeException beingWritten) {
            return new int[0];
        }
    }
}
