package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.lwjgl.opengl.GL11;

/** Draws on the screen, in points of the screen from its upper left corner. Colours are 0xAARRGGBB, those of words 0xRRGGBB. */
public final class Pen {
    /** How many entities one may draw in one picture. */
    static final int FIGURES = 160;
    /** What the game itself draws with. */
    public final PoseStack game;
    private final Font font = Minecraft.getInstance().font;

    Pen(Object game) {
        this.game = (PoseStack) game;
    }

    public void fill(int x0, int y0, int x1, int y1, int colour) {
        GuiComponent.fill(game, x0, y0, x1, y1, colour);
    }

    public int width(String words) {
        return font.width(words);
    }

    public void words(String words, int x, int y, int colour) {
        GuiComponent.drawString(game, font, words, x, y, colour);
    }

    public void middle(String words, int x, int y, int colour) {
        GuiComponent.drawCenteredString(game, font, words, x, y, colour);
    }

    void picture(Picture p, int w, int h) {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderTexture(0, Picture.AT);
        GuiComponent.blit(game, 0, 0, w, h, 0, 0, 1, 1, 1, 1);
    }

    void face(AbstractClientPlayer p, int x, int y, int size) {
        RenderSystem.setShaderTexture(0, p.getSkinTextureLocation());
        GuiComponent.blit(game, x, y, size, size, 8, 8, 8, 8, 64, 64);
        RenderSystem.enableBlend();
        GuiComponent.blit(game, x, y, size, size, 40, 8, 8, 8, 64, 64);
        RenderSystem.disableBlend();
    }

    /** What is drawn until {@link #lower} lies over what the screen has drawn so far. */
    void raise() {
        game.pushPose();
        game.translate(0, 0, 400);
    }

    void lower() {
        game.popPose();
    }

    /** Before the entities and after them: what comes lies over everything before. */
    void over() {
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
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
        own.last().pose().load(game.last().pose());
        own.last().normal().load(game.last().normal());
        own.translate(x, y, z);
        own.mulPoseMatrix(Matrix4f.createScaleMatrix(scale, scale, -scale * DioramaScreen.DEPTH));
        Quaternion turn = turn(yaw, tilt);
        own.mulPose(turn);
        EntityRenderDispatcher all = Minecraft.getInstance().getEntityRenderDispatcher();
        Quaternion before = all.cameraOrientation().copy();
        Quaternion camera = turn.copy();
        camera.conj();
        camera.mul(Vector3f.ZP.rotationDegrees(180));
        all.overrideCameraOrientation(camera);
        all.setRenderShadow(false);
        Lighting.setupForEntityInInventory();
        MultiBufferSource.BufferSource to = Minecraft.getInstance().renderBuffers().bufferSource();
        try {
            all.render(e, 0, 0, 0, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, own, to, LightTexture.FULL_BRIGHT);
            to.endBatch();
        } finally {
            all.setRenderShadow(true);
            all.overrideCameraOrientation(before);
            Lighting.setupFor3DItems();
        }
    }

    /** From the world to right, down and away. */
    private static Quaternion turn(double yaw, double tilt) {
        Quaternion q = Vector3f.XP.rotation((float) (Math.PI + tilt));
        q.mul(Vector3f.YP.rotation((float) yaw));
        return q;
    }
}
