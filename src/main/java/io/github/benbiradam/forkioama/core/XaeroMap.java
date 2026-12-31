package io.github.benbiradam.forkioama.core;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipInputStream;

/**
 * One region of what Xaero's World Map has saved: 512 x 512 blocks with height, block and biome of the ground, and what lies over it (water mostly).
 * Only read, never written. The layout is the one of its versions 1 to 6.8; newer ones are left alone.
 */
public final class XaeroMap {
    public static final int SIZE = 512;
    private static final int NEWEST_MAJOR = 6;
    private static final int NEWEST_MINOR = 8;

    /** Height of the ground, {@link Relief#UNKNOWN} where nothing is known, and of what lies on it; row by row from the north-west corner. */
    public final int[] ground = new int[SIZE * SIZE];
    public final int[] top = new int[SIZE * SIZE];
    /** Which of {@link #blocks} the ground is, which one lies over it (-1: none), which of {@link #biomes} it is in (-1: not said). */
    public final int[] block = new int[SIZE * SIZE];
    public final int[] over = new int[SIZE * SIZE];
    public final int[] biome = new int[SIZE * SIZE];
    /** Names such as minecraft:stone. The first two are always grass and water. */
    public final List<String> blocks = new ArrayList<>(List.of("minecraft:grass_block", "minecraft:water"));
    public final List<String> biomes = new ArrayList<>();

    private final List<Integer> palette = new ArrayList<>(); // the file's own numbering of blocks
    private int major;
    private int minor;
    private boolean plainColours;

    private XaeroMap() {
        Arrays.fill(ground, Relief.UNKNOWN);
        Arrays.fill(top, Relief.UNKNOWN);
        Arrays.fill(over, -1);
        Arrays.fill(biome, -1);
    }

    /** Reads a region.zip. Null when it is of a version this does not know. */
    public static XaeroMap read(InputStream file) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(file)) {
            if (zip.getNextEntry() == null) return null;
            XaeroMap m = new XaeroMap();
            return m.all(new DataInputStream(new BufferedInputStream(zip, 1 << 16))) ? m : null;
        }
    }

    private boolean all(DataInputStream in) throws IOException {
        if (in.read() != 255) return false; // from before it had version numbers
        int version = in.readInt();
        major = version >> 16 & 0xFFFF;
        minor = version & 0xFFFF;
        if (major < 1 || major > NEWEST_MAJOR || minor > NEWEST_MINOR) return false;
        boolean later = major == 2 && minor >= 5 && in.read() == 1;
        plainColours = minor < 5 || major <= 2 && !later;
        for (int at; (at = in.read()) != -1; ) {
            int px = (at >> 4) * 64;
            int pz = (at & 15) * 64;
            if (px >= SIZE || pz >= SIZE) throw new IOException("a piece outside the region");
            for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) chunk(in, px + i * 16, pz + j * 16);
        }
        return true;
    }

    private void chunk(DataInputStream in, int x0, int z0) throws IOException {
        int first = in.readInt();
        if (first == -1) return;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                column(in, x == 0 && z == 0 ? first : in.readInt(), (z0 + z) * SIZE + x0 + x);
            }
        }
        if (minor >= 4) in.read();
        if (minor >= 6) in.readInt();
        if (minor >= 7) in.read();
    }

    private void column(DataInputStream in, int bits, int i) throws IOException {
        block[i] = (bits & 1) == 0 ? 0 : state(in, (bits & 0x200000) != 0);
        int y;
        if ((bits & 0x40) != 0) y = in.read();
        else y = (bits >> 12 & 0xFF | (bits >> (minor >= 4 ? 25 : 24) & 0xF) << 8) << 20 >> 20;
        ground[i] = y;
        top[i] = y;
        if (minor >= 4 && (bits & 0x1000000) != 0) top[i] = y + (in.read() - y & 0xFF); // only the low byte is there, and it is never below the ground
        if ((bits & 2) != 0) for (int n = in.read(), k = 0; k < n; k++) {
            int lies = overlay(in);
            if (k == 0) over[i] = lies;
        }
        int kind = plainColours ? bits >> 2 & 3 : 0;
        if (kind == 3) in.readInt();
        if (kind == 1 || kind == 2 || (bits & 0x100000) != 0) biome[i] = biome(in, bits);
        if (minor == 2 && (bits & 0x10) != 0) in.read();
    }

    private int overlay(DataInputStream in) throws IOException {
        int bits = in.readInt();
        int is = (bits & 1) == 0 ? 1 : state(in, (bits & 0x400) != 0);
        if (minor < 1 && (bits & 2) != 0) in.readInt();
        if ((plainColours && (bits >> 8 & 3) == 2) || (bits & 4) != 0) in.readInt();
        if (minor < 8 && (bits & 8) != 0) in.readInt();
        return is;
    }

    private int state(DataInputStream in, boolean isNew) throws IOException {
        if (!isNew) {
            int n = in.readInt();
            if (n < 0 || n >= palette.size()) throw new IOException("block " + n + " of " + palette.size());
            return palette.get(n);
        }
        String name = Nbt.text(Nbt.read(in), "Name", "minecraft:stone");
        int at = blocks.indexOf(name);
        if (at < 0) {
            at = blocks.size();
            blocks.add(name);
        }
        palette.add(at);
        return at;
    }

    private int biome(DataInputStream in, int bits) throws IOException {
        if (major < 4) { // numbers of the old game: not worth a table
            int b = in.read();
            if (minor >= 3 && b == 255) in.readInt();
            return -1;
        }
        if ((bits & 0x400000) != 0) {
            biomes.add((bits & 0x800000) != 0 ? "#" + in.readInt() : in.readUTF());
            return biomes.size() - 1;
        }
        int n = in.readInt();
        if (n < 0 || n >= biomes.size()) throw new EOFException("biome " + n + " of " + biomes.size());
        return n;
    }
}
