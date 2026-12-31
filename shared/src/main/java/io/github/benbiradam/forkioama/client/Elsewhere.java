package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.core.Names;
import io.github.benbiradam.forkioama.core.Region;
import io.github.benbiradam.forkioama.core.Relief;
import io.github.benbiradam.forkioama.core.SavedChunk;
import io.github.benbiradam.forkioama.core.XaeroMap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

/**
 * Ground that was not seen with this mod but is known from elsewhere: from what Xaero's World Map has saved and, in single player, from the saved world itself.
 * It has real heights, so it is as good as one's own. Made on the game's thread, used on the one for files.
 */
final class Elsewhere {
    private final ClientLevel level;
    private final boolean roof;
    private final int underRoof;
    private final List<Path> xaero;
    private final Path saved;
    private final Map<String, Optional<Block>> blocks = new HashMap<>();
    private final Map<String, Optional<Biome>> biomes = new HashMap<>();
    private final Map<Path, Optional<XaeroMap>> read = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Path, Optional<XaeroMap>> eldest) {
            return size() > 6;
        }
    };

    Elsewhere(ClientLevel level) {
        this.level = level;
        roof = level.dimensionType().hasCeiling();
        underRoof = Game.bottom(level) + level.dimensionType().logicalHeight() - 6;
        xaero = Settings.XAERO.get() ? xaero(level.dimension()) : List.of();
        saved = Settings.SAVED_WORLD.get() ? Worlds.regions(level.dimension()) : null;
    }

    /** Is there anything to ask at all? */
    boolean any() {
        return !xaero.isEmpty() || saved != null;
    }

    /** Adds what is known to a region. x and z are its north-west corner. */
    void add(Region r, int x0, int z0) {
        for (Path folder : xaero) fromXaero(r, folder, x0, z0);
        if (saved != null) for (int z = 0; z < Region.SIZE; z += 16) for (int x = 0; x < Region.SIZE; x += 16) fromSave(r, x0 + x, z0 + z);
    }

    // ---- Xaero's World Map ----------------------------------------------------------------------------------------------------------------

    /** The folders with its regions for this dimension: usually one; under a roof one for each layer of caves, the upper ones first. */
    private List<Path> xaero(ResourceKey<Level> dimension) {
        String single = Worlds.single();
        String address = Worlds.address();
        List<String> names = single != null ? Names.xaeroMapWorld(single) : Names.xaeroServer(address == null ? "" : address, false);
        String inside = Names.xaeroMapDimension(dimension.location().getNamespace(), dimension.location().getPath());
        for (Path base : new Path[] {Worlds.game().resolve(Path.of("xaero", "world-map")), Worlds.game().resolve("XaeroWorldMap")}) {
            for (String name : names) {
                try {
                    Path at = base.resolve(name).resolve(inside);
                    if (!Files.isDirectory(at)) continue;
                    List<Path> maps = new ArrayList<>(folders(at)); // a server can be several worlds behind one address: the one used last
                    maps.removeIf(p -> !p.getFileName().toString().matches("(mw|cm\\$).*"));
                    maps.sort(Comparator.comparing(p -> -Worlds.time(p)));
                    Path map = maps.isEmpty() ? at : maps.get(0);
                    if (!roof) return List.of(map);
                    List<Path> layers = new ArrayList<>(folders(map.resolve("caves")));
                    layers.removeIf(p -> !p.getFileName().toString().matches("-?\\d{1,4}") || Integer.parseInt(p.getFileName().toString()) * 16 > underRoof);
                    layers.sort(Comparator.comparing(p -> -Integer.parseInt(p.getFileName().toString())));
                    return layers;
                } catch (InvalidPathException odd) {
                    continue;
                }
            }
        }
        return List.of();
    }

    private static List<Path> folders(Path in) {
        if (!Files.isDirectory(in)) return List.of();
        try (Stream<Path> all = Files.list(in)) {
            return all.filter(Files::isDirectory).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private void fromXaero(Region r, Path folder, int x0, int z0) {
        Path file = folder.resolve(Math.floorDiv(x0, XaeroMap.SIZE) + "_" + Math.floorDiv(z0, XaeroMap.SIZE) + ".zip");
        XaeroMap m = read.computeIfAbsent(file, f -> {
            if (!Files.isRegularFile(f)) return Optional.empty();
            try (InputStream in = Files.newInputStream(f)) {
                return Optional.ofNullable(XaeroMap.read(in));
            } catch (IOException | RuntimeException beingWritten) {
                return Optional.empty();
            }
        }).orElse(null);
        if (m == null) return;
        for (int z = z0; z < z0 + Region.SIZE; z++) {
            for (int x = x0; x < x0 + Region.SIZE; x++) {
                int i = Math.floorMod(z, XaeroMap.SIZE) * XaeroMap.SIZE + Math.floorMod(x, XaeroMap.SIZE);
                int y = m.ground[i];
                if (y == Relief.UNKNOWN || r.height(x, z) != Relief.UNKNOWN) continue;
                String biome = m.biome[i] < 0 ? null : m.biomes.get(m.biome[i]);
                int deep = m.top[i] - y;
                MapColor over = m.over[i] < 0 ? MapColor.NONE : kind(m.blocks.get(m.over[i]));
                if (over != MapColor.NONE) {
                    r.add(x, z, m.top[i], colour(m.blocks.get(m.over[i]), over, biome, x, z, deep - 1));
                    continue;
                }
                MapColor kind = kind(m.blocks.get(m.block[i]));
                if (kind != MapColor.NONE) r.add(x, z, y, colour(m.blocks.get(m.block[i]), kind, biome, x, z, 0));
            }
        }
    }

    // ---- the saved world ------------------------------------------------------------------------------------------------------------------

    private void fromSave(Region r, int x0, int z0) {
        boolean missing = false;
        for (int i = 0; i < 256 && !missing; i++) missing = r.height(x0 + (i & 15), z0 + (i >> 4)) == Relief.UNKNOWN;
        if (!missing) return;
        try {
            SavedChunk c = SavedChunk.read(saved, x0 >> 4, z0 >> 4);
            if (c == null) return;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int y = c.height(x, z);
                    if (roof) {
                        y = Math.min(y, underRoof);
                        while (y > c.bottom() && !air(c.block(x, y, z))) y--;
                        while (y > c.bottom() && air(c.block(x, y, z))) y--;
                    }
                    MapColor kind = kind(c.block(x, y, z));
                    while (kind == MapColor.NONE && y > c.bottom()) kind = kind(c.block(x, --y, z));
                    if (kind == MapColor.NONE) continue;
                    int deep = 0;
                    if (kind == MapColor.WATER) while (deep < 12 && kind(c.block(x, y - deep - 1, z)) == MapColor.WATER) deep++;
                    r.add(x0 + x, z0 + z, y, colour(c.block(x, y, z), kind, c.biome(x, y, z), x0 + x, z0 + z, deep));
                }
            }
        } catch (IOException | RuntimeException beingWritten) {
            // the game writes to these files while it runs: another time then
        }
    }

    private static boolean air(String block) {
        return block.equals("minecraft:air") || block.equals("minecraft:cave_air") || block.equals("minecraft:void_air");
    }

    // ---- colours --------------------------------------------------------------------------------------------------------------------------

    /** A block nobody knows any more, from a mod that is gone, is stone. */
    /** As it says itself; a full block that says nothing counts as stone, its picture gives the colour. */
    private static MapColor kind(Block b) {
        MapColor said = b.defaultMapColor();
        return said == MapColor.NONE && Ground.solid(b.defaultBlockState()) ? MapColor.STONE : said;
    }

    private MapColor kind(String block) {
        return blocks.computeIfAbsent(block, b -> Optional.ofNullable(Game.block(b))).map(Elsewhere::kind).orElse(MapColor.STONE);
    }

    private int colour(String block, MapColor kind, String biomeName, int x, int z, int deep) {
        Biome biome = biomeName == null ? null : biomes.computeIfAbsent(biomeName, b -> Optional.ofNullable(Game.biome(level, b))).orElse(null);
        Block known = kind == MapColor.WATER ? null : blocks.computeIfAbsent(block, b -> Optional.ofNullable(Game.block(b))).orElse(null);
        if (known != null) {
            boolean leaves = kind == MapColor.PLANT; // foliage and grass have colours of their own in every biome
            int own = Ground.painted(known.defaultBlockState(), biome == null ? leaves ? 0x59AE30 : 0x7CBD6B : leaves ? biome.getFoliageColor() : biome.getGrassColor(x, z));
            if (own != -1) return own;
        }
        return Ground.colour(kind, kind != MapColor.WATER && kind != MapColor.GRASS && kind != MapColor.PLANT || biome == null ? kind.col
                : kind == MapColor.WATER ? biome.getWaterColor() : kind == MapColor.GRASS ? biome.getGrassColor(x, z) : biome.getFoliageColor(), deep, biome != null);
    }
}
