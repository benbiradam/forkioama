package io.github.benbiradam.forkioama.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReliefTest {
    private static Relief hills(int step) {
        Relief r = new Relief();
        r.step = step;
        r.originX = -300;
        r.originZ = 1000;
        for (int z = 0; z < Relief.N; z++) {
            for (int x = 0; x < Relief.N; x++) {
                r.height[z * Relief.N + x] = (int) (70 + 18 * Math.sin(x * step / 37.0) * Math.cos(z * step / 29.0));
                r.colour[z * Relief.N + x] = 0x6C9A3E;
            }
        }
        r.light();
        r.middleHeight = 70;
        return r;
    }

    @Test
    void whatIsDrawnIsFoundAgain() {
        for (int step : new int[] {1, 2, 8}) {
            Relief r = hills(step);
            for (int turn = 0; turn < 360; turn += 23) {
                r.yaw = Math.toRadians(turn);
                r.zoom = 3;
                r.draw(400, 240, 0);
                int found = 0;
                for (int y = 0; y < 240; y += 9) {
                    for (int x = 0; x < 400; x += 9) {
                        int[] b = r.pick(x, y);
                        if (b == null) continue;
                        found++;
                        assertEquals(r.heightAt(b[0], b[2]), b[1]);
                        double[] p = r.project(b[0], b[1], b[2]);
                        assertTrue(Math.abs(p[0] - x) < r.zoom * 1.7, "beside it by " + (p[0] - x) + " at " + turn);
                    }
                }
                assertTrue(found > 200, "the piece fills the picture, found " + found);
            }
        }
    }

    @Test
    void aHillHidesWhatIsBehindIt() {
        Relief r = new Relief();
        java.util.Arrays.fill(r.height, 60);
        for (int x = 0; x < Relief.N; x++) for (int z = 130; z < 134; z++) r.height[z * Relief.N + x] = 160;
        r.light();
        r.middleHeight = 60;
        r.draw(200, 200, 0);
        double[] behind = r.project(128, 60, 125); // north of the wall, we look from the south
        int[] seen = r.pick(behind[0], behind[1]);
        assertNotNull(seen);
        assertEquals(160, seen[1]);
    }

    /** Seen exactly over a corner, each side of a block has to be of one colour, without stripes. */
    @Test
    void aWallHasTwoSidesAndNoStripes() {
        Relief r = new Relief();
        r.shadows = false;
        r.contours = false;
        r.exaggeration = 1;
        java.util.Arrays.fill(r.height, 60);
        java.util.Arrays.fill(r.colour, 0x808080);
        for (int z = 112; z < 144; z++) for (int x = 112; x < 144; x++) r.height[z * Relief.N + x] = 92;
        r.light();
        r.yaw = Math.toRadians(45);
        r.zoom = 3;
        r.middleHeight = 60;
        r.draw(300, 300, 0);
        double[] corner = r.project(112, 76, 144);
        java.util.Set<Integer> left = new java.util.HashSet<>();
        java.util.Set<Integer> right = new java.util.HashSet<>();
        for (int i = 6; i < 50; i++) {
            left.add(r.pixels()[(int) (corner[1] - i * 0.6) * 300 + (int) corner[0] - i]);
            right.add(r.pixels()[(int) (corner[1] - i * 0.6) * 300 + (int) corner[0] + i]);
        }
        assertEquals(1, left.size());
        assertEquals(1, right.size());
        assertFalse(left.containsAll(right));
    }

    @Test
    void besideThePieceIsNothing() {
        Relief r = hills(1);
        r.zoom = 0.5;
        r.draw(600, 400, 0xFF123456);
        assertNull(r.pick(1, 1));
        assertNull(r.pick(-5, 10));
        assertEquals(0xFF123456, r.pixels()[0]);
    }

    @Test
    void unseenGroundIsKeptApart() {
        Relief r = new Relief();
        java.util.Arrays.fill(r.height, Relief.UNKNOWN);
        r.light();
        r.draw(120, 80, 0);
        int[] b = r.pick(60, 40);
        assertNotNull(b);
        assertEquals(Relief.UNKNOWN, b[1]);
    }

    @Test
    void profileRunsFromEndToEnd() {
        Relief r = hills(2);
        int[] p = r.profile(-300, 1000, -200, 1100, 11);
        assertEquals(r.heightAt(-300, 1000), p[0]);
        assertEquals(r.heightAt(-200, 1100), p[10]);
    }

    @Test
    void aRegionComesBackAsItWas(@TempDir Path dir) throws Exception {
        Region r = new Region();
        r.set(-1, -1, -64, 0xABCDEF);
        r.set(300, 5, 319, 0x010203);
        assertTrue(r.changed());
        Path file = dir.resolve("a/b/-1.0.ground");
        r.save(file);
        assertFalse(r.changed());
        Region s = Region.load(file);
        assertEquals(-64, s.height(-1, -1));
        assertEquals(0xABCDEF, s.colour(-1, -1));
        assertEquals(319, s.height(300, 5));
        assertEquals(Relief.UNKNOWN, s.height(17, 17));
        Files.write(file, new byte[] {1, 2, 3});
        assertEquals(Relief.UNKNOWN, Region.load(file).height(-1, -1));
        assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(file));
    }

    @Test
    void groundWithoutHeightsGoesOnFromWhatIsKnown() {
        Relief r = new Relief();
        for (int i = 0; i < Relief.N * Relief.N; i++) {
            boolean known = i % Relief.N < 128;
            r.height[i] = known ? 100 : 62;
            r.colour[i] = i / Relief.N < 128 ? 0x6E9A48 : 0x3050C0;
            r.guessed[i] = !known;
        }
        r.settle(62);
        assertEquals(100, r.height[10 * Relief.N + 5]);
        assertEquals(100, r.height[10 * Relief.N + 200]);
        assertEquals(62, r.height[200 * Relief.N + 200], "water does not climb hills");
        assertTrue(r.guessedAt(200, 10));
        assertFalse(r.guessedAt(5, 10));
    }

    @Test
    void aSlopeIsCarriedOnSoftly() {
        Relief r = new Relief();
        for (int i = 0; i < Relief.N * Relief.N; i++) {
            int x = i % Relief.N;
            r.guessed[i] = x > 100 && x < 156;
            r.height[i] = r.guessed[i] ? 62 : x <= 100 ? 70 : 90;
            r.colour[i] = 0x6E9A48;
        }
        r.settle(62);
        int most = 0;
        for (int x = 1; x < Relief.N; x++) most = Math.max(most, Math.abs(r.height[128 * Relief.N + x] - r.height[128 * Relief.N + x - 1]));
        assertTrue(most <= 6, "a step of " + most);
    }

    @Test
    void aRegionFromFarAway() {
        Region r = new Region();
        r.set(4, 4, 77, 0x123456);
        Rough q = Rough.of(r);
        assertEquals(77, q.height(7, 0));
        assertEquals(0x123456, q.colour(0, 7));
        assertEquals(Relief.UNKNOWN, q.height(8, 0));
        assertSame(Rough.EMPTY, Rough.of(new Region()));
    }
}
