package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.Forkioama;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** config/forkioama.properties. Read once when the game starts; what is missing or wrong is written anew with its explanation. */
public final class Settings {
    private static final List<Setting<?>> ALL = new ArrayList<>();

    static final Setting<Boolean> SHADOWS = yesNo("shadows", true, "Hills throw shadows");
    static final Setting<Boolean> CONTOURS = yesNo("contours", true, "Height lines");
    static final Setting<Double> EXAGGERATION = number("exaggeration", 1.35, 0.5, 4, "How much steeper than life hills are shown, 0.5 to 4");
    static final Setting<Boolean> REMEMBER = yesNo("remember", true, "Remember the ground you have seen, in the folder forkioama of the game");
    static final Setting<Integer> CHUNKS_A_TICK = whole("chunksPerTick", 2, 0, 16, "How many loaded chunks are looked at in one tick, 0 to 16");
    static final Setting<Boolean> JOURNEYMAP = yesNo("journeymap", true, "Use the map pictures and the waypoints JourneyMap has saved");
    static final Setting<Boolean> XAERO = yesNo("xaero", true, "Use what Xaero's World Map has saved, and show the waypoints of Xaero's Minimap");
    static final Setting<Boolean> SAVED_WORLD = yesNo("savedWorld", true, "In single player: also show the ground that is saved with the world but was not seen with this mod");
    static final Setting<Boolean> KEYS = yesNo("keys", true, "Show in a corner of the map what the keys do. F1 on the map changes it, too");
    static final Setting<Boolean> MAP_BUTTON = yesNo("mapButton", true, "A button 3D on the map screens of JourneyMap and Xaero's World Map");
    static final Setting<Boolean> ENTITIES = yesNo("entities", true, "Show animals, monsters, vehicles and whatever other mods add as small figures. E on the map changes it, too");
    static final Setting<Boolean> TEXTURES = yesNo("textures", true, "Take the colour of the ground from the blocks' own pictures, also of other mods and resource packs");
    static final Setting<Boolean> OTHER_PLAYERS = yesNo("otherPlayers", true, "Show players the game itself shows you");

    private static Path file;

    private Settings() {}

    /** One of them. */
    static final class Setting<T> {
        private final String name;
        private final String about;
        private final Function<String, T> reader; // null: not a value it could have
        private T value;

        private Setting(String name, T value, String about, Function<String, T> reader) {
            this.name = name;
            this.value = value;
            this.about = about;
            this.reader = reader;
            ALL.add(this);
        }

        T get() {
            return value;
        }

        void set(T now) {
            value = now;
            write();
        }

        private boolean take(String text) {
            try {
                T read = reader.apply(text.trim());
                if (read == null) return false;
                value = read;
                return true;
            } catch (NumberFormatException odd) {
                return false;
            }
        }
    }

    private static Setting<Boolean> yesNo(String name, boolean value, String about) {
        return new Setting<>(name, value, about, s -> s.equalsIgnoreCase("true") ? Boolean.TRUE : s.equalsIgnoreCase("false") ? Boolean.FALSE : null);
    }

    private static Setting<Double> number(String name, double value, double least, double most, String about) {
        return new Setting<>(name, value, about, s -> {
            double d = Double.parseDouble(s);
            return d >= least && d <= most ? d : null;
        });
    }

    private static Setting<Integer> whole(String name, int value, int least, int most, String about) {
        return new Setting<>(name, value, about, s -> {
            int i = Integer.parseInt(s);
            return i >= least && i <= most ? i : null;
        });
    }

    static void read(Path from) {
        file = from;
        int good = 0;
        try {
            if (Files.isRegularFile(file)) {
                for (String line : Files.readAllLines(file)) {
                    int is = line.indexOf('=');
                    if (is < 0 || line.trim().startsWith("#")) continue;
                    for (Setting<?> s : ALL) if (s.name.equals(line.substring(0, is).trim()) && s.take(line.substring(is + 1))) good++;
                }
            }
        } catch (IOException e) {
            Forkioama.LOG.warn("Could not read {}", file, e);
            return;
        }
        if (good < ALL.size()) write();
    }

    private static void write() {
        try {
            StringBuilder out = new StringBuilder("# Forkioama. What is changed here counts from the next start of the game.\n");
            for (Setting<?> s : ALL) out.append("\n# ").append(s.about).append('\n').append(s.name).append(" = ").append(s.value).append('\n');
            Files.createDirectories(file.getParent());
            Files.writeString(file, out);
        } catch (IOException e) {
            Forkioama.LOG.warn("Could not write {}", file, e);
        }
    }
}
