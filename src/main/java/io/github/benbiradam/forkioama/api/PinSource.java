package io.github.benbiradam.forkioama.api;

import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Gives the map pins to show. Asked when the map is opened and every few seconds while it is open, on the game's own thread: keep it short. */
@FunctionalInterface
public interface PinSource {
    List<Pin> pins(ResourceKey<Level> dimension);
}
