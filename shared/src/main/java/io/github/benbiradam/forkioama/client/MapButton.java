package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.Forkioama;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * The way from a flat map to this one: "3D" at the right edge of the map screens of JourneyMap and Xaero's World Map opens the same place in relief,
 * "2D" at the same spot goes back there. The loaders tell when such a screen has been drawn and when somebody clicks on it.
 */
public final class MapButton {
    private static final List<String> MAPS = List.of("journeymap.client.ui.fullscreen.Fullscreen", "xaero.map.gui.GuiMap");
    static final int WIDE = 24;
    static final int HIGH = 18;

    private MapButton() {}

    private static boolean isMap(Screen s) {
        if (s == null || !Settings.MAP_BUTTON.get()) return false;
        for (Class<?> c = s.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) if (MAPS.contains(c.getName())) return true;
        return false;
    }

    static int left(Screen s) {
        return s.width - WIDE - 4;
    }

    /** JourneyMap has its cross in that corner and a warning light under it. */
    static int top(Screen map) {
        return map.getClass().getName().startsWith("journeymap") ? 60 : 4;
    }

    static boolean over(Screen s, Screen map, double x, double y) {
        return x >= left(s) && x < left(s) + WIDE && y >= top(map) && y < top(map) + HIGH;
    }

    static void draw(GuiGraphics g, Screen s, Screen map, String words, boolean lit) {
        int x = left(s);
        int y = top(map);
        g.fill(x, y, x + WIDE, y + HIGH, 0xFF000000);
        g.fill(x + 1, y + 1, x + WIDE - 1, y + HIGH - 1, lit ? 0xFF7886B8 : 0xFF6E6E6E);
        g.fill(x + 1, y + 1, x + WIDE - 1, y + 2, lit ? 0xFFBECBFF : 0xFFA8A8A8);
        g.fill(x + 1, y + HIGH - 2, x + WIDE - 1, y + HIGH - 1, lit ? 0xFF4A5684 : 0xFF484848);
        g.drawCenteredString(Minecraft.getInstance().font, words, x + WIDE / 2, y + 5, lit ? 0xFFFFA0 : 0xFFFFFF);
    }

    /** After any screen has been drawn. */
    public static void drawn(Screen s, GuiGraphics g, int mouseX, int mouseY) {
        if (!isMap(s)) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400); // over whatever the map has drawn
        draw(g, s, s, "3D", over(s, s, mouseX, mouseY));
        g.pose().popPose();
    }

    /**
     * Before any screen hears of a click.
     *
     * @return true when it was for this button
     */
    public static boolean clicked(Screen s, double x, double y, int button) {
        if (button != 0 || !isMap(s) || !over(s, s, x, y)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return false;
        double[] at = place(s);
        mc.setScreen(at == null ? new DioramaScreen(s, mc.player.getX(), mc.player.getZ(), 0) : new DioramaScreen(s, at[0], at[1], at[2]));
        return true;
    }

    /** What that map shows: x and z of its middle, and points of the screen to a block or 0. Null when it cannot be read. */
    private static double[] place(Screen s) {
        double window = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        try {
            if (s.getClass().getName().startsWith("journeymap")) {
                double x = ask(s, "getCenterBlockX");
                double z = ask(s, "getCenterBlockZ");
                double wide = 0;
                try {
                    Object state = s.getClass().getMethod("uiState").invoke(null);
                    wide = ((Number) state.getClass().getField("blockSize").get(state)).doubleValue() / window;
                } catch (ReflectiveOperationException older) {
                    // then the own scale stays
                }
                return new double[] {x, z, wide};
            }
            return new double[] {field(s, "cameraX").getDouble(s), field(s, "cameraZ").getDouble(s), field(s, "scale").getDouble(s) / window};
        } catch (ReflectiveOperationException | RuntimeException other) {
            Forkioama.LOG.info("Could not read where {} looks", s.getClass().getName(), other);
            return null;
        }
    }

    private static double ask(Screen s, String name) throws ReflectiveOperationException {
        try {
            return ((Number) s.getClass().getMethod(name, boolean.class).invoke(s, true)).doubleValue();
        } catch (NoSuchMethodException older) {
            return ((Number) s.getClass().getMethod(name).invoke(s)).doubleValue();
        }
    }

    /** Lets the flat map look at the place one has come to. */
    static void lookAt(Screen s, double x, double z) {
        try {
            if (s.getClass().getName().startsWith("journeymap")) {
                s.getClass().getMethod("centerOn", double.class, double.class).invoke(s, x, z);
            } else {
                field(s, "cameraX").setDouble(s, x);
                field(s, "cameraZ").setDouble(s, z);
            }
        } catch (ReflectiveOperationException | RuntimeException other) {
            Forkioama.LOG.info("Could not move {}", s.getClass().getName(), other);
        }
    }

    private static Field field(Screen s, String name) throws NoSuchFieldException {
        for (Class<?> c = s.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!f.getName().equals(name)) continue;
                f.setAccessible(true);
                return f;
            }
        }
        throw new NoSuchFieldException(name);
    }
}
