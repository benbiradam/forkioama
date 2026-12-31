package io.github.benbiradam.forkioama.core;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/** The surface of one chunk out of a saved world (region/r.x.z.mca), as the game writes them since 1.18. */
public final class SavedChunk {
    private static final String AIR = "minecraft:air";

    /** Names, and which one is where. */
    private record Box(String[] names, long[] which, int bits) {
        String at(int i) {
            if (which == null || names.length < 2) return names[0];
            int each = 64 / bits;
            int n = (int) (which[i / each] >>> i % each * bits) & (1 << bits) - 1;
            return n < names.length ? names[n] : names[0];
        }
    }

    // by the number of the layer of sixteen blocks they are in
    private final Map<Integer, Box> blocks = new HashMap<>();
    private final Map<Integer, Box> biomes = new HashMap<>();
    private final int[] heights = new int[256];
    private final int bottom;

    private SavedChunk(Map<String, Object> data) throws IOException {
        bottom = Nbt.number(data, "yPos", -4) * 16;
        if (!(Nbt.map(data, "Heightmaps").get("WORLD_SURFACE") instanceof long[] packed) || packed.length == 0) throw new IOException("no heights");
        int each = (255 + packed.length) / packed.length;
        int bits = 64 / each;
        for (int i = 0; i < 256; i++) heights[i] = bottom - 1 + ((int) (packed[i / each] >>> i % each * bits) & (1 << bits) - 1);
        for (Object o : Nbt.list(data, "sections")) {
            @SuppressWarnings("unchecked") Map<String, Object> s = (Map<String, Object>) o;
            int y = Nbt.number(s, "Y", 0);
            box(Nbt.map(s, "block_states"), 4, y, blocks);
            box(Nbt.map(s, "biomes"), 1, y, biomes);
        }
    }

    private static void box(Map<String, Object> from, int leastBits, int y, Map<Integer, Box> to) {
        List<?> palette = Nbt.list(from, "palette");
        if (palette.isEmpty()) return;
        String[] names = new String[palette.size()];
        for (int i = 0; i < names.length; i++) {
            @SuppressWarnings("unchecked") String name = palette.get(i) instanceof Map<?, ?> m ? Nbt.text((Map<String, Object>) m, "Name", AIR) : String.valueOf(palette.get(i));
            names[i] = name;
        }
        to.put(y, new Box(names, from.get("data") instanceof long[] d ? d : null, Math.max(leastBits, 32 - Integer.numberOfLeadingZeros(names.length - 1))));
    }

    /** Null when that chunk was never made, is not finished, or is packed in a way this does not know. */
    public static SavedChunk read(Path regions, int chunkX, int chunkZ) throws IOException {
        Path file = regions.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
        if (!Files.isRegularFile(file)) return null;
        byte[] packed;
        int how;
        try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
            long at = ((chunkZ & 31) * 32 + (chunkX & 31)) * 4L;
            if (f.length() < at + 4) return null;
            f.seek(at);
            int where = f.readInt();
            if (where >>> 8 == 0) return null;
            f.seek((where >>> 8) * 4096L);
            int length = f.readInt();
            how = f.readByte();
            if (length < 2 || length > 1 << 24 || (how & 0x80) != 0) return null; // very big ones lie in files of their own
            packed = new byte[length - 1];
            f.readFully(packed);
        }
        InputStream in = new ByteArrayInputStream(packed);
        if (how == 1) in = new GZIPInputStream(in);
        else if (how == 2) in = new InflaterInputStream(in);
        else if (how != 3) return null;
        Map<String, Object> data;
        try (DataInputStream d = new DataInputStream(new BufferedInputStream(in))) {
            data = Nbt.read(d);
        }
        String status = Nbt.text(data, "Status", "");
        if (!status.endsWith("full") || !data.containsKey("sections")) return null;
        return new SavedChunk(data);
    }

    /** Height of the highest block that is not air; x and z from 0 to 15. */
    public int height(int x, int z) {
        return heights[z << 4 | x];
    }

    public int bottom() {
        return bottom;
    }

    /** Name of a block, air where there is nothing. */
    public String block(int x, int y, int z) {
        Box s = blocks.get(y >> 4);
        return s == null ? AIR : s.at((y & 15) << 8 | z << 4 | x);
    }

    /** Name of the biome there, null when the file does not say. */
    public String biome(int x, int y, int z) {
        Box s = biomes.get(y >> 4);
        return s == null ? null : s.at((y & 15) >> 2 << 4 | z >> 2 << 2 | x >> 2);
    }
}
