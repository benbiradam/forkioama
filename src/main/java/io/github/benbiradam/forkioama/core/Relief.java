package io.github.benbiradam.forkioama.core;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * A square piece of country as a model on a table: seen from the side, with its layers at the cut edge, lit from the north-west, with the shadows its hills throw.
 *
 * <p>It is drawn on the CPU, one picture column after the other, walking away from the viewer and only ever filling what is still free above what is already drawn
 * (the old "voxel space" idea, with a parallel projection). That makes it independent of the graphics card, and because every point of the picture remembers the
 * cell it shows, finding the block under the mouse is a lookup.
 *
 * <p>No Minecraft classes in here, so it can be tested on its own.
 */
public final class Relief {
    /** Cells on a side. */
    public static final int N = 256;
    /** Height of a cell nobody has seen yet. */
    public static final int UNKNOWN = Integer.MIN_VALUE;

    /** The highest block of every cell, row by row from the north-west corner. One stands on top of it, a block higher. */
    public final int[] height = new int[N * N];
    /** Colour of every cell, 0xRRGGBB. */
    public final int[] colour = new int[N * N];
    /** Cells whose height is not known but worked out from the ground about them, see {@link #settle}. */
    public final boolean[] guessed = new boolean[N * N];
    private final int[] lit = new int[N * N];

    /** Blocks to a cell, and the block of the north-west corner. */
    public int step = 1;
    public int originX;
    public int originZ;

    public boolean shadows = true;
    public boolean contours = true;
    /** How much steeper than life hills are shown. */
    public double exaggeration = 1.35;

    /** View: turn (0: north is up), angle above the horizon, picture points to a cell, the cell in the middle of the picture and the height there. */
    public double yaw;
    public double tilt = Math.toRadians(38);
    public double zoom = 2;
    public double middleX = N / 2.0;
    public double middleZ = N / 2.0;
    public double middleHeight = 64;

    private int width;
    private int depth;
    private int[] pixels = new int[0];
    private int[] cells = new int[0];
    private int lowest = 62;
    private int highest = 62;

    public int width() {
        return width;
    }

    public int height() {
        return depth;
    }

    /** The picture, 0xAABBGGRR, row by row from the top. */
    public int[] pixels() {
        return pixels;
    }

    public int lowest() {
        return lowest;
    }

    public int highest() {
        return highest;
    }

    /**
     * Gives the {@link #guessed} cells a height: that of the known ground about them, softly carried on. What looks like water lies at the level of the sea at most.
     */
    public void settle(int sea) {
        boolean any = false;
        for (boolean b : guessed) any |= b;
        if (!any) return;
        int levels = Integer.numberOfTrailingZeros(N) + 1;
        float[][] sum = new float[levels][];
        float[][] many = new float[levels][];
        sum[0] = new float[N * N];
        many[0] = new float[N * N];
        for (int i = 0; i < N * N; i++) {
            if (guessed[i] || height[i] == UNKNOWN) continue;
            sum[0][i] = height[i];
            many[0][i] = 1;
        }
        for (int l = 1, n = N / 2; l < levels; l++, n /= 2) {
            sum[l] = new float[n * n];
            many[l] = new float[n * n];
            for (int i = 0; i < n * n; i++) {
                int z = i / n * 2;
                int x = i % n * 2;
                for (int k = 0; k < 4; k++) {
                    int from = (z + k / 2) * n * 2 + x + k % 2;
                    sum[l][i] += sum[l - 1][from];
                    many[l][i] += many[l - 1][from];
                }
            }
        }
        float[] above = {many[levels - 1][0] > 0 ? sum[levels - 1][0] / many[levels - 1][0] : sea};
        for (int l = levels - 2, n = 2; l >= 0; l--, n *= 2) {
            float[] here = new float[n * n];
            for (int i = 0; i < n * n; i++) {
                float x = (i % n + 0.5f) / 2 - 0.5f;
                float z = (i / n + 0.5f) / 2 - 0.5f;
                float soft = between(above, n / 2, x, z);
                float full = l == 0 ? 1 : 1 << 2 * l;
                float k = many[l][i] / full; // how much of this square is known
                here[i] = many[l][i] > 0 ? soft + (sum[l][i] / many[l][i] - soft) * Math.min(1, k * 2) : soft;
            }
            above = here;
        }
        for (int i = 0; i < N * N; i++) {
            if (!guessed[i]) continue;
            int c = colour[i];
            boolean water = (c & 255) > (c >> 16 & 255) * 1.35 && (c & 255) > (c >> 8 & 255);
            height[i] = water ? Math.min(sea, Math.round(above[i])) : Math.round(above[i]);
        }
    }

    private static float between(float[] of, int n, float x, float z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        float fx = x - x0;
        float fz = z - z0;
        int xa = Math.max(0, x0);
        int xb = Math.min(n - 1, x0 + 1);
        int za = Math.max(0, z0) * n;
        int zb = Math.min(n - 1, z0 + 1) * n;
        return (of[za + xa] * (1 - fx) + of[za + xb] * fx) * (1 - fz) + (of[zb + xa] * (1 - fx) + of[zb + xb] * fx) * fz;
    }

    /** Whether the height at a block is only worked out from the ground about it. */
    public boolean guessedAt(double worldX, double worldZ) {
        int x = Math.floorDiv((int) Math.floor(worldX) - originX, step);
        int z = Math.floorDiv((int) Math.floor(worldZ) - originZ, step);
        return x >= 0 && z >= 0 && x < N && z < N && guessed[z * N + x];
    }

    /** Works out sun, shadow and height lines. Call it when heights or colours have changed. */
    public void light() {
        lowest = Integer.MAX_VALUE;
        highest = Integer.MIN_VALUE;
        for (int y : height) {
            if (y == UNKNOWN) continue;
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }
        if (lowest == Integer.MAX_VALUE) lowest = highest = 62;
        float[] shadow = new float[N * N]; // how high the shadow of what stands north-west of it reaches over each cell
        int every = step <= 2 ? 10 : step <= 4 ? 20 : step <= 16 ? 50 : 100;
        for (int z = 0; z < N; z++) {
            for (int x = 0; x < N; x++) {
                int i = z * N + x;
                int y = height[i];
                if (y == UNKNOWN) {
                    lit[i] = (x + z & 7) == 0 || (x - z & 7) == 0 ? 0x37342E : 0x2B2925;
                    shadow[i] = -1e9f;
                    continue;
                }
                float over = -1e9f;
                if (x > 0 && z > 0) {
                    int k = i - N - 1;
                    over = Math.max(shadow[k], height[k] == UNKNOWN ? -1e9f : height[k]) - step * 1.19f; // the sun stands 40 degrees high
                }
                shadow[i] = over;
                int west = x > 0 && height[i - 1] != UNKNOWN ? height[i - 1] : y;
                int north = z > 0 && height[i - N] != UNKNOWN ? height[i - N] : y;
                double slope = (y - west + y - north) / (double) step;
                double light = 1 + clamp(slope * 0.16, -0.34, 0.26);
                if (shadows && over > y + 0.5) light *= 0.62;
                if (contours && (Math.floorDiv(y, every) != Math.floorDiv(Math.min(west, north), every) || Math.floorDiv(y, every) != Math.floorDiv(Math.max(west, north), every))) light *= 0.80;
                lit[i] = shade(colour[i], light);
            }
        }
    }

    /** Draws the picture. background: 0xAABBGGRR of the table it stands on. */
    public void draw(int pictureWidth, int pictureHeight, int background) {
        if (pixels.length != pictureWidth * pictureHeight) {
            pixels = new int[pictureWidth * pictureHeight];
            cells = new int[pictureWidth * pictureHeight];
        }
        width = pictureWidth;
        depth = pictureHeight;
        Arrays.fill(pixels, background);
        Arrays.fill(cells, -1);
        View v = new View(Math.cos(yaw), Math.sin(yaw), Math.sin(tilt) * zoom, Math.cos(tilt) * exaggeration / step * zoom, lowest - Math.max(10, step * 5));
        IntStream stream = IntStream.range(0, width);
        (width * depth > 60_000 ? stream.parallel() : stream).forEach(x -> column(x, v));
    }

    /** away: picture points up for one cell away from the viewer; up: for one block of height; foot: where the model ends below */
    private record View(double cos, double sin, double away, double up, double foot) {}

    private void column(int px, View v) {
        double right = (px + 0.5 - width / 2.0) / zoom;
        double startX = middleX + right * v.cos;
        double startZ = middleZ + right * v.sin;
        // the look runs along (sin, -cos): between which distances is it over the piece?
        double from = -1e9;
        double to = 1e9;
        if (Math.abs(v.sin) > 1e-9) {
            double a = -startX / v.sin;
            double b = (N - startX) / v.sin;
            from = Math.max(from, Math.min(a, b));
            to = Math.min(to, Math.max(a, b));
        } else if (startX < 0 || startX >= N) return;
        if (Math.abs(v.cos) > 1e-9) {
            double a = startZ / v.cos;
            double b = (startZ - N) / v.cos;
            from = Math.max(from, Math.min(a, b));
            to = Math.min(to, Math.max(a, b));
        } else if (startZ < 0 || startZ >= N) return;
        if (from >= to) return;
        boolean flank = Math.abs(v.sin) > 1e-9 && Math.abs(from - Math.min(-startX / v.sin, (N - startX) / v.sin)) < 1e-6;
        from += 1e-6;
        to -= 1e-6;
        double stride = clamp(1 / zoom, 0.25, 1);
        double centre = depth / 2.0;
        int done = -1; // the highest row that is filled, counted from below
        double last = v.foot;
        int before = -1;
        for (double d = from; d <= to && done < depth - 1; d += stride) {
            int x = (int) Math.floor(startX + d * v.sin);
            int z = (int) Math.floor(startZ - d * v.cos);
            if (x < 0 || z < 0 || x >= N || z >= N) continue;
            int i = z * N + x;
            int y = height[i];
            double top = y == UNKNOWN ? lowest : y;
            double row = centre + d * v.away;
            int head = (int) Math.floor(row + (top + 1 - middleHeight) * v.up);
            if (before < 0) {
                edge(px, i, x, z, y, top, row, head, flank ? 0.78 : 0.62, v);
                done = Math.max(done, head - 1);
            } else {
                int foot = (int) Math.floor(row + (last + 1 - middleHeight) * v.up);
                boolean wall = top > last && before != i;
                int face = wall ? abgr(shade(colour[i], fromTheSide(before, x, z, y, startX + d * v.sin, startZ - d * v.cos, v) ? 0.60 : 0.74)) : 0;
                int light = abgr(lit[i]);
                int end = Math.min(head, depth - 1);
                for (int q = Math.max(0, done + 1); q <= end; q++) dot(px, q, wall && q >= foot && q < head ? face : light, i);
                done = Math.max(done, end);
            }
            last = top;
            before = i;
        }
    }

    /** Which side of a wall is seen: the one across x or the one across z. When a stride went over a corner, the cell in between tells. */
    private boolean fromTheSide(int before, int x, int z, int y, double atX, double atZ, View v) {
        int oldX = before % N;
        int oldZ = before / N;
        if (oldX == x || oldZ == z) return oldX != x;
        boolean xFirst = (v.sin > 0 ? atX - x : x + 1 - atX) / Math.abs(v.sin) > (v.cos > 0 ? z + 1 - atZ : atZ - z) / Math.abs(v.cos);
        boolean stoodThere = (xFirst ? height[oldZ * N + x] : height[z * N + oldX]) >= y;
        return xFirst == stoodThere;
    }

    /** The cut: a skin of what grows there, earth, stone, and the board under it. */
    private void edge(int px, int i, int x, int z, int y, double top, double row, int head, double light, View v) {
        int foot = (int) Math.floor(row + (v.foot - middleHeight) * v.up);
        for (int q = Math.max(0, foot - 3); q < Math.min(depth, head); q++) {
            double under = (head - q) / v.up;
            int c;
            if (q < foot) c = 0x4A3826;
            else if (y == UNKNOWN) c = 0x2B2925;
            else if (under < 1.2) c = colour[i];
            else if (under < 4.5) c = 0x7A5A3C;
            else c = (hash(x, z, (int) (top - under)) & 7) == 0 ? 0x5C5C5E : 0x6E6E70;
            dot(px, q, abgr(shade(c, q < foot ? 1 : light)), i);
        }
    }

    private void dot(int x, int up, int colour, int cell) {
        int at = (depth - 1 - up) * width + x;
        pixels[at] = colour;
        cells[at] = cell;
    }

    /** Where a place in the world is on the picture: x and y from its upper left corner. */
    public double[] project(double worldX, double worldY, double worldZ) {
        double dx = (worldX - originX) / step - middleX;
        double dz = (worldZ - originZ) / step - middleZ;
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        double right = dx * cos + dz * sin;
        double away = dx * sin - dz * cos;
        double up = away * Math.sin(tilt) + (worldY - middleHeight) * Math.cos(tilt) * exaggeration / step;
        return new double[] {width / 2.0 + right * zoom, depth / 2.0 - up * zoom};
    }

    /** The block the picture shows at a point: x, y, z; y is {@link #UNKNOWN} for unseen ground. Null beside the piece. */
    public int[] pick(double pictureX, double pictureY) {
        int x = (int) Math.floor(pictureX);
        int y = (int) Math.floor(pictureY);
        if (x < 0 || y < 0 || x >= width || y >= depth || cells.length != width * depth) return null;
        int i = cells[y * width + x];
        return i < 0 ? null : new int[] {originX + i % N * step + step / 2, height[i], originZ + i / N * step + step / 2};
    }

    /** Height at a block, {@link #UNKNOWN} outside the piece. */
    public int heightAt(double worldX, double worldZ) {
        int x = Math.floorDiv((int) Math.floor(worldX) - originX, step);
        int z = Math.floorDiv((int) Math.floor(worldZ) - originZ, step);
        return x < 0 || z < 0 || x >= N || z >= N ? UNKNOWN : height[z * N + x];
    }

    /** Heights along a straight line between two places, n of them. */
    public int[] profile(double fromX, double fromZ, double toX, double toZ, int n) {
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            double t = n == 1 ? 0 : i / (double) (n - 1);
            out[i] = heightAt(fromX + (toX - fromX) * t, fromZ + (toZ - fromZ) * t);
        }
        return out;
    }

    static double clamp(double v, double low, double high) {
        return Math.max(low, Math.min(high, v));
    }

    /** Every channel times k. */
    public static int shade(int rgb, double k) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * k);
        int g = (int) Math.min(255, (rgb >> 8 & 255) * k);
        int b = (int) Math.min(255, (rgb & 255) * k);
        return r << 16 | g << 8 | b;
    }

    /** From 0xRRGGBB to what the game's pictures want. */
    public static int abgr(int rgb) {
        return 0xFF000000 | (rgb & 255) << 16 | rgb & 0xFF00 | rgb >> 16 & 255;
    }

    private static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return h ^ h >>> 16;
    }
}
