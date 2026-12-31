package io.github.benbiradam.forkioama.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import io.github.benbiradam.forkioama.Forkioama;
import io.github.benbiradam.forkioama.api.Pin;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Pins put into the map by hand, kept in pins.json beside the ground of that world. */
final class OwnPins {
    static final String SOURCE = "Forkioama";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int[] COLOURS = {0xE8513F, 0xF2B233, 0x5BC25B, 0x4AA8E0, 0xB06AE0, 0xF2F2F2};

    private static ResourceKey<Level> where;
    private static Path file;
    private static List<Pin> pins = new ArrayList<>();

    private OwnPins() {}

    static List<Pin> all(ResourceKey<Level> dimension) {
        Path wanted = Worlds.folder(dimension).resolve("pins.json");
        if (dimension != where || !wanted.equals(file)) {
            where = dimension;
            file = wanted;
            pins = new ArrayList<>();
            if (Files.isRegularFile(file)) {
                try {
                    Pin[] read = GSON.fromJson(Files.readString(file), Pin[].class);
                    if (read != null) for (Pin p : read) if (p != null && p.name() != null) pins.add(p);
                } catch (IOException | JsonParseException e) {
                    Forkioama.LOG.warn("Could not read {}", file, e);
                }
            }
        }
        return List.copyOf(pins);
    }

    static void add(ResourceKey<Level> dimension, int x, int y, int z) {
        all(dimension);
        int n = 1;
        for (Pin p : pins) if (p.name().matches("Pin \\d{1,8}")) n = Math.max(n, Integer.parseInt(p.name().substring(4)) + 1);
        pins.add(new Pin("Pin " + n, x, y, z, COLOURS[(n - 1) % COLOURS.length], SOURCE));
        write();
    }

    static boolean remove(ResourceKey<Level> dimension, Pin pin) {
        all(dimension);
        boolean gone = pins.remove(pin);
        if (gone) write();
        return gone;
    }

    private static void write() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(pins));
        } catch (IOException e) {
            Forkioama.LOG.warn("Could not write {}", file, e);
        }
    }
}
