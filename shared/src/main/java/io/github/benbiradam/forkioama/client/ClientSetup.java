package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.api.ForkioamaApi;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Everything that happens on the player's side. The loaders (Forge, NeoForge, Fabric) only tell when: at the start, every tick, and when the game ends. */
public final class ClientSetup {
    /** The game calls it F9 unless the player has chosen something else. */
    static KeyMapping open;
    private static ClientLevel in;

    /** Whoever changes the resource pack gets other colours. Forge and NeoForge ask for one of these. */
    public static final ResourceManagerReloadListener PICTURES = manager -> Skin.forget();
    private static Object models;

    private ClientSetup() {}

    /**
     * @param key already known to the game, as each loader wants it
     * @param config the folder for settings
     */
    public static void start(KeyMapping key, Path config) {
        open = key;
        Settings.read(config.resolve("forkioama.properties"));
        ForkioamaApi.addPins(OwnPins::all);
        ForkioamaApi.addPins(new JourneyMapPins());
        ForkioamaApi.addPins(new XaeroPins());
    }

    /** At the end of every tick, in a world or not. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Object now = mc.getModelManager().getMissingModel(); // Fabric: a new one after every change of the resource packs
        if (models != now) {
            models = now;
            Skin.forget();
        }
        if (mc.level != in) { // another world, another dimension, or none
            Ground.close();
            in = mc.level;
        }
        if (mc.level == null || mc.player == null || open == null) return;
        Ground.tick(mc.level, mc.player);
        while (open.consumeClick()) if (mc.screen == null) mc.setScreen(new DioramaScreen());
    }

    public static void stop() {
        Ground.finish();
    }
}
