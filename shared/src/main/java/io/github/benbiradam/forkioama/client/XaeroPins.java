package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.api.Pin;
import io.github.benbiradam.forkioama.api.PinSource;
import io.github.benbiradam.forkioama.core.Names;
import io.github.benbiradam.forkioama.core.XaeroLine;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Waypoints of Xaero's Minimap, from the text files it keeps. Older versions have them beside the mods, newer ones under xaero/minimap. */
final class XaeroPins implements PinSource {
    @Override
    public List<Pin> pins(ResourceKey<Level> dimension) {
        List<Pin> out = new ArrayList<>();
        if (!Settings.XAERO.get()) return out;
        String folder = Names.xaeroMinimapDimension(dimension.location().getNamespace(), dimension.location().getPath());
        String single = Worlds.single();
        String address = Worlds.address();
        List<String> worlds = single != null ? Names.xaeroMinimapWorld(single) : Names.xaeroServer(address == null ? "" : address, true);
        for (Path base : new Path[] {Worlds.game().resolve(Path.of("xaero", "minimap")), Worlds.game().resolve("XaeroWaypoints")}) {
            for (String world : worlds) {
                try {
                    read(base.resolve(world).resolve(folder), out);
                } catch (IOException | InvalidPathException e) {
                    continue;
                }
                if (!out.isEmpty()) return out;
            }
        }
        return out;
    }

    /** The places where one died have no name of their own, only the key of one. */
    private static String name(String written) {
        return !written.startsWith("gui.xaero") ? written : I18n.exists(written) ? I18n.get(written) : I18nText.of("screen.forkioama.death");
    }

    private static void read(Path folder, List<Pin> out) throws IOException {
        if (!Files.isDirectory(folder)) return;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path f : files.filter(f -> f.getFileName().toString().endsWith(".txt")).toList()) {
                for (String line : Files.readAllLines(f)) {
                    XaeroLine l = XaeroLine.read(line);
                    if (l != null && out.size() < 2000) out.add(new Pin(name(l.name()), l.x(), l.y() == null ? Pin.ON_THE_GROUND : l.y(), l.z(), l.colour(), "Xaero"));
                }
            }
        }
    }
}
