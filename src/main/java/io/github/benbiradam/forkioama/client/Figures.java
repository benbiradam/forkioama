package io.github.benbiradam.forkioama.client;

import io.github.benbiradam.forkioama.Forkioama;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Everything that lives, drives or floats, standing on the relief as a small figure of itself. Each one is drawn by its own renderer, so those of other mods look
 * the way their makers want them. One whose renderer cannot do that becomes a dot.
 */
final class Figures {
    private static final double PLAYER = 14; // points on the screen from which on one sees more of a player than his face
    private static final Set<EntityType<?>> DOTS = new HashSet<>();

    /** One of them on the screen: its feet, and how high it stands there. */
    record Figure(Entity entity, double x, double y, double tall, double near, float scale) {}

    private final DioramaScreen map;
    private List<Figure> shown = List.of();

    Figures(DioramaScreen map) {
        this.map = map;
    }

    void draw(Pen pen, float partial) {
        Minecraft mc = Minecraft.getInstance();
        List<Figure> all = new ArrayList<>();
        if (mc.level == null || mc.player == null || !Settings.ENTITIES.get()) {
            shown = all;
            return;
        }
        double sin = Math.sin(map.tilt);
        double cos = Math.cos(map.tilt);
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.isRemoved() || e.isSpectator() || e != mc.player && e.isInvisibleTo(mc.player)) continue;
            if (e instanceof Player && e != mc.player && !Settings.OTHER_PLAYERS.get()) continue;
            double size = Math.max(e.getBbHeight(), e.getBbWidth());
            boolean small = !(e instanceof LivingEntity) && size < 0.8;
            if (small && map.scale * size < 3) continue; // things that lie about only when one is near enough to see them
            Vec3 at = e.getPosition(partial);
            double[] s = map.screenAt(at.x, at.y, at.z);
            if (s == null || s[0] < -60 || s[1] < -60 || s[0] > map.width + 60 || s[1] > map.height + 60) continue;
            double tall = Math.max(e.getBbHeight() * cos + e.getBbWidth() * sin, 0.2) * map.scale;
            if (e instanceof Player && tall < PLAYER) continue; // his face says more
            if (hidden(at.x, at.y + e.getBbHeight() * 0.6, at.z, sin, cos)) continue;
            double shownTall = Math.max(tall, small ? 3 : 9);
            all.add(new Figure(e, s[0], s[1], shownTall, near(at.x, at.y, at.z, sin, cos), (float) (map.scale * shownTall / tall)));
        }
        all.sort(Comparator.comparingDouble(Figure::near));
        shown = all;
        if (all.isEmpty()) return;
        double here = near(map.centreX, map.middle(), map.centreZ, sin, cos);
        pen.over();
        int from = Math.max(0, all.size() - Pen.FIGURES);
        for (int i = 0; i < all.size(); i++) {
            Figure f = all.get(i);
            Entity e = f.entity;
            if (i < from || DOTS.contains(e.getType())) {
                dot(pen, f);
                continue;
            }
            try {
                pen.entity(e, f.x, f.y, DioramaScreen.clamp((f.near - here) * map.scale, -6000, 6000), f.scale, map.yaw, map.tilt, f.tall, partial);
            } catch (Throwable strange) { // it only works in the world, or asks for something that is not there
                DOTS.add(e.getType());
                Forkioama.LOG.info("{} cannot be drawn on a map, it gets a dot", e.getType(), strange);
            }
        }
        pen.over();
    }

    /** How high a player stands there, 0 when only his face is shown. */
    int tall(Player p) {
        for (Figure f : shown) if (f.entity == p) return (int) Math.round(f.tall);
        return 0;
    }

    private void dot(Pen pen, Figure f) {
        int x = (int) Math.round(f.x);
        int y = (int) Math.round(f.y);
        pen.fill(x - 2, y - 4, x + 3, y + 1, 0xFF101010);
        pen.fill(x - 1, y - 3, x + 2, y, f.entity instanceof LivingEntity ? 0xFFE8C84A : 0xFFB8B8B8);
    }

    /** How near to the one who looks. */
    private double near(double x, double y, double z, double sin, double cos) {
        return y * sin - (x * Math.sin(map.yaw) - z * Math.cos(map.yaw)) * cos;
    }

    /** Is there a hill before it? */
    private boolean hidden(double x, double y, double z, double sin, double cos) {
        double[] s = map.screenAt(x, y, z);
        int[] ground = s == null ? null : map.groundAt(s[0], s[1]);
        return ground != null && near(ground[0] + 0.5, ground[1] + 1, ground[2] + 0.5, sin, cos) > near(x, y, z, sin, cos) + 3;
    }

    /** The one under the mouse, the nearest first. */
    Entity at(double x, double y) {
        for (int i = shown.size() - 1; i >= 0; i--) {
            Figure f = shown.get(i);
            double half = Math.max(4, f.tall * 0.4);
            if (Math.abs(x - f.x) <= half && y <= f.y + 3 && y >= f.y - f.tall - 1) return f.entity;
        }
        return null;
    }

    static String describe(Entity e) {
        String name = e.getDisplayName() == null ? e.getName().getString() : e.getDisplayName().getString();
        return e instanceof LivingEntity l ? name + "   " + Math.round(l.getHealth()) + " / " + Math.round(l.getMaxHealth()) : name;
    }
}
