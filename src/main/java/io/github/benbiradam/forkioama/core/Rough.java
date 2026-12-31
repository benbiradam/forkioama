package io.github.benbiradam.forkioama.core;

import java.util.Arrays;

/** A region seen from far away: one point for eight blocks. Thousands of these are kept where only a hundred whole regions would find room. */
public final class Rough {
    /** Blocks to a point. */
    public static final int STEP = 8;
    private static final int SIDE = Region.SIZE / STEP;
    /** Nobody has been there. */
    public static final Rough EMPTY = new Rough();

    private final short[] height = new short[SIDE * SIDE];
    private final int[] colour = new int[SIDE * SIDE];

    private Rough() {
        Arrays.fill(height, Short.MIN_VALUE);
    }

    private Rough(Region r) {
        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE; x++) {
                int y = r.height(x * STEP + STEP / 2, z * STEP + STEP / 2);
                height[z * SIDE + x] = y == Relief.UNKNOWN ? Short.MIN_VALUE : (short) y;
                colour[z * SIDE + x] = r.colour(x * STEP + STEP / 2, z * STEP + STEP / 2);
            }
        }
    }

    public static Rough of(Region r) {
        Rough q = new Rough(r);
        for (short y : q.height) if (y != Short.MIN_VALUE) return q;
        return EMPTY;
    }

    private static int at(int x, int z) {
        return (z & Region.SIZE - 1) / STEP * SIDE + (x & Region.SIZE - 1) / STEP;
    }

    /** x and z are world blocks. {@link Relief#UNKNOWN} where nobody has been. */
    public int height(int x, int z) {
        short y = height[at(x, z)];
        return y == Short.MIN_VALUE ? Relief.UNKNOWN : y;
    }

    public int colour(int x, int z) {
        return colour[at(x, z)];
    }
}
