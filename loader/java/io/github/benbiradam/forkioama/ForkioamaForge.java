package io.github.benbiradam.forkioama;

import io.github.benbiradam.forkioama.core.Inside;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraftforge.fml.common.Mod;

/** Forge from 1.18.2 on, and NeoForge for 1.20.1, which was still the same. */
@Mod(Forkioama.ID)
public final class ForkioamaForge {
    private static final String BUS = "net.minecraftforge.eventbus.api.IEventBus";
    private static final String PRIORITY = "net.minecraftforge.eventbus.api.EventPriority";
    private static final String SCREEN = "net.minecraftforge.client.event.ScreenEvent$";

    public ForkioamaForge() {
        if (!"CLIENT".equals(String.valueOf(Reach.field(Reach.first("net.minecraftforge.fml.loading.FMLEnvironment"), "dist")))) return;
        Object version = Reach.call(Reach.first("net.minecraftforge.fml.loading.FMLLoader"), null, "versionInfo");
        Object config = Reach.field(Reach.first("net.minecraftforge.fml.loading.FMLPaths"), "CONFIGDIR");
        Inside inside = Builds.start((String) Reach.ask(version, "mcVersion"), (Path) Reach.ask(config, "get"), "srg", "mojang");
        if (inside == null) return;

        Class<?> keys = Reach.first("net.minecraftforge.client.event.RegisterKeyMappingsEvent");
        if (keys != null) onKeys(keys, e -> Reach.ask(e, "register", inside.key()));
        else Reach.call(Reach.first("net.minecraftforge.client.ClientRegistry"), null, "registerKeyBinding", inside.key()); // 1.18.2

        Class<?> tick = Reach.first("net.minecraftforge.event.TickEvent$ClientTickEvent$Post", "net.minecraftforge.event.TickEvent$ClientTickEvent");
        if (tick.getName().endsWith("$Post")) {
            on(tick, e -> inside.tick());
        } else {
            on(tick, e -> {
                if ("END".equals(phase(e))) inside.tick();
            });
        }
        Class<?> end = Reach.first("net.minecraftforge.event.GameShuttingDownEvent");
        if (end != null) on(end, e -> inside.stop());
        else Runtime.getRuntime().addShutdownHook(new Thread(inside::stop, "Forkioama ends"));

        on(Reach.first(SCREEN + "Render$Post", SCREEN + "DrawScreenEvent$Post"), e -> inside.drawn(Reach.ask(e, "getScreen"), Reach.ask(e, "getGuiGraphics|getPoseStack"),
                ((Number) Reach.ask(e, "getMouseX")).intValue(), ((Number) Reach.ask(e, "getMouseY")).intValue()));
        onClick(Reach.first(SCREEN + "MouseButtonPressed$Pre", SCREEN + "MouseClickedEvent$Pre"), e -> inside.clicked(Reach.ask(e, "getScreen"),
                ((Number) Reach.ask(e, "getMouseX")).doubleValue(), ((Number) Reach.ask(e, "getMouseY")).doubleValue(), button(e)));
    }

    private static String phase(Object tick) {
        try {
            return String.valueOf(tick.getClass().getField("phase").get(tick));
        } catch (ReflectiveOperationException e) {
            return "";
        }
    }

    private static int button(Object click) {
        return Reach.has(click.getClass(), "getButton") ? (Integer) Reach.ask(click, "getButton") : (Integer) Reach.ask(Reach.ask(click, "getInfo"), "button");
    }

    /** Since Forge 56 every event has a bus of its own. */
    private static void on(Class<?> event, Consumer<Object> then) {
        Object own = Reach.field(event, "BUS");
        if (own != null) Reach.call(Reach.first("net.minecraftforge.eventbus.api.bus.EventBus"), own, "addListener", then);
        else Reach.listen(Reach.field(Reach.first("net.minecraftforge.common.MinecraftForge"), "EVENT_BUS"), BUS, PRIORITY, event, then);
    }

    private static void onClick(Class<?> event, Predicate<Object> then) {
        Object own = Reach.field(event, "BUS");
        if (own != null) Reach.call(Reach.first("net.minecraftforge.eventbus.api.bus.CancellableEventBus"), own, "addListener", then);
        else on(event, e -> {
            if (then.test(e)) Reach.ask(e, "setCanceled", true);
        });
    }

    private static void onKeys(Class<?> event, Consumer<Object> then) {
        if (Reach.field(event, "BUS") != null) {
            on(event, then);
            return;
        }
        Class<?> contexts = Reach.first("net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext");
        Object context = Reach.call(contexts, null, "get");
        if (Reach.has(event, "getBus")) { // 1.21.6 to 1.21.8
            Object bus = Reach.call(event, null, "getBus", Reach.call(contexts, context, "getModBusGroup"));
            Reach.call(Reach.first("net.minecraftforge.eventbus.api.bus.EventBus"), bus, "addListener", then);
        } else {
            Reach.listen(Reach.call(contexts, context, "getModEventBus"), BUS, PRIORITY, event, then);
        }
    }
}
