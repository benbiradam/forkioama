package io.github.benbiradam.forkioama.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JourneyMapFileTest {
    private static Map<String, Object> point(String name, int colour, int on, Object dimensions) {
        return Map.of("name", name, "pos", Map.of("x", -10, "y", 70, "z", 2500), "color", colour, "settings", Map.of("enable", (byte) on), "dimensions", dimensions);
    }

    @Test
    void readsWaypoints() throws IOException {
        Map<String, Object> points = new LinkedHashMap<>();
        points.put("a", point("Base", 0xFF3366CC, 1, List.of("minecraft:overworld")));
        points.put("b", point("Off", 0, 0, List.of("minecraft:overworld")));
        points.put("c", point("Old", 0, 1, List.of("-1")));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtWriter.write(new DataOutputStream(out), Map.of("waypoints", points, "groups", Map.of()));
        List<JourneyMapFile.Waypoint> read = JourneyMapFile.read(new ByteArrayInputStream(out.toByteArray()));
        assertEquals(2, read.size());
        JourneyMapFile.Waypoint base = read.get(0);
        assertEquals("Base", base.name());
        assertEquals(-10, base.x());
        assertEquals(70, base.y());
        assertEquals(2500, base.z());
        assertEquals(0x3366CC, base.colour());
        assertTrue(base.in("minecraft:overworld"));
        assertFalse(base.in("minecraft:the_nether"));
        assertTrue(read.get(1).in("minecraft:the_nether"));
    }
}
