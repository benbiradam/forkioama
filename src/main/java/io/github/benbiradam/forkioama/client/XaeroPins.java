package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.api.Pin;
import io.github.benbiradam.forkioama.api.PinSource;
import io.github.benbiradam.forkioama.core.XaeroLine;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Waypoints of Xaero's Minimap, from the text files it keeps. Older versions have them beside the mods, newer ones under xaero/minimap. */
final class XaeroPins implements PinSource {
    @Override
    public List<Pin> pins(ResourceKey<Level> dimension) {
        List<Pin> out = new ArrayList<>();
        if (!Settings.XAERO.get()) return out;
        String path = dimension.location().getPath();
        String number = path.equals("overworld") ? "dim%0" : path.equals("the_nether") ? "dim%-1" : path.equals("the_end") ? "dim%1" : "dim%" + dimension.location().getNamespace() + "$" + path.replace('/', '%');
        String single = Worlds.single();
        String address = Worlds.address();
        String wanted = Worlds.safe(single != null ? single : address == null ? "" : address.replaceAll(":\\d+$", ""));
        if (wanted.isEmpty()) return out;
        for (Path base : new Path[] {Worlds.game().resolve(Path.of("xaero", "minimap")), Worlds.game().resolve("XaeroWaypoints")}) {
            if (!Files.isDirectory(base)) continue;
            try (Stream<Path> worlds = Files.list(base)) {
                for (Path world : worlds.filter(Files::isDirectory).toList()) {
                    String name = Worlds.safe(world.getFileName().toString().replaceFirst("^Multiplayer_", ""));
                    if (!name.equals(wanted) && !name.startsWith(wanted + "_")) continue;
                    read(world.resolve(number), out);
                }
            } catch (IOException e) {
                continue;
            }
            if (!out.isEmpty()) break;
        }
        return out;
    }

    private static void read(Path folder, List<Pin> out) throws IOException {
        if (!Files.isDirectory(folder)) return;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path f : files.filter(f -> f.getFileName().toString().endsWith(".txt")).toList()) {
                for (String line : Files.readAllLines(f)) {
                    XaeroLine l = XaeroLine.read(line);
                    if (l != null && out.size() < 2000) out.add(new Pin(l.name(), l.x(), l.y() == null ? Pin.ON_THE_GROUND : l.y(), l.z(), l.colour(), "Xaero"));
                }
            }
        }
    }
}
