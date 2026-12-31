package io.github.benbiradam.forkioama.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen that is all map: what the game asks of screens differently from version to version. */
public abstract class MapScreen extends Screen {
    protected MapScreen(Component title) {
        super(title);
    }

    /** Where a click was and with which button; null in versions that tell it by numbers. */
    static double[] click(Object e) {
        return null;
    }

    /** Where the mouse is now, in points of the screen. */
    static int mouseX() {
        Minecraft mc = Minecraft.getInstance();
        return (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / Math.max(1, mc.getWindow().getScreenWidth()));
    }

    static int mouseY() {
        Minecraft mc = Minecraft.getInstance();
        return (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / Math.max(1, mc.getWindow().getScreenHeight()));
    }

    protected abstract void paint(Pen pen, int mouseX, int mouseY, float partial);

    protected abstract boolean press(double x, double y, int button);

    protected abstract boolean drag(double x, double y, int button, double dx, double dy);

    protected abstract boolean release(double x, double y, int button);

    /** The mouse wheel; way is more than nought away from oneself. */
    protected abstract boolean wheel(double x, double y, double way);

    /** @return false for keys that mean nothing here */
    protected abstract boolean key(int key, int mods, boolean opens);

    @Override
    public void render(GuiGraphics game, int mouseX, int mouseY, float partial) {
        paint(new Pen(game), mouseX, mouseY, partial);
        super.render(game, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(x, y, button) || press(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return super.mouseDragged(x, y, button, dx, dy) || drag(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(x, y, button) || release(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double way) {
        return wheel(x, y, way);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return key(key, mods, ClientSetup.open != null && ClientSetup.open.matches(key, scan)) || super.keyPressed(key, scan, mods);
    }

    /** The map is there already when the buttons are drawn: nothing may blur or darken it. */
    @Override
    public void renderBackground(GuiGraphics game, int mouseX, int mouseY, float partial) {}

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
