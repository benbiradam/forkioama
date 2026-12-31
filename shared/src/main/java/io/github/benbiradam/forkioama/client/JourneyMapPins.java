package io.github.benbiradam.forkioama.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.benbiradam.forkioama.api.Pin;
import io.github.benbiradam.forkioama.api.PinSource;
import io.github.benbiradam.forkioama.core.JourneyMapFile;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Waypoints of JourneyMap: version 6 keeps them all in one file, version 5 wrote a small file for each. */
final class JourneyMapPins implements PinSource {
    private static final int MOST = 2000;

    @Override
    public List<Pin> pins(ResourceKey<Level> dimension) {
        List<Pin> out = new ArrayList<>();
        if (!Settings.JOURNEYMAP.get()) return out;
        for (Path world : JourneyMapTiles.worlds()) {
            Path folder = world.resolve("waypoints");
            if (!Files.isDirectory(folder)) continue;
            Path one = folder.resolve("WaypointData.dat");
            if (Files.isRegularFile(one)) {
                try (InputStream in = Files.newInputStream(one)) {
                    for (JourneyMapFile.Waypoint w : JourneyMapFile.read(in)) {
                        if (out.size() < MOST && w.in(dimension.location().toString())) out.add(new Pin(w.name(), w.x(), w.y(), w.z(), w.colour(), "JourneyMap"));
                    }
                    break;
                } catch (IOException | RuntimeException beingWritten) {
                    out.clear();
                }
            }
            try (Stream<Path> files = Files.list(folder)) {
                files.filter(f -> f.getFileName().toString().endsWith(".json")).limit(MOST).forEach(f -> {
                    Pin p = read(f, dimension);
                    if (p != null) out.add(p);
                });
            } catch (IOException e) {
                continue;
            }
            if (!out.isEmpty()) break;
        }
        return out;
    }

    private static Pin read(Path file, ResourceKey<Level> dimension) {
        try (Reader in = Files.newBufferedReader(file)) {
            JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
            if (o.has("enable") && !o.get("enable").getAsBoolean()) return null;
            if (o.has("dimensions")) {
                boolean here = false;
                for (JsonElement d : o.getAsJsonArray("dimensions")) here |= JourneyMapFile.dimension(d.getAsString()).equals(dimension.location().toString());
                if (!here) return null;
            }
            int colour = o.has("r") ? o.get("r").getAsInt() << 16 | o.get("g").getAsInt() << 8 | o.get("b").getAsInt() : 0xFFFFFF;
            return new Pin(o.get("name").getAsString(), o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(), colour & 0xFFFFFF, "JourneyMap");
        } catch (IOException | JsonParseException | IllegalStateException | NullPointerException | NumberFormatException | UnsupportedOperationException odd) {
            return null;
        }
    }
}
