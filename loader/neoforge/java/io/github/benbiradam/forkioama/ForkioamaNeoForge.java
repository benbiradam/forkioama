package io.github.benbiradam.forkioama;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.benbiradam.forkioama.client.ClientSetup;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.lwjgl.glfw.GLFW;

@Mod(value = Forkioama.ID, dist = Dist.CLIENT)
public final class ForkioamaNeoForge {
    public ForkioamaNeoForge(IEventBus mod) {
        KeyMapping key = new KeyMapping("key.forkioama.open", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, "key.categories.forkioama");
        ClientSetup.start(key, FMLPaths.CONFIGDIR.get());
        mod.addListener((RegisterKeyMappingsEvent e) -> e.register(key));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> ClientSetup.tick());
        NeoForge.EVENT_BUS.addListener((GameShuttingDownEvent e) -> ClientSetup.stop());
    }
}
