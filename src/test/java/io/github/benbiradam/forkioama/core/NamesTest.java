package io.github.benbiradam.forkioama.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NamesTest {
    @Test
    void xaerosWorlds() {
        assertEquals("New World %lb%2%rb%", Names.xaeroMinimapWorld("New World [2]").get(0));
        assertEquals("my%us%world", Names.xaeroMinimapWorld("my_world").get(0));
        assertEquals("my^us^world", Names.xaeroMapWorld("my_world").get(0));
    }

    @Test
    void xaerosServers() {
        assertEquals("Multiplayer_play.example.org", Names.xaeroServer("play.example.org:25570", false).get(0));
        assertEquals("Multiplayer_my_server.net", Names.xaeroServer("my_server.net", false).get(0));
        assertEquals("Multiplayer_my%us%server.net", Names.xaeroServer("my_server.net", true).get(0));
        assertEquals("Multiplayer_..1", Names.xaeroServer("[::1]:25565", false).get(0));
        assertEquals("Multiplayer_Empty Address", Names.xaeroServer("", true).get(0));
    }

    @Test
    void dimensions() {
        assertEquals("dim%0", Names.xaeroMinimapDimension("minecraft", "overworld"));
        assertEquals("dim%moon$far%side", Names.xaeroMinimapDimension("moon", "far/side"));
        assertEquals("null", Names.xaeroMapDimension("minecraft", "overworld"));
        assertEquals("DIM-1", Names.xaeroMapDimension("minecraft", "the_nether"));
        assertEquals("moon$side", Names.xaeroMapDimension("moon", "side"));
        assertEquals(List.of("DIM0", "overworld"), Names.journeyMapDimension("minecraft", "overworld"));
        assertEquals("moon~side", Names.journeyMapDimension("moon", "side").get(0));
    }

    @Test
    void journeyMapsServers() {
        assertEquals("Bob~s~Server", Names.journeyMapServer("Bob's Server", "1.2.3.4"));
        assertEquals("1~2~3~4", Names.journeyMapServer("~~", "1.2.3.4"));
        assertTrue(Names.journeyMapFolder("Bob~s~Server_0f3a", "Bob~s~Server"));
        assertFalse(Names.journeyMapFolder("Bob~s~Server2", "Bob~s~Server"));
        assertFalse(Names.journeyMapFolder("anything", ""));
    }
}
