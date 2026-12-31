package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Draws on the screen, in points of the screen from its upper left corner. Colours are 0xAARRGGBB, those of words 0xRRGGBB. */
public final class Pen {
    /** How many entities one may draw in one picture. */
    static final int FIGURES = 160;
    /** What the game itself draws with. */
    public final GuiGraphics game;
    private final Font font = Minecraft.getInstance().font;

    Pen(Object game) {
        this.game = (GuiGraphics) game;
    }

    public void fill(int x0, int y0, int x1, int y1, int colour) {
        game.fill(x0, y0, x1, y1, colour);
    }

    public int width(String words) {
        return font.width(words);
    }

    public void words(String words, int x, int y, int colour) {
        game.drawString(font, words, x, y, colour);
    }

    public void middle(String words, int x, int y, int colour) {
        game.drawCenteredString(font, words, x, y, colour);
    }

    void picture(Picture p, int w, int h) {
        game.blit(RenderType::guiTextured, Picture.AT, 0, 0, 0, 0, w, h, 1, 1, 1, 1);
    }

    void face(AbstractClientPlayer p, int x, int y, int size) {
        PlayerFaceRenderer.draw(game, p.getSkin(), x, y, size);
    }

    /** What is drawn until {@link #lower} lies over what the screen has drawn so far. */
    void raise() {
        game.pose().pushPose();
        game.pose().translate(0, 0, 400);
    }

    void lower() {
        game.pose().popPose();
    }

    /** Before the entities and after them: what comes lies over everything before. */
    void over() {
        game.flush();
        GpuTexture depth = Minecraft.getInstance().getMainRenderTarget().getDepthTexture();
        if (depth != null) RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(depth, 1);
    }

    /**
     * Draws an entity the way the world does.
     *
     * @param z nearer to the one who looks when it is more
     * @param scale points of the screen to a block
     * @param tall how high it is on the screen
     */
    void entity(Entity e, double x, double y, double z, float scale, double yaw, double tilt, double tall, float partial) {
        PoseStack own = new PoseStack(); // whoever fails half way leaves the screen's own as it was
        own.last().pose().set(game.pose().last().pose());
        own.last().normal().set(game.pose().last().normal());
        own.translate(x, y, z);
        own.mulPose(new Matrix4f().scaling(scale, scale, -scale * DioramaScreen.DEPTH));
        Quaternionf turn = turn(yaw, tilt);
        own.mulPose(turn);
        EntityRenderDispatcher all = Minecraft.getInstance().getEntityRenderDispatcher();
        Quaternionf before = new Quaternionf(all.cameraOrientation());
        all.overrideCameraOrientation(new Quaternionf(turn).conjugate().rotateZ((float) Math.PI).rotateY((float) Math.PI));
        all.setRenderShadow(false);
        Lighting.setupForEntityInInventory();
        game.flush();
        try {
            game.drawSpecial(to -> all.render(e, 0, 0, 0, partial, own, to, LightTexture.FULL_BRIGHT));
        } finally {
            all.setRenderShadow(true);
            all.overrideCameraOrientation(before);
            Lighting.setupFor3DItems();
        }
    }

    /** From the world to right, down and away. */
    static Quaternionf turn(double yaw, double tilt) {
        return new Quaternionf().rotateX((float) (Math.PI + tilt)).rotateY((float) yaw);
    }
}
