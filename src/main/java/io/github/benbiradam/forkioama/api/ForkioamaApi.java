package io.github.benbiradam.forkioama.api;

import io.github.benbiradam.forkioama.Forkioama;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * What other mods may use. Client side only.
 *
 * <p>For more than pins, extend {@link io.github.benbiradam.forkioama.client.DioramaScreen}: it has a hook for drawing on top, one for clicks on the ground, and
 * {@code project} to find a place in the world on the screen.
 */
public final class ForkioamaApi {
    private static final List<PinSource> SOURCES = new CopyOnWriteArrayList<>();

    private ForkioamaApi() {}

    /** Adds pins of your own to the map. */
    public static void addPins(PinSource source) {
        SOURCES.add(source);
    }

    /** All pins of all sources. One that throws is left out and said once in the log. */
    public static List<Pin> pins(ResourceKey<Level> dimension) {
        List<Pin> out = new ArrayList<>();
        for (PinSource s : SOURCES) {
            try {
                out.addAll(s.pins(dimension));
            } catch (Exception | LinkageError e) {
                Forkioama.LOG.warn("Pins of {} are left out from now on", s.getClass().getName(), e);
                SOURCES.remove(s);
            }
        }
        return out;
    }
}
