package io.github.benbiradam.forkioama.core;

/** One line of the text files Xaero's Minimap keeps its waypoints in: waypoint:name:initials:x:y:z:colour:disabled:type:... */
public record XaeroLine(String name, int x, Integer y, int z, int colour) {
    /** what the numbers in the file mean: the sixteen colours of the chat, then magenta, light blue, lime, pink and brown */
    private static final int[] COLOURS = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF0000, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
            0xFF00FF, 0x9AC0CD, 0xBFFF00, 0xFF69B4, 0x8B4513};

    /** Null for lines that are something else, are switched off or cannot be read. y is null when the file has none ("~"). */
    public static XaeroLine read(String line) {
        String[] p = line.split(":", -1);
        if (p.length < 8 || !p[0].equals("waypoint") || p[7].equals("true")) return null;
        try {
            int colour = Integer.parseInt(p[6]);
            return new XaeroLine(p[1].replace("§§", ":"), Integer.parseInt(p[3]), p[4].equals("~") ? null : Integer.valueOf(p[4]), Integer.parseInt(p[5]), COLOURS[Math.floorMod(colour, COLOURS.length)]);
        } catch (NumberFormatException odd) {
            return null;
        }
    }
}
