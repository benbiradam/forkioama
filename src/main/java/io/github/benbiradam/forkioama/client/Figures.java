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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Everything that lives, drives or floats, standing on the relief as a small figure of itself. Each one is drawn by its own renderer, so those of other mods look
 * the way their makers want them. One whose renderer cannot do that becomes a dot.
 */
final class Figures {
    private static final double PLAYER = 14; // points on the screen from which on one sees more of a player than his face
    private static final double LEAST = 5; // under this one could not tell what it is: a dot
    private static final Set<EntityType<?>> DOTS = new HashSet<>();

    /** One of them on the screen: its feet, and how high it stands there. */
    record Figure(Entity entity, double x, double y, double tall, double near, float scale) {}

    private final DioramaScreen map;
    private List<Figure> shown = List.of();
    private final List<Figure> dots = new ArrayList<>();

    Figures(DioramaScreen map) {
        this.map = map;
    }

    void draw(Pen pen, float partial) {
        dots.clear();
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
            double tall = Math.max(e.getBbHeight() * cos + e.getBbWidth() * sin, 0.2) * map.scale; // as large as the ground it stands on, always
            if (e instanceof Player && tall < PLAYER) continue; // his face says more
            if (hidden(at.x, at.y + e.getBbHeight() * 0.6, at.z)) continue;
            all.add(new Figure(e, s[0], s[1], tall, map.nearness(at.x, at.y, at.z), (float) map.scale));
        }
        all.sort(Comparator.comparingDouble(Figure::near));
        shown = all;
        if (all.isEmpty()) return;
        int from = Math.max(0, all.size() - Pen.FIGURES);
        for (int i = 0; i < all.size(); i++) {
            Figure f = all.get(i);
            Entity e = f.entity;
            if (f.tall < LEAST || i < from || DOTS.contains(e.getType())) {
                dots.add(f);
                continue;
            }
            try {
                pen.entity(e, f.x, f.y, DioramaScreen.clamp(f.near * map.scale * DioramaScreen.DEPTH, -900, 900), f.scale, map.yaw, map.tilt, f.tall, partial);
            } catch (Throwable strange) { // it only works in the world, or asks for something that is not there
                DOTS.add(e.getType());
                Forkioama.LOG.info("{} cannot be drawn on a map, it gets a dot", e.getType(), strange);
            }
        }
    }

    /** Those one could not make out, or that cannot be drawn. */
    void dots(Pen pen) {
        for (Figure f : dots) dot(pen, f);
        for (Figure f : shown) { // small ones that are drawn, but hard to tell apart: whose side they are on, over their heads
            int side = f.tall > 26 || dots.contains(f) ? NEUTRAL : side(f.entity);
            if (side == NEUTRAL || f.entity instanceof Player) continue;
            int x = (int) Math.round(f.x);
            int y = (int) Math.round(f.y - f.tall) - 4;
            pen.fill(x - 2, y - 2, x + 2, y + 2, 0xFF101010);
            pen.fill(x - 1, y - 1, x + 1, y + 1, side);
        }
    }

    /** How high somebody stands there, 0 when he is not drawn. */
    int tall(Entity p) {
        for (Figure f : shown) if (f.entity == p) return (int) Math.round(f.tall);
        return 0;
    }

    private void dot(Pen pen, Figure f) {
        int x = (int) Math.round(f.x);
        int y = (int) Math.round(f.y);
        if (f.tall < 1.2) { // from very far
            pen.fill(x, y - 1, x + 1, y, side(f.entity));
            return;
        }
        pen.fill(x - 2, y - 4, x + 3, y + 1, 0xFF101010);
        pen.fill(x - 1, y - 3, x + 2, y, side(f.entity));
    }

    private static final int FOE = 0xFFE5402E;
    private static final int FRIEND = 0xFFE8C84A;
    private static final int NEUTRAL = 0xFFD0D0D0;

    /** Red for those who mean harm, yellow for one's own side, grey for everybody else. A vehicle is on the side of whoever sits in it. */
    private static int side(Entity e) {
        Player me = Minecraft.getInstance().player;
        if (me == null) return NEUTRAL;
        if (!(e instanceof LivingEntity) && !e.getPassengers().isEmpty()) e = e.getPassengers().get(0);
        if (e == me || me.isAlliedTo(e) || e instanceof TamableAnimal t && t.isOwnedBy(me)) return FRIEND;
        return e instanceof Enemy || e instanceof Mob m && m.isAggressive() ? FOE : NEUTRAL;
    }

    /** Is there a hill before it? */
    private boolean hidden(double x, double y, double z) {
        double[] s = map.screenAt(x, y, z);
        int[] ground = s == null ? null : map.groundAt(s[0], s[1]);
        return ground != null && map.nearness(ground[0] + 0.5, ground[1] + 1, ground[2] + 0.5) > map.nearness(x, y, z) + 3;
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
