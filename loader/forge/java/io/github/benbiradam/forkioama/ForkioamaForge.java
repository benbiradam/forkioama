package io.github.benbiradam.forkioama;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.benbiradam.forkioama.client.ClientSetup;
import io.github.benbiradam.forkioama.client.MapButton;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

/** Forge, and NeoForge for 1.20.1, which was still the same. */
@Mod(Forkioama.ID)
public final class ForkioamaForge {
    public ForkioamaForge() {
        if (FMLEnvironment.dist == Dist.CLIENT) OnTheClient.start();
    }

    /** Apart, so that a server never looks at classes it does not have. */
    private static final class OnTheClient {
        static void start() {
            KeyMapping key = new KeyMapping("key.forkioama.open", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, "key.categories.forkioama");
            ClientSetup.start(key, FMLPaths.CONFIGDIR.get());
            FMLJavaModLoadingContext.get().getModEventBus().addListener((RegisterKeyMappingsEvent e) -> e.register(key));
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
                if (e.phase == TickEvent.Phase.END) ClientSetup.tick();
            });
            MinecraftForge.EVENT_BUS.addListener((GameShuttingDownEvent e) -> ClientSetup.stop());
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> MapButton.drawn(e.getScreen(), e.getGuiGraphics(), e.getMouseX(), e.getMouseY()));
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
                if (MapButton.clicked(e.getScreen(), e.getMouseX(), e.getMouseY(), e.getButton())) e.setCanceled(true);
            });
            FMLJavaModLoadingContext.get().getModEventBus().addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(ClientSetup.PICTURES));
        }
    }
}
