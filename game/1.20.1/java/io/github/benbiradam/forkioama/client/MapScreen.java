package io.github.benbiradam.forkioama.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen that is all map: what the game asks of screens differently from version to version, here for 1.20.1. */
public abstract class MapScreen extends Screen {
    protected MapScreen(Component title) {
        super(title);
    }

    /** The mouse wheel; way is more than nought away from oneself. */
    protected abstract boolean wheel(double x, double y, double way);

    @Override
    public boolean mouseScrolled(double x, double y, double way) {
        return wheel(x, y, way);
    }
}
