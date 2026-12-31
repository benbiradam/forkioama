package io.github.benbiradam.forkioama.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.DeflaterOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavedChunkTest {
    /** As the game does it: numbers of so many bits, none of them across two longs. */
    private static long[] pack(int bits, int[] values) {
        int each = 64 / bits;
        long[] out = new long[(values.length + each - 1) / each];
        for (int i = 0; i < values.length; i++) out[i / each] |= (long) values[i] << i % each * bits;
        return out;
    }

    private static void save(Path folder, int cx, int cz, Map<String, ?> data) throws IOException {
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(packed))) {
            NbtWriter.write(out, data);
        }
        try (RandomAccessFile f = new RandomAccessFile(folder.resolve("r." + (cx >> 5) + "." + (cz >> 5) + ".mca").toFile(), "rw")) {
            f.setLength(8192);
            f.seek(((cz & 31) * 32 + (cx & 31)) * 4L);
            f.writeInt(2 << 8 | 1);
            f.seek(8192);
            f.writeInt(packed.size() + 1);
            f.writeByte(2);
            f.write(packed.toByteArray());
        }
    }

    @Test
    void readsTheSurface(@TempDir Path folder) throws IOException {
        int[] heights = new int[256];
        int[] blocks = new int[4096];
        for (int i = 0; i < 256; i++) {
            int y = i % 16; // the ground rises to the east, from 64 to 79
            heights[i] = 64 + y + 1 + 64;
            for (int k = 0; k <= y; k++) blocks[k << 8 | i] = k == y ? 1 : 2;
        }
        int[] biomes = new int[64];
        for (int i = 0; i < 64; i++) biomes[i] = (i >> 2 & 3) == 3 ? 1 : 0; // another one in the south
        List<Map<String, String>> palette = List.of(Map.of("Name", "minecraft:air"), Map.of("Name", "minecraft:grass_block"), Map.of("Name", "minecraft:dirt"));
        save(folder, -3, 40, Map.of("Status", "minecraft:full", "yPos", -4, "Heightmaps", Map.of("WORLD_SURFACE", pack(9, heights)), "sections", List.of(
                Map.of("Y", (byte) 3, "block_states", Map.of("palette", List.of(Map.of("Name", "minecraft:stone"))), "biomes", Map.of("palette", List.of("minecraft:plains"))),
                Map.of("Y", (byte) 4, "block_states", Map.of("palette", palette, "data", pack(4, blocks)), "biomes", Map.of("palette", List.of("minecraft:plains", "minecraft:swamp"), "data", pack(1, biomes))))));

        SavedChunk c = SavedChunk.read(folder, -3, 40);
        assertNotNull(c);
        assertEquals(-64, c.bottom());
        assertEquals(64, c.height(0, 9));
        assertEquals(79, c.height(15, 0));
        assertEquals("minecraft:grass_block", c.block(15, 79, 0));
        assertEquals("minecraft:dirt", c.block(15, 78, 0));
        assertEquals("minecraft:air", c.block(3, 68, 0));
        assertEquals("minecraft:stone", c.block(3, 50, 0));
        assertEquals("minecraft:air", c.block(3, 200, 0));
        assertEquals("minecraft:plains", c.biome(3, 68, 0));
        assertEquals("minecraft:swamp", c.biome(3, 68, 13));
        assertNull(SavedChunk.read(folder, -2, 40));
        assertNull(SavedChunk.read(folder, 500, 40));
    }

    @Test
    void waitsForChunksThatAreNotFinished(@TempDir Path folder) throws IOException {
        save(folder, 0, 0, Map.of("Status", "minecraft:noise", "yPos", -4, "sections", List.of()));
        assertNull(SavedChunk.read(folder, 0, 0));
    }
}
