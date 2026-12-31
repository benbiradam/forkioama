package io.github.benbiradam.forkioama.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

class XaeroMapTest {
    private static final int VERSION = 6 << 16 | 8;

    private interface Body {
        void write(DataOutputStream out) throws IOException;
    }

    private static XaeroMap map(int version, Body body) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(all)) {
            zip.putNextEntry(new ZipEntry("region.xaero"));
            DataOutputStream out = new DataOutputStream(zip);
            out.write(255);
            out.writeInt(version);
            body.write(out);
            out.flush();
            zip.closeEntry();
        }
        return XaeroMap.read(new ByteArrayInputStream(all.toByteArray()));
    }

    /** height is kept in twelve bits, in two places */
    private static int height(int y) {
        return (y & 0xFF) << 12 | (y >> 8 & 0xF) << 25;
    }

    /** One chunk, the second to the east of the first in the piece at 1, 2: stone hill, grass, and a lake with a bed of sand. */
    private static void oneChunk(DataOutputStream out) throws IOException {
        out.write(1 << 4 | 2);
        for (int j = 0; j < 4; j++) out.writeInt(-1); // the column of chunks at the western edge
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                boolean first = x == 0 && z == 0;
                if (z < 5) { // a stone hill, up to 260 high, in a biome
                    out.writeInt(1 | (first ? 0x200000 | 0x400000 : 0) | 0x100000 | height(250 + x));
                    if (first) NbtWriter.write(out, Map.of("Name", "minecraft:stone"));
                    else out.writeInt(0);
                    if (first) out.writeUTF("minecraft:windswept_hills");
                    else out.writeInt(0);
                } else if (z < 10) { // grass, below nought
                    out.writeInt(height(-20));
                } else { // sand under five blocks of water, of which the lowest byte of the top is kept
                    boolean sand = x == 0 && z == 10;
                    out.writeInt(1 | 2 | (sand ? 0x200000 : 0) | 0x1000000 | height(58));
                    if (sand) NbtWriter.write(out, Map.of("Name", "minecraft:sand", "Properties", Map.of("odd", "1")));
                    else out.writeInt(1);
                    out.write(63);
                    out.write(1);
                    out.writeInt(5 << 11);
                }
            }
        }
        out.write(1);
        out.writeInt(Integer.MAX_VALUE);
        out.write(0);
        for (int n = 0; n < 11; n++) out.writeInt(-1);
    }

    @Test
    void readsHeightsBlocksWaterAndBiomes() throws IOException {
        XaeroMap m = map(VERSION, XaeroMapTest::oneChunk);
        assertNotNull(m);
        int x0 = 64 + 16;
        int z0 = 128;
        int hill = (z0 + 4) * XaeroMap.SIZE + x0 + 10;
        assertEquals(260, m.ground[hill]);
        assertEquals("minecraft:stone", m.blocks.get(m.block[hill]));
        assertEquals("minecraft:windswept_hills", m.biomes.get(m.biome[hill]));
        assertEquals(-1, m.over[hill]);
        int grass = (z0 + 7) * XaeroMap.SIZE + x0;
        assertEquals(-20, m.ground[grass]);
        assertEquals("minecraft:grass_block", m.blocks.get(m.block[grass]));
        assertEquals(-1, m.biome[grass]);
        int lake = (z0 + 15) * XaeroMap.SIZE + x0 + 15;
        assertEquals(58, m.ground[lake]);
        assertEquals(63, m.top[lake]);
        assertEquals("minecraft:sand", m.blocks.get(m.block[lake]));
        assertEquals("minecraft:water", m.blocks.get(m.over[lake]));
        assertEquals(Relief.UNKNOWN, m.ground[z0 * XaeroMap.SIZE + x0 - 1]);
        assertEquals(Relief.UNKNOWN, m.ground[0]);
    }

    @Test
    void theTopMayBeBelowNoughtOrOverAByte() throws IOException {
        XaeroMap m = map(VERSION, out -> {
            out.write(0);
            for (int i = 0; i < 256; i++) {
                boolean low = i % 16 < 8;
                out.writeInt(2 | 0x1000000 | height(low ? -5 : 250));
                out.write(low ? 3 : 259 & 0xFF);
                out.write(1);
                out.writeInt(0);
            }
            out.write(1);
            out.writeInt(0);
            out.write(0);
            for (int n = 0; n < 15; n++) out.writeInt(-1);
        });
        assertEquals(3, m.top[0]);
        assertEquals(259, m.top[8 * XaeroMap.SIZE]);
    }

    @Test
    void leavesNewerFilesAlone() throws IOException {
        assertNull(map(7 << 16, XaeroMapTest::oneChunk));
        assertNull(map(6 << 16 | 9, XaeroMapTest::oneChunk));
    }

    @Test
    void doesNotGuessWhenAFileIsBroken() {
        assertThrows(IOException.class, () -> map(VERSION, out -> {
            out.write(0);
            out.writeInt(1);
            out.writeInt(4000); // a block nobody has named yet
        }));
    }
}
