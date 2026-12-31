package io.github.benbiradam.forkioama;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.benbiradam.forkioama.client.ClientSetup;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class ForkioamaFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.forkioama.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, "key.categories.forkioama"));
        ClientSetup.start(key, FabricLoader.getInstance().getConfigDir());
        ClientTickEvents.END_CLIENT_TICK.register(game -> ClientSetup.tick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(game -> ClientSetup.stop());
    }
}
