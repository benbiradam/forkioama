package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.benbiradam.forkioama.Forkioama;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;

/** What is called differently in every version of the game: here for 1.21.1. */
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
        g.blit(texture, 0, 0, w, h, 0, 0, tw, th, tw, th);
    }

    static void set(NativeImage image, int x, int y, int abgr) {
        image.setPixelRGBA(x, y, abgr);
    }

    /** 0xAABBGGRR */
    static int get(NativeImage image, int x, int y) {
        return image.getPixelRGBA(x, y);
    }

    static void face(GuiGraphics g, AbstractClientPlayer p, int x, int y, int size) {
        PlayerFaceRenderer.draw(g, p.getSkin(), x, y, size);
    }

    /**
     * Draws an entity the way the world does.
     *
     * @param z nearer to the one who looks when it is more
     * @param turn from the world to right, down and away
     */
    static void entity(GuiGraphics g, Entity e, double x, double y, double z, float scale, Quaternionf turn, float partial) {
        PoseStack own = new PoseStack(); // whoever fails half way leaves the screen's own as it was
        own.last().pose().set(g.pose().last().pose());
        own.last().normal().set(g.pose().last().normal());
        own.translate(x, y, z);
        own.mulPose(new Matrix4f().scaling(scale, scale, -scale));
        own.mulPose(turn);
        EntityRenderDispatcher all = Minecraft.getInstance().getEntityRenderDispatcher();
        Quaternionf before = new Quaternionf(all.cameraOrientation());
        all.overrideCameraOrientation(new Quaternionf(turn).conjugate().rotateZ((float) Math.PI).rotateY((float) Math.PI));
        all.setRenderShadow(false);
        Lighting.setupForEntityInInventory();
        try {
            all.render(e, 0, 0, 0, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, own, g.bufferSource(), LightTexture.FULL_BRIGHT);
            g.flush();
        } finally {
            all.setRenderShadow(true);
            all.overrideCameraOrientation(before);
            Lighting.setupFor3DItems();
        }
    }

    /** What is drawn from here on lies over everything before. */
    static void over(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    static int bottom(LevelHeightAccessor level) {
        return level.getMinBuildHeight();
    }

    /** Null when this game does not know it. */
    static Block block(String id) {
        ResourceLocation at = any(id);
        return at == null || !BuiltInRegistries.BLOCK.containsKey(at) ? null : BuiltInRegistries.BLOCK.get(at);
    }

    /** Null when this world does not know it. */
    static Biome biome(ClientLevel level, String id) {
        ResourceLocation at = any(id);
        return at == null ? null : level.registryAccess().registryOrThrow(Registries.BIOME).get(at);
    }
}
