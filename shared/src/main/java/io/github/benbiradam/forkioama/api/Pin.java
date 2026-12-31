package io.github.benbiradam.forkioama.api;

/**
 * Something that stands on the map with a name.
 *
 * @param y height, or {@link Integer#MIN_VALUE} to stand on whatever ground is there
 * @param colour 0xRRGGBB
 * @param source who it comes from, shown under its name: "JourneyMap", "Xaero", ...
 */
public record Pin(String name, int x, int y, int z, int colour, String source) {
    public static final int ON_THE_GROUND = Integer.MIN_VALUE;
}
