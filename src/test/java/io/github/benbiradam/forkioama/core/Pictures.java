package io.github.benbiradam.forkioama.core;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Draws the pictures of this mod with its own relief engine, from country that is made up here: the photo, the thumbnail and the logo.
 *
 * <p>{@code gradle pictures} writes them into docs, and the small logo into the resources. They are not screenshots of the game, and say so where they are shown.
 */
public final class Pictures {
    private static final int N = Relief.N;
    private static final int SEA = 62;
    private static final int TABLE = 0x1F2124;

    private final Random dice = new Random(20);
    private final int[] height = new int[N * N];
    private final int[] colour = new int[N * N];

    public static void main(String[] a) throws Exception {
        File docs = new File(a.length > 0 ? a[0] : "docs");
        File resources = new File(a.length > 1 ? a[1] : "src/main/resources");
        BufferedImage photo = country(1920, 1080, 3.7, 1, 2, 126, 124, 100);
        ImageIO.write(photo, "png", new File(docs, "photo.png"));
        ImageIO.write(thumbnail(), "png", new File(docs, "thumbnail.png"));
        BufferedImage logo = logo(1024);
        ImageIO.write(small(logo, 512), "png", new File(docs, "logo.png"));
        ImageIO.write(small(logo, 128), "png", new File(resources, "forkioama.png"));
    }

    // ---- the country ----------------------------------------------------------------------------------------------------------------------

    private static double wave(int seed, double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double u = x - x0;
        double v = z - z0;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        double top = at(seed, x0, z0) * (1 - u) + at(seed, x0 + 1, z0) * u;
        double low = at(seed, x0, z0 + 1) * (1 - u) + at(seed, x0 + 1, z0 + 1) * u;
        return top * (1 - v) + low * v;
    }

    private static double at(int seed, int x, int z) {
        int h = seed * 1013904223 + x * 374761393 + z * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0xFFFFFF;
    }

    /** Hills of four sizes, 0 to 1. */
    private static double hills(int seed, double x, double z, double wide) {
        double sum = 0;
        double much = 0.5;
        double all = 0;
        for (int i = 0; i < 4; i++) {
            sum += much * wave(seed + i, x / wide, z / wide);
            all += much;
            much *= 0.5;
            wide *= 0.5;
        }
        return sum / all;
    }

    private static double ease(double from, double to, double x) {
        double t = Relief.clamp((x - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double river(double z) {
        return 112 + 30 * Math.sin(z / 34.0 + 0.6) + 10 * Math.sin(z / 13.0);
    }

    private void put(int x, int z, int y, int c) {
        if (x < 0 || z < 0 || x >= N || z >= N) return;
        height[z * N + x] = y;
        colour[z * N + x] = c;
    }

    private int high(int x, int z) {
        return x < 0 || z < 0 || x >= N || z >= N ? SEA : height[z * N + x];
    }

    private static int mix(int a, int b, double t) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) out |= (int) Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return out;
    }

    private void ground() {
        for (int z = 0; z < N; z++) {
            for (int x = 0; x < N; x++) {
                double y = 65 + 9 * hills(3, x, z, 70);
                double back = ease(125, 20, z + 26 * hills(11, x, z, 60) - 13) + 0.75 * ease(196, 262, x + 24 * hills(15, x, z, 50)) * ease(235, 130, z);
                double ridge = 1 - Math.abs(2 * hills(21, x, z, 62) - 1);
                y += Math.min(1.15, back) * (14 + 58 * ridge * ridge * ridge);
                // the river comes down from the mountains and runs into the sea in front
                double from = Math.abs(x - river(z));
                double wide = 3.5 + 5 * ease(60, 250, z);
                double bed = SEA + Math.max(0, 62 - z) * 0.55;
                double bank = ease(wide, wide + 13 + back * 20, from);
                y = bed - 2 + (y - bed + 2) * bank;
                double sea = ease(70, 28, Math.hypot(x * 0.9, N - z) + 14 * hills(31, x, z, 24) - 7);
                y = y * (1 - sea) + (SEA - 7) * sea;
                // a level place for the village
                double level = ease(44, 27, Math.hypot(x - 168, z - 166));
                y = y * (1 - level) + 68 * level;
                if (y > 120) y = 120 + (y - 120) * 0.45;
                int h = (int) Math.round(y);
                double rough = at(5, x, z);
                int c;
                if (h < bed || h < SEA) {
                    int deep = (int) Math.max(0, Math.max(SEA, Math.round(bed)) - h);
                    c = mix(0x4F7FD9, 0x2C4FA8, Math.min(1, deep / 7.0));
                    h = (int) Math.max(SEA, Math.round(bed));
                } else if (h <= SEA + 1 && z > 62) c = rough < 0.5 ? 0xE6D9A3 : 0xDCCD94;
                else if (h > 112 + 7 * wave(41, x / 9.0, z / 9.0)) c = rough < 0.5 ? 0xFAFCFF : 0xEEF3F8;
                else if (h > 90 + 12 * wave(43, x / 11.0, z / 11.0)) c = rough < 0.33 ? 0x7C7C7E : rough < 0.7 ? 0x868688 : 0x747476;
                else c = mix(mix(0x6FA03C, 0x82B24A, rough), 0x8E9A4C, ease(78, 100, h) * 0.8);
                put(x, z, h, c);
            }
        }
    }

    private boolean free(int x, int z, int r) {
        for (int i = -r; i <= r; i++) for (int k = -r; k <= r; k++) {
            int c = x + i < 0 || z + k < 0 || x + i >= N || z + k >= N ? 0 : colour[(z + k) * N + x + i];
            if ((c >> 8 & 255) <= (c >> 16 & 255) + 6 || (c & 255) > 0x58 || Math.abs(high(x + i, z + k) - high(x, z)) > 3) return false; // on grass only, not too steep
        }
        return true;
    }

    private void tree(int x, int z, boolean spruce) {
        int y = high(x, z);
        int tall = (spruce ? 8 : 6) + dice.nextInt(3);
        int leaf = spruce ? mix(0x2F5A32, 0x3B6A3A, dice.nextDouble()) : mix(0x3F7D26, 0x55962F, dice.nextDouble());
        for (int i = -2; i <= 2; i++) {
            for (int k = -2; k <= 2; k++) {
                int d = Math.abs(i) + Math.abs(k);
                if (d > (spruce ? 2 : 3)) continue;
                int down = spruce ? d * 2 + (d > 0 ? 1 : 0) : d == 0 ? 0 : d < 3 ? 1 : 2;
                int now = high(x + i, z + k);
                if (y + tall - down > now) put(x + i, z + k, y + tall - down, mix(leaf, 0x1E3A16, dice.nextDouble() * 0.25));
            }
        }
    }

    private void forest() {
        for (int t = 0; t < 5200; t++) {
            int x = 3 + dice.nextInt(N - 6);
            int z = 3 + dice.nextInt(N - 6);
            double thick = wave(51, x / 30.0, z / 30.0) + 0.35 * wave(53, x / 9.0, z / 9.0);
            boolean loner = dice.nextInt(60) == 0;
            if ((thick > 0.78 || loner) && Math.hypot(x - 168, z - 166) > 37 && free(x, z, 1)) tree(x, z, high(x, z) > 80 || wave(57, x / 40.0, z / 40.0) > 0.62);
        }
    }

    private void path(int x0, int z0, int x1, int z1) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)) * 2;
        for (int i = 0; i <= n; i++) {
            int x = x0 + (x1 - x0) * i / n;
            int z = z0 + (z1 - z0) * i / n;
            for (int k = 0; k < 2; k++) if (colour[z * N + x + k] != 0x8A6A3C) put(x + k, z, high(x + k, z), at(61, x + k, z) < 0.5 ? 0xA08A58 : 0x958050);
        }
    }

    /** A house with a gable roof; long: the ridge runs east to west. */
    private void house(int x, int z, int w, int d, boolean along, int roof) {
        int y = high(x + w / 2, z + d / 2);
        for (int i = 0; i < w; i++) {
            for (int k = 0; k < d; k++) {
                int in = along ? Math.min(k, d - 1 - k) : Math.min(i, w - 1 - i);
                put(x + i, z + k, y + 4 + in, in % 2 == 0 ? roof : mix(roof, 0, 0.12));
            }
        }
        int cx = along ? x + w - 3 : x + w / 2 + 1;
        int cz = along ? z + d / 2 + 1 : z + 2;
        put(cx, cz, high(cx, cz) + 3, 0x8A4A3C);
    }

    private void village() {
        path(168, 142, 168, 192);
        path(140, 166, 196, 166);
        path(168, 192, 158, 214);
        int[] roofs = {0x7A5230, 0x8C5A36, 0x6B4428, 0x9A4B38};
        int[][] all = {{152, 150, 11, 7, 1}, {173, 149, 7, 11, 0}, {153, 171, 7, 10, 0}, {173, 171, 12, 7, 1}, {184, 152, 9, 7, 1}, {141, 156, 7, 8, 0}, {174, 183, 7, 9, 0}, {187, 174, 7, 9, 0}, {155, 186, 9, 7, 1}};
        for (int[] h : all) house(h[0], h[1], h[2], h[3], h[4] == 1, roofs[dice.nextInt(roofs.length)]);
        for (int i = 0; i < 7; i++) for (int k = 0; k < 7; k++) { // the tower at the crossing
            boolean rim = i == 0 || k == 0 || i == 6 || k == 6;
            put(158 + i, 158 + k, 68 + (rim ? (i + k) % 2 == 0 ? 21 : 19 : 18), rim ? 0x9B9B98 : 0x7E5E3A);
        }
        for (int f = 0; f < 3; f++) { // fields with a ditch in the middle
            int x = 183 + f * 14;
            int z = 188 - f * 5;
            int y = high(x + 5, z + 5);
            for (int i = 0; i < 12; i++) for (int k = 0; k < 13; k++) {
                boolean rim = i == 0 || k == 0 || i == 11 || k == 12;
                boolean ditch = i == 5 || i == 6;
                put(x + i, z + k, rim ? y : ditch ? y - 1 : y + (f == 1 ? 0 : 1), rim ? 0x7E6038 : ditch ? 0x4774C8 : f == 0 ? k % 2 == 0 ? 0xD3B548 : 0xC6A73E : f == 1 ? k % 2 == 0 ? 0x5D8F34 : 0x7A5A38 : k % 3 == 0 ? 0x9AA83E : 0x86963A);
            }
        }
        int z = 166; // the bridge
        for (int x = 0; x < N; x++) {
            double from = Math.abs(x - river(z));
            if (from < 16) for (int k = -1; k <= 2; k++) put(x, z + k, Math.max(high(x, z + k), 66) + (k == -1 || k == 2 ? 1 : 0), k == -1 || k == 2 ? 0x6B4A2A : x % 3 == 0 ? 0x8A6A3C : 0xA07C48);
        }
        path((int) river(z) - 34, z, (int) river(z) - 16, z);
        path((int) river(z) + 16, z, 141, z);
    }

    private void coast() {
        int x = 40; // lighthouse on the shore
        int z = 190;
        int y = Math.max(high(x, z), SEA + 2);
        for (int i = -5; i <= 5; i++) for (int k = -5; k <= 5; k++) if (Math.hypot(i, k) < 5.4 && high(x + i, z + k) < y) put(x + i, z + k, y - (Math.hypot(i, k) > 4 ? 1 : 0), 0x8C8C8A);
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) if (Math.abs(i) + Math.abs(k) < 4) put(x + i, z + k, y + 24 - (i == 0 && k == 0 ? -4 : Math.abs(i) + Math.abs(k) == 1 ? -3 : 0), i == 0 && k == 0 ? 0xC04030 : Math.abs(i) + Math.abs(k) == 1 ? 0xF6E08A : (i + k & 1) == 0 ? 0xF0F0EC : 0xD8433A);
        for (int i = 0; i < 11; i++) for (int k = 0; k < 4; k++) { // a ship on its way out
            boolean bow = i > 8 && (k == 0 || k == 3);
            if (!bow) put(26 + i, 236 + k, SEA + (k == 0 || k == 3 || i == 0 || i > 8 ? 3 : 2), 0x6E4C2C);
        }
        for (int k = 0; k < 4; k++) put(31, 236 + k, SEA + 15, 0xF2EEE0);
        for (int k = 1; k < 3; k++) put(28, 236 + k, SEA + 11, 0xF2EEE0);
    }

    private static BufferedImage country(int w, int h, double zoom, int finer, double big, double middleX, double middleZ, double middleY) {
        Pictures p = new Pictures();
        p.ground();
        p.village();
        p.forest();
        p.coast();
        Relief r = new Relief();
        System.arraycopy(p.height, 0, r.height, 0, N * N);
        System.arraycopy(p.colour, 0, r.colour, 0, N * N);
        r.yaw = Math.toRadians(28);
        r.tilt = Math.toRadians(35);
        r.zoom = zoom * finer;
        r.middleX = middleX;
        r.middleZ = middleZ;
        r.middleHeight = middleY;
        r.light();
        r.draw(w * finer, h * finer, Relief.abgr(TABLE));
        BufferedImage out = image(r, w * finer, h * finer);
        if (finer > 1) out = small(out, w);
        Graphics2D g = out.createGraphics();
        double k = big;
        int peak = 0;
        for (int i = 0; i < 110 * N; i++) if (i % N > 130 && r.height[i] > r.height[peak]) peak = i;
        Object[][] pins = {{161, 88, 161, 0xF2C14E, "Village"}, {40, 90, 190, 0xE8604C, "Lighthouse"}, {peak % N, 0, peak / N, 0x9FD0FF, "Peak"}, {(int) river(166), 67, 167, 0x7FD67F, "Bridge"}};
        for (Object[] q : pins) {
            int x = (Integer) q[0];
            int z = (Integer) q[2];
            double[] at = r.project(x + 0.5, Math.max((Integer) q[1], r.heightAt(x, z)) + 1, z + 0.5);
            pin(g, at[0] / finer, at[1] / finer, k, (Integer) q[3], (String) q[4]);
        }
        g.dispose();
        return out;
    }

    /** As the map screen draws them. */
    private static void pin(Graphics2D g, double px, double py, double k, int c, String name) {
        int x = (int) Math.round(px);
        int y = (int) Math.round(py);
        fill(g, 0x101010, x, y - 16 * k, k, 16 * k);
        fill(g, 0x101010, x - 3 * k, y - 23 * k, 7 * k, 7 * k);
        fill(g, c, x - 2 * k, y - 22 * k, 5 * k, 5 * k);
        write(g, name, x - wide(name) * k / 2 + k / 2, y - 34 * k, k, 0xFFFFFF);
    }

    private static void fill(Graphics2D g, int c, double x, double y, double w, double h) {
        g.setColor(new java.awt.Color(c));
        g.fillRect((int) Math.round(x), (int) Math.round(y), (int) Math.round(w), (int) Math.round(h));
    }

    private static BufferedImage image(Relief r, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        int[] line = r.pixels();
        for (int i = 0; i < line.length; i++) out.setRGB(i % w, i / w, (line[i] & 255) << 16 | line[i] & 0xFF00 | line[i] >> 16 & 255);
        return out;
    }

    private static BufferedImage small(BufferedImage big, int w) {
        BufferedImage now = big;
        while (now.getWidth() > w) {
            int to = Math.max(w, now.getWidth() / 2);
            BufferedImage out = new BufferedImage(to, Math.round(now.getHeight() * (to / (float) now.getWidth())), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(now, 0, 0, out.getWidth(), out.getHeight(), null);
            g.dispose();
            now = out;
        }
        return now;
    }

    // ---- thumbnail and logo ------------------------------------------------------------------------------------------------------------------

    private static BufferedImage thumbnail() {
        BufferedImage out = country(1280, 720, 4.3, 2, 2, 136, 138, 66);
        Graphics2D g = out.createGraphics();
        write(g, "Forkioama", 44, 40, 14, 0xFFFFFF);
        write(g, "Relief map", 47, 160, 6, 0xF2C14E);
        g.dispose();
        return out;
    }

    /** A small piece of country in big blocks, with a fork in it for a pin. */
    private static BufferedImage logo(int size) {
        int cell = 16; // cells to a block
        int n = N / cell;
        int[][] top = new int[n][n];
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
            double y = 7.4 * Math.exp(-(Math.pow(x - 4.6, 2) + Math.pow(z - 4.4, 2)) / 9.0) + 3.2 * Math.exp(-(Math.pow(x - 11.5, 2) + Math.pow(z - 3.5, 2)) / 7.0) + 1.2 + 0.7 * wave(71, x / 3.0, z / 3.0);
            double pond = Math.hypot(x - 10.6, z - 11.2);
            top[z][x] = pond < 3.1 ? 0 : (int) Math.round(Math.max(1, y - Math.max(0, 1.4 - (pond - 3.1))));
        }
        Relief r = new Relief();
        for (int z = 0; z < N; z++) for (int x = 0; x < N; x++) {
            int y = top[z / cell][x / cell];
            double u = at(81, x / cell, z / cell);
            int c = y == 0 ? u < 0.5 ? 0x3F6FD0 : 0x4A7ADA : y >= 7 ? u < 0.5 ? 0xFAFCFF : 0xE9EFF5 : y >= 5 ? u < 0.5 ? 0x7D7D80 : 0x8A8A8C : y == 1 && Math.hypot(x / cell - 10.6, z / cell - 11.2) < 4.4 ? 0xE4D69C : u < 0.5 ? 0x72A53E : 0x80B34A;
            r.height[z * N + x] = 60 + y * cell;
            r.colour[z * N + x] = c;
        }
        r.contours = false;
        r.exaggeration = 1;
        r.yaw = Math.toRadians(45);
        r.tilt = Math.toRadians(35);
        r.zoom = size / 415.0;
        r.middleHeight = 60 + 2.4 * cell;
        r.light();
        int big = size * 2;
        r.zoom *= 2;
        r.draw(big, big, Relief.abgr(0xF0E7D3));
        BufferedImage out = small(image(r, big, big), size);
        Graphics2D g = out.createGraphics();
        double[] foot = r.project(9.5 * cell, 60 + top[8][9] * cell, 8.5 * cell);
        fork(g, foot[0] / 2, foot[1] / 2, Math.round(size / 57.0));
        g.dispose();
        return out;
    }

    private static final String[] FORK = {
        " #  #  # ",
        "#o##o##o#",
        "#o##o##o#",
        "#o##o##o#",
        "#o##o##o#",
        "#o##o##o#",
        "#ooooooo#",
        "#ooooood#",
        " #ooood# ",
        "  #ood#  ",
        "   #o#   ",
        "   #o#   ",
        "   #o#   ",
        "   #o#   ",
        "   #o#   ",
        "  #ood#  ",
        "  #ood#  ",
        "  #ood#  ",
        "  #ood#  ",
        "  #ood#  ",
        "  #ood#  ",
        "  #ood#  ",
        "  #ood#  ",
        "   #o#   ",
        "   #o#   ",
        "    #    "};

    private static void fork(Graphics2D g, double x, double y, double k) {
        for (int j = 0; j < 5; j++) fill(g, 0x5C8434, x - (4 - Math.abs(j - 2)) * k, y + (j - 2) * k * 0.6, (8 - 2 * Math.abs(j - 2)) * k, k); // its shadow on the grass
        for (int j = 0; j < FORK.length; j++) for (int i = 0; i < 9; i++) {
            char c = FORK[j].charAt(i);
            if (c == ' ') continue;
            double x0 = x + (i - 4.5) * k;
            double y0 = y + (j - FORK.length + 1) * k;
            double x1 = Math.round(x0 + k) - Math.round(x0);
            fill(g, c == '#' ? 0x1B1D20 : c == 'd' ? 0xA9B2BC : 0xE3E9EF, x0, y0, x1, Math.round(y0 + k) - Math.round(y0));
        }
    }

    // ---- letters ---------------------------------------------------------------------------------------------------------------------------------

    /** Seven rows, and two below the line where a letter hangs down. */
    private static final Map<Character, String[]> LETTERS = Map.ofEntries(
            Map.entry('F', new String[] {"#####", "#", "#", "####", "#", "#", "#"}), Map.entry('R', new String[] {"####", "#   #", "#   #", "####", "# #", "#  #", "#   #"}),
            Map.entry('V', new String[] {"#   #", "#   #", "#   #", "#   #", " # #", " # #", "  #"}), Map.entry('L', new String[] {"#", "#", "#", "#", "#", "#", "#####"}),
            Map.entry('P', new String[] {"####", "#   #", "#   #", "####", "#", "#", "#"}), Map.entry('B', new String[] {"####", "#   #", "#   #", "####", "#   #", "#   #", "####"}),
            Map.entry('o', new String[] {"", "", " ###", "#   #", "#   #", "#   #", " ###"}), Map.entry('r', new String[] {"", "", "# ##", "##  #", "#", "#", "#"}),
            Map.entry('k', new String[] {"#", "#", "#  #", "# #", "##", "# #", "#  #"}), Map.entry('i', new String[] {"#", "", "#", "#", "#", "#", "#"}),
            Map.entry('a', new String[] {"", "", " ###", "    #", " ####", "#   #", " ####"}), Map.entry('m', new String[] {"", "", "## #", "# # #", "# # #", "# # #", "# # #"}),
            Map.entry('e', new String[] {"", "", " ###", "#   #", "#####", "#", " ####"}), Map.entry('l', new String[] {"#", "#", "#", "#", "#", "#", " #"}),
            Map.entry('f', new String[] {"  ##", " #", "####", " #", " #", " #", " #"}), Map.entry('p', new String[] {"", "", "# ##", "##  #", "#   #", "####", "#", "#"}),
            Map.entry('g', new String[] {"", "", " ####", "#   #", "#   #", " ####", "    #", " ###"}), Map.entry('h', new String[] {"#", "#", "# ##", "##  #", "#   #", "#   #", "#   #"}),
            Map.entry('t', new String[] {" #", " #", "####", " #", " #", " #", "  ##"}), Map.entry('u', new String[] {"", "", "#   #", "#   #", "#   #", "#  ##", " ## #"}),
            Map.entry('s', new String[] {"", "", " ####", "#", " ###", "    #", "####"}), Map.entry('d', new String[] {"    #", "    #", " ## #", "#  ##", "#   #", "#   #", " ####"}),
            Map.entry(' ', new String[] {"   "}));

    private static int wide(char c) {
        int w = 0;
        for (String s : LETTERS.get(c)) w = Math.max(w, s.length());
        return w + 1;
    }

    private static int wide(String s) {
        int w = 0;
        for (char c : s.toCharArray()) w += wide(c);
        return w - 1;
    }

    private static void write(Graphics2D g, String s, double x, double y, double k, int c) {
        for (int layer = 0; layer < 2; layer++) {
            double at = x + (layer == 0 ? k : 0);
            for (char ch : s.toCharArray()) {
                String[] rows = LETTERS.get(ch);
                for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) if (rows[j].charAt(i) == '#') fill(g, layer == 0 ? mix(c, 0, k > 4 ? 0.88 : 0.75) : c, at + i * k, y + j * k + (layer == 0 ? k : 0), k, k);
                at += wide(ch) * k;
            }
        }
    }
}
