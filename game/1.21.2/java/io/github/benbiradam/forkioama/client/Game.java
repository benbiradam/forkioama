package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.benbiradam.forkioama.Forkioama;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

/** What is called differently in every version of the game: here for 1.21.2. */
final class Game {
    private Game() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Forkioama.ID, path);
    }

    private static ResourceLocation any(String id) {
        return ResourceLocation.tryParse(id);
    }

    /** A whole texture of tw x th points on w x h points of the screen, from its upper left corner. */
    static void picture(GuiGraphics g, ResourceLocation texture, int w, int h, int tw, int th) {
        g.blit(RenderType::guiTextured, texture, 0, 0, 0, 0, w, h, tw, th, tw, th);
    }

    static void set(NativeImage image, int x, int y, int abgr) {
        image.setPixel(x, y, ARGB.fromABGR(abgr));
    }

    /** 0xAABBGGRR */
    static int get(NativeImage image, int x, int y) {
        return ARGB.toABGR(image.getPixel(x, y));
    }

    static void face(GuiGraphics g, AbstractClientPlayer p, int x, int y, int size) {
        PlayerFaceRenderer.draw(g, p.getSkin(), x, y, size);
    }

    static int bottom(LevelHeightAccessor level) {
        return level.getMinY();
    }

    /** Null when this game does not know it. */
    static Block block(String id) {
        ResourceLocation at = any(id);
        return at == null || !BuiltInRegistries.BLOCK.containsKey(at) ? null : BuiltInRegistries.BLOCK.getValue(at);
    }

    /** Null when this world does not know it. */
    static Biome biome(ClientLevel level, String id) {
        ResourceLocation at = any(id);
        return at == null ? null : level.registryAccess().lookupOrThrow(Registries.BIOME).getValue(at);
    }
}
