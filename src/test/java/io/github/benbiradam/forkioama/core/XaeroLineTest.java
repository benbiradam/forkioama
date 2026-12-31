package io.github.benbiradam.forkioama.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class XaeroLineTest {
    @Test
    void readsAWaypoint() {
        XaeroLine l = XaeroLine.read("waypoint:Home§§ north:H:-120:71:3400:12:false:0:gui.xaero_default:false:0:0:false");
        assertEquals("Home: north", l.name());
        assertEquals(-120, l.x());
        assertEquals(71, l.y());
        assertEquals(3400, l.z());
        assertEquals(0xFF0000, l.colour());
    }

    @Test
    void heightMayBeMissing() {
        assertNull(XaeroLine.read("waypoint:A:A:1:~:2:0:false:0").y());
    }

    @Test
    void knowsTheNewerColours() {
        assertEquals(0x8B4513, XaeroLine.read("waypoint:A:A:1:2:3:20:false:0").colour());
    }

    @Test
    void leavesOutTheRest() {
        assertNull(XaeroLine.read("sets:gui.xaero_default"));
        assertNull(XaeroLine.read("#waypoint:name:initials:x:y:z:color:disabled:type:set"));
        assertNull(XaeroLine.read("waypoint:Off:O:1:2:3:4:true:0"));
        assertNull(XaeroLine.read("waypoint:Bad:B:one:2:3:4:false:0"));
    }
}
