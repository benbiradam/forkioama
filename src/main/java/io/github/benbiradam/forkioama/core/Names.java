package io.github.benbiradam.forkioama.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What the other map mods call the folder of a world, a server or a dimension. Newest way first; older versions had others. */
public final class Names {
    private Names() {}

    /** Xaero's Minimap, for the folder of a single player world. */
    public static List<String> xaeroMinimapWorld(String folder) {
        String now = folder.replace("_", "%us%").replace("/", "%fs%").replace("\\", "%bs%");
        return different(now.replace("[", "%lb%").replace("]", "%rb%"), now);
    }

    /** Xaero's World Map, for the same. */
    public static List<String> xaeroMapWorld(String folder) {
        String now = folder.replace("_", "^us^");
        if (now.startsWith("Multiplayer_") || now.startsWith("Realms_")) now = "^e^" + now;
        return different(now.replace("[", "%lb%").replace("]", "%rb%"), now);
    }

    /** Both of them, for the address of a server. */
    public static List<String> xaeroServer(String address, boolean minimap) {
        String ip = address;
        boolean six = ip.indexOf(':') != ip.lastIndexOf(':');
        int port = six ? ip.lastIndexOf("]:") + 1 : ip.indexOf(':');
        if (port > 0) ip = ip.substring(0, port);
        while (ip.endsWith(".")) ip = ip.substring(0, ip.length() - 1);
        List<String> out = new ArrayList<>();
        String bare = ip.replace("[", "").replace("]", "");
        for (String s : new String[] {bare.replace(":", ".").trim(), bare.replace(":", "§"), ip.replace(":", "§")}) {
            if (minimap) s = s.replace("_", "%us%").replace("/", "%fs%").replace("\\", "%bs%");
            out.add("Multiplayer_" + (s.isEmpty() ? "Empty Address" : s));
        }
        out.add("Multiplayer_Any Address");
        return different(out.toArray(new String[0]));
    }

    /** minecraft of minecraft:the_end */
    public static String space(String id) {
        return id.substring(0, Math.max(0, id.indexOf(':')));
    }

    /** the_end of minecraft:the_end */
    public static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    /** Dimension folder of Xaero's Minimap. */
    public static String xaeroMinimapDimension(String space, String path) {
        String old = vanilla(space, path, "0", "-1", "1");
        return "dim%" + (old != null ? old : space + "$" + dots(path.replace('/', '%')));
    }

    /** Dimension folder of Xaero's World Map. */
    public static String xaeroMapDimension(String space, String path) {
        String old = vanilla(space, path, "null", "DIM-1", "DIM1");
        return old != null ? old : space + "$" + dots(path.replace('/', '%'));
    }

    /** Dimension folders JourneyMap may use. */
    public static List<String> journeyMapDimension(String space, String path) {
        String old = vanilla(space, path, "DIM0", "DIM-1", "DIM1");
        return old != null ? List.of(old, path) : different(space + "~" + path.replaceAll("[^\\w.-]+", "~"), path);
    }

    /** What JourneyMap calls a server: by the name it has in the list, by its address when nothing is left of the name. */
    public static String journeyMapServer(String name, String address) {
        String now = name == null ? "" : name.replaceAll("\\W+", "~").trim();
        if (now.replace("~", "").isEmpty()) now = address == null ? "" : address.replaceAll("\\W+", "~").trim();
        return now;
    }

    /** Is this folder of JourneyMap for that world? Some have the number of the world behind the name. */
    public static boolean journeyMapFolder(String folder, String world) {
        return !world.isEmpty() && (folder.equalsIgnoreCase(world) || folder.regionMatches(true, 0, world + "_", 0, world.length() + 1));
    }

    private static String vanilla(String space, String path, String overworld, String nether, String end) {
        if (!space.equals("minecraft")) return null;
        return switch (path) {
            case "overworld" -> overworld;
            case "the_nether" -> nether;
            case "the_end" -> end;
            default -> null;
        };
    }

    /** Dots at the end of a name are commas there, because Windows does not like them. */
    private static String dots(String s) {
        int n = s.length();
        while (n > 0 && s.charAt(n - 1) == '.') n--;
        return s.substring(0, n) + ",".repeat(s.length() - n);
    }

    private static List<String> different(String... all) {
        Set<String> out = new LinkedHashSet<>(List.of(all));
        return List.copyOf(out);
    }
}
