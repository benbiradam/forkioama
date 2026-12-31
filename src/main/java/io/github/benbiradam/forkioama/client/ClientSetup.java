package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.benbiradam.forkioama.api.ForkioamaApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import org.lwjgl.glfw.GLFW;

/** Everything that happens on the player's side. */
public final class ClientSetup {
    static final KeyMapping OPEN = new KeyMapping("key.forkioama.open", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, "key.categories.forkioama");

    private ClientSetup() {}

    public static void init(IEventBus mod) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Settings.SPEC);
        mod.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN));
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::tick);
        MinecraftForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) Ground.close();
        });
        MinecraftForge.EVENT_BUS.addListener((GameShuttingDownEvent e) -> Ground.finish());
        ForkioamaApi.addPins(OwnPins::all);
        ForkioamaApi.addPins(new JourneyMapPins());
        ForkioamaApi.addPins(new XaeroPins());
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Ground.tick(mc.level, mc.player);
        while (OPEN.consumeClick()) if (mc.screen == null) mc.setScreen(new DioramaScreen());
    }
}
