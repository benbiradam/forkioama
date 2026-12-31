package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.benbiradam.forkioama.api.ForkioamaApi;
import io.github.benbiradam.forkioama.core.Inside;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;

/** Everything that happens on the player's side. The loaders (Forge, NeoForge, Fabric) only tell when. */
public final class ClientSetup implements Inside {
    /** The game calls it F9 unless the player has chosen something else. */
    static KeyMapping open;
    private ClientLevel in;
    private Object models;

    @Override
    public Object key() {
        if (open == null) open = Game.key(InputConstants.KEY_F9);
        return open;
    }

    @Override
    public void start(Path config) {
        key();
        Settings.read(config.resolve("forkioama.properties"));
        ForkioamaApi.addPins(OwnPins::all);
        ForkioamaApi.addPins(new JourneyMapPins());
        ForkioamaApi.addPins(new XaeroPins());
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != in) { // another world, another dimension, or none
            Ground.close();
            in = mc.level;
        }
        if (mc.level == null || mc.player == null || open == null) return;
        Object now = Look.models();
        if (models != now) { // other resource packs, other colours
            models = now;
            Skin.forget();
        }
        Ground.tick(mc.level, mc.player);
        while (open.consumeClick()) if (Game.screen() == null) Game.open(new DioramaScreen());
    }

    @Override
    public void stop() {
        Ground.finish();
    }

    @Override
    public void drawn(Object screen, Object game, int mouseX, int mouseY) {
        MapButton.drawn((Screen) screen, new Pen(game), mouseX, mouseY);
    }

    @Override
    public void drawn(Object screen, Object game) {
        drawn(screen, game, MapScreen.mouseX(), MapScreen.mouseY());
    }

    @Override
    public boolean clicked(Object screen, Object click) {
        double[] c = MapScreen.click(click);
        return c != null && clicked(screen, c[0], c[1], (int) c[2]);
    }

    @Override
    public boolean clicked(Object screen, double x, double y, int button) {
        return MapButton.clicked((Screen) screen, x, y, button);
    }
}
