package io.github.benbiradam.forkioama.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

/** What the world one is in is called, here and by the other map mods. */
final class Worlds {
    private Worlds() {}

    /** Folder of a single player world, or null. */
    static String single() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? null : server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
    }

    /** Address of the server, or null. */
    static String address() {
        ServerData s = Minecraft.getInstance().getCurrentServer();
        return s == null ? null : s.ip;
    }

    /** What the player calls the server in the list, or null. */
    static String server() {
        ServerData s = Minecraft.getInstance().getCurrentServer();
        return s == null ? null : s.name;
    }

    /** Where the saved chunks of a dimension are, null when the world is not on this computer. */
    static Path regions(ResourceKey<Level> dimension) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? null : DimensionType.getStorageFolder(dimension, server.getWorldPath(LevelResource.ROOT)).resolve("region").toAbsolutePath().normalize();
    }

    /** When a file or folder was last written to; 0 when there is none. */
    static long time(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis();
        } catch (IOException e) {
            return 0;
        }
    }

    static String safe(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]+", "_");
    }

    /** Where this world and dimension are remembered. */
    static Path folder(ResourceKey<Level> dimension) {
        String single = single();
        String address = address();
        String world = single != null ? "single/" + safe(single) : "server/" + (address == null ? "unknown" : safe(address));
        return Minecraft.getInstance().gameDirectory.toPath().resolve(Path.of("forkioama", world, safe(dimension.location().toString())));
    }

    static Path game() {
        return Minecraft.getInstance().gameDirectory.toPath();
    }
}
