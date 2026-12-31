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
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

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

    private JourneyMapTiles(Path folder) {
        this.folder = folder;
    }

    /** Null when JourneyMap has nothing about this place. */
    static JourneyMapTiles of(ResourceKey<Level> dimension) {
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

    private static Path folder(ResourceKey<Level> dimension) {
        for (Path world : worlds()) {
            for (String name : Names.journeyMapDimension(dimension.location().getNamespace(), dimension.location().getPath())) {
                Path day = world.resolve(name).resolve("day");
                if (Files.isDirectory(day)) return day;
            }
        }
        return null;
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
