package io.github.benbiradam.forkioama.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.benbiradam.forkioama.api.Pin;
import io.github.benbiradam.forkioama.api.PinSource;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Waypoints as JourneyMap 5 writes them for 1.20.1: one small file for each. */
final class JourneyMapPins implements PinSource {
    @Override
    public List<Pin> pins(ResourceKey<Level> dimension) {
        List<Pin> out = new ArrayList<>();
        if (!Settings.JOURNEYMAP.get()) return out;
        for (Path world : JourneyMapTiles.worlds()) {
            Path folder = world.resolve("waypoints");
            if (!Files.isDirectory(folder)) continue;
            try (Stream<Path> files = Files.list(folder)) {
                files.filter(f -> f.getFileName().toString().endsWith(".json")).limit(2000).forEach(f -> {
                    Pin p = read(f, dimension);
                    if (p != null) out.add(p);
                });
            } catch (IOException e) {
                continue;
            }
            break; // the newest world folder that has any
        }
        return out;
    }

    private static Pin read(Path file, ResourceKey<Level> dimension) {
        try (Reader in = Files.newBufferedReader(file)) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            if (o.has("enable") && !o.get("enable").getAsBoolean()) return null;
            if (o.has("dimensions")) {
                boolean here = false;
                for (JsonElement d : o.getAsJsonArray("dimensions")) here |= d.getAsString().equals(dimension.location().toString());
                if (!here) return null;
            }
            int colour = o.has("r") ? o.get("r").getAsInt() << 16 | o.get("g").getAsInt() << 8 | o.get("b").getAsInt() : 0xFFFFFF;
            return new Pin(o.get("name").getAsString(), o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(), colour & 0xFFFFFF, "JourneyMap");
        } catch (IOException | JsonParseException | IllegalStateException | NullPointerException | NumberFormatException | UnsupportedOperationException odd) {
            return null;
        }
    }
}
