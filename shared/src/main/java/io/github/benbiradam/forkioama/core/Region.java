package io.github.benbiradam.forkioama.core;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** What is remembered of 256 x 256 blocks: the height and the colour of the ground, column by column. */
public final class Region {
    public static final int SIZE = 256;
    private static final int MAGIC = 0x464B4941; // "FKIA"
    private static final int VERSION = 1;
    private static final short NONE = Short.MIN_VALUE;

    private final short[] height = new short[SIZE * SIZE];
    private final int[] colour = new int[SIZE * SIZE];
    private boolean changed;
    /** Whether everybody else who may know this ground has been asked since it was loaded. Not saved. */
    public volatile boolean asked;

    public Region() {
        Arrays.fill(height, NONE);
    }

    /** x and z are world blocks; only their place in the region counts. */
    public synchronized void set(int x, int z, int y, int rgb) {
        int i = (z & SIZE - 1) * SIZE + (x & SIZE - 1);
        if (height[i] == y && colour[i] == rgb) return;
        height[i] = (short) Math.max(-32000, Math.min(32000, y));
        colour[i] = rgb & 0xFFFFFF;
        changed = true;
    }

    /** The same for ground that was not seen but is known from elsewhere: it never replaces what is there. */
    public synchronized void add(int x, int z, int y, int rgb) {
        if (height[(z & SIZE - 1) * SIZE + (x & SIZE - 1)] == NONE) set(x, z, y, rgb);
    }

    /** {@link Relief#UNKNOWN} where nobody has been. */
    public synchronized int height(int x, int z) {
        short y = height[(z & SIZE - 1) * SIZE + (x & SIZE - 1)];
        return y == NONE ? Relief.UNKNOWN : y;
    }

    public synchronized int colour(int x, int z) {
        return colour[(z & SIZE - 1) * SIZE + (x & SIZE - 1)];
    }

    public synchronized boolean changed() {
        return changed;
    }

    /** Writes next to the old file first, so that a crash in between never leaves half a region. */
    public void save(Path file) throws IOException {
        short[] h;
        int[] c;
        synchronized (this) {
            h = height.clone();
            c = colour.clone();
            changed = false;
        }
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(fresh)), 1 << 16))) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            for (short y : h) out.writeShort(y);
            for (int rgb : c) {
                out.writeByte(rgb >> 16);
                out.writeShort(rgb);
            }
        }
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /** An empty region when there is no such file or it cannot be read. */
    public static Region load(Path file) {
        Region r = new Region();
        if (!Files.isRegularFile(file)) return r;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file)), 1 << 16))) {
            if (in.readInt() != MAGIC || in.readInt() != VERSION) return r;
            for (int i = 0; i < r.height.length; i++) r.height[i] = in.readShort();
            for (int i = 0; i < r.colour.length; i++) r.colour[i] = in.readUnsignedByte() << 16 | in.readUnsignedShort();
            return r;
        } catch (IOException broken) {
            return new Region();
        }
    }
}
