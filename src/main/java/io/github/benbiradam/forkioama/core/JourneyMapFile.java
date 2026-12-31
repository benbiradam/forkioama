package io.github.benbiradam.forkioama.core;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Waypoints as JourneyMap 6 keeps them, all in one file: waypoints/WaypointData.dat. */
public final class JourneyMapFile {
    /** colour: 0xRRGGBB */
    public record Waypoint(String name, int x, int y, int z, int colour, List<String> dimensions) {
        /** One without any dimension is shown everywhere. */
        public boolean in(String dimension) {
            return dimensions.isEmpty() || dimensions.contains(dimension);
        }
    }

    private JourneyMapFile() {}

    /** Those that are switched on. */
    public static List<Waypoint> read(InputStream file) throws IOException {
        List<Waypoint> out = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(file))) {
            Map<String, Object> all = Nbt.map(Nbt.read(in), "waypoints");
            for (String id : all.keySet()) {
                Map<String, Object> w = Nbt.map(all, id);
                Map<String, Object> at = Nbt.map(w, "pos");
                Map<String, Object> how = Nbt.map(w, "settings");
                if (at.isEmpty() || Nbt.number(how, "enable", 1) == 0 || Nbt.number(how, "showOnMap", 1) == 0) continue;
                List<String> dimensions = new ArrayList<>();
                for (Object d : Nbt.list(w, "dimensions")) dimensions.add(dimension(String.valueOf(d)));
                if (dimensions.isEmpty() && at.get("dimension") instanceof String d) dimensions.add(dimension(d));
                out.add(new Waypoint(Nbt.text(w, "name", "?"), Nbt.number(at, "x", 0), Nbt.number(at, "y", 64), Nbt.number(at, "z", 0), Nbt.number(w, "color", 0xFFFFFF) & 0xFFFFFF, List.copyOf(dimensions)));
            }
        }
        return out;
    }

    /** Old files have short names or numbers. */
    public static String dimension(String name) {
        return switch (name) {
            case "0", "overworld" -> "minecraft:overworld";
            case "-1", "the_nether" -> "minecraft:the_nether";
            case "1", "the_end" -> "minecraft:the_end";
            default -> name;
        };
    }
}
