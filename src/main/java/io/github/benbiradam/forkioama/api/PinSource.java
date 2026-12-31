package io.github.benbiradam.forkioama.api;

import java.util.List;

/** Gives the map pins to show. Asked when the map is opened and every few seconds while it is open, on the game's own thread: keep it short. */
@FunctionalInterface
public interface PinSource {
    /** @param dimension minecraft:overworld and the like */
    List<Pin> pins(String dimension);
}
