package io.github.benbiradam.forkioama;

import io.github.benbiradam.forkioama.core.Inside;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/** NeoForge from 1.20.2 on. */
@Mod(Forkioama.ID)
public final class ForkioamaNeoForge {
    private static final String BUS = "net.neoforged.bus.api.IEventBus";
    private static final String PRIORITY = "net.neoforged.bus.api.EventPriority";
    private static final String SCREEN = "net.neoforged.neoforge.client.event.ScreenEvent$";

    public ForkioamaNeoForge(IEventBus mod) {
        Class<?> loader = Reach.first("net.neoforged.fml.loading.FMLLoader");
        Object now = Reach.has(loader, "getCurrent") ? Reach.call(loader, null, "getCurrent") : null; // an object since 1.21.9
        if (!"CLIENT".equals(String.valueOf(Reach.call(loader, now, "getDist")))) return;
        Object version = Reach.call(loader, now, "getVersionInfo|versionInfo");
        Object config = Reach.field(Reach.first("net.neoforged.fml.loading.FMLPaths"), "CONFIGDIR");
        Inside inside = Builds.start((String) Reach.ask(version, "mcVersion"), (Path) Reach.ask(config, "get"), "mojang");
        if (inside == null) return;

        Reach.listen(mod, BUS, PRIORITY, Reach.first("net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent"), e -> Reach.ask(e, "register", inside.key()));
        Class<?> tick = Reach.first("net.neoforged.neoforge.client.event.ClientTickEvent$Post");
        if (tick != null) {
            on(tick, e -> inside.tick());
        } else {
            on(Reach.first("net.neoforged.neoforge.event.TickEvent$ClientTickEvent"), e -> { // up to 1.20.4
                if ("END".equals(phase(e))) inside.tick();
            });
        }
        on(Reach.first("net.neoforged.neoforge.event.GameShuttingDownEvent"), e -> inside.stop());
        Class<?> drawn = Reach.first(SCREEN + "Render$Post");
        if (Reach.has(drawn, "getMouseX")) {
            on(drawn, e -> inside.drawn(Reach.ask(e, "getScreen"), Reach.ask(e, "getGuiGraphics"), ((Number) Reach.ask(e, "getMouseX")).intValue(), ((Number) Reach.ask(e, "getMouseY")).intValue()));
        } else {
            on(drawn, e -> inside.drawn(Reach.ask(e, "getScreen"), Reach.ask(e, "getGuiGraphics"))); // since 26.4
        }
        on(Reach.first(SCREEN + "MouseButtonPressed$Pre"), e -> {
            if (inside.clicked(Reach.ask(e, "getScreen"), ((Number) Reach.ask(e, "getMouseX")).doubleValue(), ((Number) Reach.ask(e, "getMouseY")).doubleValue(), (Integer) Reach.ask(e, "getButton"))) Reach.ask(e, "setCanceled", true);
        });
    }

    private static String phase(Object tick) {
        try {
            return String.valueOf(tick.getClass().getField("phase").get(tick));
        } catch (ReflectiveOperationException e) {
            return "";
        }
    }

    private static void on(Class<?> event, Consumer<Object> then) {
        Reach.listen(Reach.field(Reach.first("net.neoforged.neoforge.common.NeoForge"), "EVENT_BUS"), BUS, PRIORITY, event, then);
    }
}
