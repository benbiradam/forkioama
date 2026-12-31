package io.github.benbiradam.forkioama;

import io.github.benbiradam.forkioama.core.Inside;
import java.nio.file.Path;
import java.util.Optional;

/** Fabric and Quilt; fabric.mod.json names {@link #start}. */
public final class ForkioamaFabric {
    private static final String API = "net.fabricmc.fabric.api.client.";
    private static final Class<?> EVENT = Reach.first("net.fabricmc.fabric.api.event.Event");

    private ForkioamaFabric() {}

    public static void start() {
        Class<?> loaders = Reach.first("net.fabricmc.loader.api.FabricLoader");
        Object loader = Reach.call(loaders, null, "getInstance");
        Object game = ((Optional<?>) Reach.call(loaders, loader, "getModContainer", "minecraft")).orElseThrow();
        Object about = Reach.call(Reach.first("net.fabricmc.loader.api.ModContainer"), game, "getMetadata");
        Object version = Reach.call(Reach.first("net.fabricmc.loader.api.metadata.ModMetadata"), about, "getVersion");
        String number = (String) Reach.call(Reach.first("net.fabricmc.loader.api.Version"), version, "getFriendlyString");
        Inside inside = Builds.start(number, (Path) Reach.call(loaders, loader, "getConfigDir"), "fabric", "mojang");
        if (inside == null) return;

        Reach.call(Reach.first(API + "keymapping.v1.KeyMappingHelper", API + "keybinding.v1.KeyBindingHelper"), null, "registerKeyMapping|registerKeyBinding", inside.key());
        on(Reach.field(Reach.first(API + "event.lifecycle.v1.ClientTickEvents"), "END_CLIENT_TICK"), API + "event.lifecycle.v1.ClientTickEvents$EndTick", with -> {
            inside.tick();
            return null;
        });
        on(Reach.field(Reach.first(API + "event.lifecycle.v1.ClientLifecycleEvents"), "CLIENT_STOPPING"), API + "event.lifecycle.v1.ClientLifecycleEvents$ClientStopping", with -> {
            inside.stop();
            return null;
        });

        Class<?> screens = Reach.first(API + "screen.v1.ScreenEvents");
        Class<?> drawn = Reach.first(API + "screen.v1.ScreenEvents$AfterExtract", API + "screen.v1.ScreenEvents$AfterRender");
        Class<?> mouse = Reach.first(API + "screen.v1.ScreenMouseEvents");
        on(Reach.field(screens, "AFTER_INIT"), API + "screen.v1.ScreenEvents$AfterInit", made -> { // game, screen, width, height
            on(Reach.call(screens, null, "afterExtract|afterRender", made[1]), drawn.getName(), with -> { // screen, graphics, and up to 26.3 where the mouse is
                if (with.length > 3) inside.drawn(with[0], with[1], (Integer) with[2], (Integer) with[3]);
                else inside.drawn(with[0], with[1]);
                return null;
            });
            on(Reach.call(mouse, null, "allowMouseClick", made[1]), API + "screen.v1.ScreenMouseEvents$AllowMouseClick",
                    with -> with.length == 4 ? !inside.clicked(with[0], (Double) with[1], (Double) with[2], (Integer) with[3]) : !inside.clicked(with[0], with[1]));
            return null;
        });
    }

    private static void on(Object event, String type, Reach.Answer then) {
        Reach.call(EVENT, event, "register", Reach.proxy(Reach.first(type), then));
    }
}
