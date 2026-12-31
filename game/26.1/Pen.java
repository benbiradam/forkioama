package io.github.benbiradam.forkioama.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws on the screen, in points of the screen from its upper left corner. Colours are 0xAARRGGBB, those of words 0xRRGGBB. */
public final class Pen {
    /** How many entities one may draw in one picture: each is painted into a picture of its own first. Forge has only one such picture for all of them. */
    static final int FIGURES = one() ? 0 : 48;
    /** What the game itself draws with. */
    public final GuiGraphicsExtractor game;
    private final Font font = Minecraft.getInstance().font;

    Pen(Object game) {
        this.game = (GuiGraphicsExtractor) game;
    }

    private static boolean one() {
        try {
            Class.forName("net.minecraftforge.fml.common.Mod", false, Pen.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public void fill(int x0, int y0, int x1, int y1, int colour) {
        game.fill(x0, y0, x1, y1, colour);
    }

    public int width(String words) {
        return font.width(words);
    }

    public void words(String words, int x, int y, int colour) {
        game.text(font, words, x, y, 0xFF000000 | colour);
    }

    public void middle(String words, int x, int y, int colour) {
        game.centeredText(font, words, x, y, 0xFF000000 | colour);
    }

    void picture(Picture p, int w, int h) {
        game.blit(Picture.AT, 0, 0, w, h, 0, 1, 0, 1);
    }

    void face(AbstractClientPlayer p, int x, int y, int size) {
        PlayerFaceExtractor.extractRenderState(game, p.getSkin(), x, y, size);
    }

    /** What is drawn until {@link #lower} lies over what the screen has drawn so far. */
    void raise() {
        game.nextStratum();
    }

    void lower() {}

    /** Before the entities and after them: what comes lies over everything before. */
    void over() {
        game.nextStratum();
    }

    /**
     * Draws an entity the way the world does.
     *
     * @param z nearer to the one who looks when it is more; they come from the farthest to the nearest here, so it does not matter
     * @param scale points of the screen to a block
     * @param tall how high it is on the screen
     */
    void entity(Entity e, double x, double y, double z, float scale, double yaw, double tilt, double tall, float partial) {
        EntityRenderState state = state(e, partial);
        Quaternionf turn = turn(yaw, tilt);
        Quaternionf upright = new Quaternionf().rotateZ((float) -Math.PI).mul(turn); // for names over heads
        int cx = (int) Math.round(x);
        int cy = (int) Math.round(y);
        int half = (int) Math.ceil(tall * 1.3) + 2;
        game.entity(state, scale, new Vector3f((float) (x - cx) / scale, (float) (y - cy) / scale, 0), turn, upright, cx - half, cy - half, cx + half, cy + half);
    }

    private static <T extends Entity> EntityRenderState state(T e, float partial) {
        EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(e, partial);
        state.lightCoords = 0xF000F0;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        return state;
    }

    /** From the world to right, down and away. */
    static Quaternionf turn(double yaw, double tilt) {
        return new Quaternionf().rotateX((float) (Math.PI + tilt)).rotateY((float) yaw);
    }
}
