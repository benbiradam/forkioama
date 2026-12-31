package io.github.benbiradam.forkioama.core;

import java.nio.file.Path;

/**
 * The mod as a loader sees it. There is one for every version of the game in the jar, all made from the same sources; what belongs to the game is an Object here,
 * because it has another name in every version.
 */
public interface Inside {
    /** The key that opens the map, a KeyMapping, for the loader to make known. */
    Object key();

    /** @param config folder for settings */
    void start(Path config);

    /** At the end of every tick, in a world or not. */
    void tick();

    /** The game ends. */
    void stop();

    /**
     * After any screen has been drawn.
     *
     * @param game what the game draws with
     */
    void drawn(Object screen, Object game, int mouseX, int mouseY);

    /** The same from a loader that does not tell where the mouse is. */
    void drawn(Object screen, Object game);

    /**
     * Before any screen hears of a click.
     *
     * @return true when the click is used up
     */
    boolean clicked(Object screen, double x, double y, int button);

    /** The same from a loader that hands on what the game itself uses for a click since 1.21.9. */
    boolean clicked(Object screen, Object click);
}
