package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.benbiradam.forkioama.Forkioama;
import io.github.benbiradam.forkioama.api.ForkioamaApi;
import io.github.benbiradam.forkioama.api.Pin;
import io.github.benbiradam.forkioama.core.Relief;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The map itself. Drag moves it, right drag turns and tilts it, the wheel changes how much one sees.
 *
 * <p>Made to be extended: {@link #drawOver} is called after the ground and the pins, {@link #onGround} when somebody clicks on the ground, and {@link #screenAt}
 * tells where a place in the world is on the screen.
 */
public class DioramaScreen extends MapScreen {
    private static final int TABLE = 0xFF24201E; // 0xAABBGGRR
    private static final int MOST_POINTS = 1_000_000;
    /** Points of the screen to a block, from the farthest look to the nearest. */
    private static final double FARTHEST = 0.03;
    private static final double NEAREST = 24;
    /** Points of depth to a point of the screen: a wide map lies in full between what the game cuts off before a screen and behind it. */
    public static final float DEPTH = 0.1f;

    // where one looked last time, so that the map opens as it was closed
    private static double lastYaw = Math.toRadians(25);
    private static double lastTilt = Math.toRadians(40);
    private static double lastScale = 1.6;

    private final Picture picture = new Picture();
    private int fine = 1; // picture points to one point of the screen's grid

    private volatile Relief shown;
    private Relief spare = new Relief();
    private volatile Relief ready;
    private volatile boolean filling;
    private long filledAt;
    private int askedX;
    private int askedZ;
    private int askedStep;

    /** The place in the middle of the screen. */
    protected double centreX;
    protected double centreZ;
    /** Turn and tilt in radians, and points on the screen for one block. */
    protected double yaw = lastYaw;
    protected double tilt = lastTilt;
    protected double scale = lastScale;
    private double middle = Double.NaN; // height of the ground in the middle, follows the hills softly

    private boolean dirty = true;
    private int mouseAtX;
    private int mouseAtY;
    private double pressedX;
    private double pressedY;
    private boolean dragged;
    private boolean profile;
    private List<Pin> pins = List.of();
    private int pinsIn;
    private boolean bare; // without pins
    private Pin visited;
    private String told = "";
    private long toldAt;

    private final Figures figures = new Figures(this);
    private Screen flat; // the map of another mod one has come from

    public DioramaScreen() {
        this(Game.words("screen.forkioama.title"));
    }

    /**
     * The same place as on another map, with a way back to it.
     *
     * @param across points of the screen to a block there, 0 when it is not known
     */
    public DioramaScreen(Screen flat, double x, double z, double across) {
        this();
        this.flat = flat;
        centreX = x;
        centreZ = z;
        if (across > 0) scale = clamp(across, FARTHEST, NEAREST);
    }

    protected DioramaScreen(Component title) {
        super(title);
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null) {
            centreX = me.getX();
            centreZ = me.getZ();
        }
    }

    private static volatile GroundPainter painter;

    /** Draws the ground near by instead of the relief, on every map of this kind. There can be one; the last one counts, null takes it away. */
    public static void setGroundPainter(GroundPainter to) {
        painter = to;
    }

    // ---- for those who build on it -----------------------------------------------------------------------------------------------------

    /** Draw what you like on top of the ground and the pins, below the words. */
    protected void drawOver(Pen pen, int mouseX, int mouseY, float partial) {}

    /**
     * Somebody clicked on the ground without dragging.
     *
     * @param y height there, {@link Relief#UNKNOWN} where nobody has been
     * @return true when that was all there is to do about it
     */
    protected boolean onGround(int x, int y, int z, int button) {
        if (button != 0) return false;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return false;
        OwnPins.add(Game.dimension(level), x, y == Relief.UNKNOWN ? Pin.ON_THE_GROUND : y, z);
        pinsIn = 0;
        return true;
    }

    /** The words along the lower edge while the mouse is on the ground. */
    protected String describe(int x, int y, int z) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return "";
        double dx = x + 0.5 - me.getX();
        double dz = z + 0.5 - me.getZ();
        String at = y == Relief.UNKNOWN ? I18nText.of("screen.forkioama.at_unknown", x, z) : I18nText.of("screen.forkioama.at", x, guessed(x, z) ? "~" + y : String.valueOf(y), z);
        return at + "   " + I18nText.of("screen.forkioama.distance", Math.round(Math.sqrt(dx * dx + dz * dz)), compass(dx, dz));
    }

    private boolean guessed(int x, int z) {
        Relief r = shown;
        return r != null && r.guessedAt(x, z);
    }

    /** Pins to show; by default those of every source. */
    protected List<Pin> pins() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? List.of() : ForkioamaApi.pins(Game.dimension(level));
    }

    /** Where a place in the world is on the screen: x, y. Null while there is no ground yet. */
    public final double[] screenAt(double x, double y, double z) {
        Relief r = shown;
        if (r == null) return null;
        double[] p = r.project(x, y, z);
        p[0] /= fine;
        p[1] /= fine;
        return p;
    }

    /** The block under a point of the screen: x, y, z. Null beside the ground. */
    public final int[] groundAt(double screenX, double screenY) {
        Relief r = shown;
        return r == null ? null : r.pick(screenX * fine, screenY * fine);
    }

    /** Height of the ground in blocks, {@link Relief#UNKNOWN} where nobody has been or beside the piece. */
    public final int heightAt(double x, double z) {
        Relief r = shown;
        return r == null ? Relief.UNKNOWN : r.heightAt(x, z);
    }

    /** Turn and tilt in radians, points of the screen to a block, and how much steeper than life the hills are. */
    public record View(double yaw, double tilt, double scale, double steep) {}

    /** How one looks at it now. */
    public final View view() {
        return new View(yaw, tilt, scale, steep());
    }

    /** The place in the middle of the screen, on the ground. */
    public final Vec3 middleAt() {
        return new Vec3(centreX, middle(), centreZ);
    }

    /** How near a place is to the one who looks, in blocks, against the middle of the screen. */
    public final double nearness(double x, double y, double z) {
        return (y - middle()) * steep() * Math.sin(tilt) - ((x - centreX) * Math.sin(yaw) - (z - centreZ) * Math.cos(yaw)) * Math.cos(tilt);
    }

    /** Near by everything is as high as it is; from far away hills would look flat. */
    private double steep() {
        double k = clamp((scale - 1.2) / 1.8, 0, 1);
        return Settings.EXAGGERATION.get() + (1 - Settings.EXAGGERATION.get()) * k;
    }

    double middle() {
        return Double.isNaN(middle) ? 64 : middle;
    }

    /** Puts a place into the middle. */
    public final void lookAt(double x, double z) {
        centreX = x;
        centreZ = z;
        dirty = true;
    }

    /** Words along the lower edge for two and a half seconds. */
    public final void say(String words) {
        told = words;
        toldAt = System.nanoTime();
    }

    // ---- the ground --------------------------------------------------------------------------------------------------------------------

    private int step() {
        int step = 1;
        while (step < 64 && scale * step < 1.6) step *= 2;
        return step;
    }

    private void ground() {
        Relief fresh = ready;
        if (fresh != null) {
            ready = null;
            spare = shown == null ? new Relief() : shown;
            shown = fresh;
            filling = false;
            filledAt = System.nanoTime();
            dirty = true;
        }
        int step = step();
        int far = Relief.N * step / 16;
        boolean other = shown == null || askedStep != step || Math.abs(centreX - askedX) > far || Math.abs(centreZ - askedZ) > far;
        boolean old = System.nanoTime() - filledAt > (Ground.unfinished ? 100_000_000L : 2_000_000_000L); // new ground may have been seen meanwhile
        if (filling || !old && (!other || shown == null && filledAt != 0)) return;
        filling = true;
        filledAt = System.nanoTime();
        askedStep = step;
        askedX = Mth.floor(centreX);
        askedZ = Mth.floor(centreZ);
        Relief into = spare;
        into.shadows = Settings.SHADOWS.get();
        into.contours = Settings.CONTOURS.get();
        Ground.fill(into, askedX, askedZ, step, good -> {
            if (good) ready = into;
            else filling = false; // asked again in two seconds
        });
    }

    private void relief(Pen pen) {
        ground();
        Relief r = shown;
        if (r == null) {
            pen.fill(0, 0, width, tall(), 0xFF1E2024);
            pen.middle(I18nText.of("screen.forkioama.loading"), width / 2, tall() / 2, 0xFFFFFF);
            return;
        }
        int under = r.heightAt(centreX, centreZ);
        double wanted = under == Relief.UNKNOWN ? r.lowest() : under;
        if (Double.isNaN(middle)) middle = wanted;
        if (Math.abs(wanted - middle) > 0.05) {
            middle += (wanted - middle) * 0.12;
            dirty = true;
        }
        if (dirty) {
            dirty = false;
            r.yaw = yaw;
            r.tilt = tilt;
            r.zoom = scale * r.step * fine;
            r.middleX = (centreX - r.originX) / r.step;
            r.middleZ = (centreZ - r.originZ) / r.step;
            r.middleHeight = middle;
            r.exaggeration = steep();
            int w = width * fine;
            int h = tall() * fine;
            r.draw(w, h, TABLE);
            picture.paint(r.pixels(), w, h);
        }
        pen.picture(picture, width, tall());
    }

    private int tall() {
        return height;
    }

    @Override
    protected void init() {
        int most = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        fine = 1;
        while (fine < most && (long) width * (fine + 1) * tall() * (fine + 1) <= MOST_POINTS) fine++;
        dirty = true;
    }

    @Override
    public void removed() {
        lastYaw = yaw;
        lastTilt = tilt;
        lastScale = scale;
        picture.close();
        dirty = true;
    }

    /** Back to the flat map, at the place one has come to. */
    private void flat() {
        Screen to = flat;
        Game.open(to);
        MapButton.lookAt(to, centreX, centreZ);
    }

    @Override
    public void onClose() {
        if (flat == null) super.onClose();
        else flat();
    }

    // ---- what stands on it ---------------------------------------------------------------------------------------------------------------

    @Override
    protected void paint(Pen pen, int mouseX, int mouseY, float partial) {
        mouseAtX = mouseX;
        mouseAtY = mouseY;
        Ground.watched = System.nanoTime();
        relief(pen);
        if (shown != null) {
            boolean ground = painted(pen, partial);
            if (!ground) pen.over();
            figures.draw(pen, partial);
            air(pen, partial);
            pen.over();
            figures.dots(pen);
            people(pen, partial);
            if (pinsIn-- <= 0) {
                pins = pins();
                pinsIn = 100;
            }
            Pin over = pinAt(mouseX, mouseY);
            if (!bare) for (Pin p : pins) if (p != over) pin(pen, p, pins.size() <= 60);
            if (over != null) pin(pen, over, true);
            drawOver(pen, mouseX, mouseY, partial);
            rose(pen);
            bar(pen);
            if (flat != null) MapButton.draw(pen, this, flat, "2D", MapButton.over(this, flat, mouseX, mouseY));
            int[] at = groundAt(mouseX, mouseY);
            Entity who = over == null ? figures.at(mouseX, mouseY) : null;
            if (profile && at != null) profile(pen, at);
            if (Settings.KEYS.get() && getClass() == DioramaScreen.class) keys(pen); // screens built on this one have keys of their own
            String line = System.nanoTime() - toldAt < 2_500_000_000L ? told : over != null ? describe(over) : who != null ? Figures.describe(who) : at == null ? "" : describe(at[0], at[1], at[2]);
            if (!line.isEmpty()) {
                int w = pen.width(line);
                pen.fill((width - w) / 2 - 4, tall() - 19, (width + w) / 2 + 4, tall() - 6, 0xA0000000);
                pen.middle(line, width / 2, tall() - 16, 0xFFFFFF);
            }
        }
    }

    /** Real blocks near by, when another mod can draw them. */
    private boolean painted(Pen pen, float partial) {
        GroundPainter who = painter;
        if (who == null) return false;
        try {
            return who.paint(this, pen, partial);
        } catch (RuntimeException | LinkageError e) {
            broken(who, e);
            return false;
        }
    }

    private void air(Pen pen, float partial) {
        GroundPainter who = painter;
        if (who == null) return;
        try {
            who.over(this, pen, partial);
        } catch (RuntimeException | LinkageError e) {
            broken(who, e);
        }
    }

    private static void broken(GroundPainter who, Throwable e) {
        Forkioama.LOG.warn("{} draws no ground from now on", who.getClass().getName(), e);
        painter = null;
    }

    /** A pin's name, how far it is and who it comes from. */
    private String describe(Pin p) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null) return p.name();
        double dx = p.x() + 0.5 - me.getX();
        double dz = p.z() + 0.5 - me.getZ();
        return p.name() + "   " + I18nText.of("screen.forkioama.distance", Math.round(Math.hypot(dx, dz)), compass(dx, dz)) + "   " + p.source();
    }

    private static final String[] KEYS = {"drag", "right_drag", "wheel", "click", "del", "tab", "e", "p", "h", "c", "r", "space", "f1"};

    /** What can be done here, in the upper left corner. */
    private void keys(Pen pen) {
        int wide = 0;
        for (String k : KEYS) wide = Math.max(wide, pen.width(I18nText.of("screen.forkioama.key." + k)));
        int y = 8;
        for (String k : KEYS) {
            pen.words(I18nText.of("screen.forkioama.key." + k), 8, y, 0xFFFFFF);
            pen.words(I18nText.of("screen.forkioama.does." + k), 8 + wide + 8, y, 0xB8B8B8);
            y += 11;
        }
    }

    /** The next pin, the nearest to the player first, comes into the middle. */
    private void visit(boolean back) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || pins.isEmpty()) {
            say(I18nText.of("screen.forkioama.no_pins"));
            return;
        }
        List<Pin> all = new ArrayList<>(pins);
        all.sort(Comparator.comparingDouble(p -> Math.hypot(p.x() - me.getX(), p.z() - me.getZ())));
        int at = all.indexOf(visited);
        visited = all.get(at < 0 ? back ? all.size() - 1 : 0 : Math.floorMod(at + (back ? -1 : 1), all.size()));
        lookAt(visited.x() + 0.5, visited.z() + 0.5);
        bare = false;
        say(describe(visited));
    }

    /** Moves the map by a part of the screen, to the right and away as one looks. */
    private void move(double right, double away) {
        right *= width * 0.15 / scale;
        away *= tall() * 0.15 / scale / Math.max(0.3, Math.sin(tilt));
        centreX += right * Math.cos(yaw) + away * Math.sin(yaw);
        centreZ += right * Math.sin(yaw) - away * Math.cos(yaw);
    }

    private double pinHeight(Pin p) {
        if (p.y() != Pin.ON_THE_GROUND) return p.y();
        int y = heightAt(p.x(), p.z());
        return y == Relief.UNKNOWN ? middle : y + 1;
    }

    private static final int STEM = 16;

    private boolean beside(double[] p) {
        return p == null || p[0] < -20 || p[1] < -20 || p[0] > width + 20 || p[1] > tall() + 40;
    }

    private void pin(Pen pen, Pin p, boolean named) {
        double[] at = screenAt(p.x() + 0.5, pinHeight(p), p.z() + 0.5);
        if (beside(at)) return;
        int x = (int) Math.round(at[0]);
        int y = (int) Math.round(at[1]);
        pen.fill(x, y - STEM, x + 1, y, 0xFF101010);
        pen.fill(x - 3, y - STEM - 7, x + 4, y - STEM, 0xFF101010);
        pen.fill(x - 2, y - STEM - 6, x + 3, y - STEM - 1, 0xFF000000 | p.colour());
        if (named) pen.middle(p.name(), x, y - STEM - 17, 0xFFFFFF);
    }

    /** The pin whose head is under the mouse. */
    protected final Pin pinAt(double mouseX, double mouseY) {
        Pin best = null;
        double least = 49;
        if (bare) return null;
        for (Pin p : pins) {
            double[] at = screenAt(p.x() + 0.5, pinHeight(p), p.z() + 0.5);
            if (beside(at)) continue;
            double dx = at[0] - mouseX;
            double dy = at[1] - STEM - 3.5 - mouseY;
            if (dx * dx + dy * dy >= least) continue;
            least = dx * dx + dy * dy;
            best = p;
        }
        return best;
    }

    private void people(Pen pen, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p != mc.player && (!Settings.OTHER_PLAYERS.get() || p.isSpectator() || p.isInvisible())) continue;
            Vec3 at = p.getPosition(partial);
            double[] s = screenAt(at.x, at.y, at.z);
            if (beside(s)) continue;
            int x = (int) Math.round(s[0]);
            int y = (int) Math.round(s[1]);
            double look = Math.toRadians(p.getViewYRot(partial));
            for (int i = 2; i < 12; i++) { // which way he looks, on the ground
                double[] q = screenAt(at.x - Math.sin(look) * i / scale, at.y, at.z + Math.cos(look) * i / scale);
                pen.fill((int) Math.round(q[0]), (int) Math.round(q[1]), (int) Math.round(q[0]) + 1, (int) Math.round(q[1]) + 1, 0xFFFFFFFF);
            }
            y -= figures.tall(p.getRootVehicle());
            pen.fill(x, y - 8, x + 1, y, 0xFF101010);
            pen.fill(x - 5, y - 18, x + 6, y - 7, p == mc.player ? 0xFFFFFFFF : 0xFF101010);
            pen.face(p, x - 4, y - 17, 9);
            if (p != mc.player) pen.middle(p.getName().getString(), x, y - 29, 0xFFFFFF);
        }
    }

    /** North, always, in the upper right corner. */
    private void rose(Pen pen) {
        int x = width - 24;
        int y = flat == null || MapButton.top(flat) > 50 ? 26 : 50;
        double c = Math.cos(yaw);
        double s = Math.sin(yaw);
        double flat = Math.sin(tilt);
        for (int i = -12; i <= 12; i++) {
            int px = x + (int) Math.round(-s * i); // north is away from us when the map is not turned
            int py = y - (int) Math.round(c * i * flat);
            pen.fill(px, py, px + 1, py + 1, i > 0 ? 0xFFE8513F : 0xFFE8E8E8);
        }
        pen.middle("N", x + (int) Math.round(-s * 19), y - (int) Math.round(c * 19 * flat) - 4, 0xFFFFFF);
    }

    /** How long a hundred blocks, or whatever fits, are across the screen. */
    private void bar(Pen pen) {
        int blocks = 1;
        for (int b : new int[] {1, 2, 5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000}) if (b * scale <= 90) blocks = b;
        int w = Math.max(1, (int) Math.round(blocks * scale));
        int x = width - 12 - w;
        int y = tall() - 12;
        pen.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
        pen.fill(x, y - 3, x + 1, y + 1, 0xFFFFFFFF);
        pen.fill(x + w - 1, y - 3, x + w, y + 1, 0xFFFFFFFF);
        pen.middle(String.valueOf(blocks), x + w / 2, y - 12, 0xFFFFFF);
    }

    /** The ground between the player and the mouse from the side, and whether one could see it from here. */
    private void profile(Pen pen, int[] to) {
        LocalPlayer me = Minecraft.getInstance().player;
        Relief r = shown;
        if (me == null || r == null) return;
        int w = Math.min(260, width - 40);
        int h = 46;
        int x0 = 10;
        int y0 = tall() - 30 - h;
        int[] line = r.profile(me.getX(), me.getZ(), to[0], to[2], w);
        double eye = me.getEyeY();
        double end = to[1] == Relief.UNKNOWN ? eye : to[1] + 1.6;
        double low = Math.min(eye, end);
        double high = Math.max(eye, end);
        for (int y : line) {
            if (y == Relief.UNKNOWN) continue;
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        double k = (h - 6) / Math.max(12, high - low);
        pen.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, 0xA0000000);
        boolean clear = true;
        for (int i = 0; i < w; i++) {
            double sight = eye + (end - eye) * i / Math.max(1, w - 1);
            if (line[i] == Relief.UNKNOWN) continue;
            boolean hides = line[i] + 1 > sight && i > 1 && i < w - 2;
            if (hides) clear = false;
            int top = y0 + h - (int) Math.round((line[i] - low) * k);
            pen.fill(x0 + i, Math.min(top, y0 + h - 1), x0 + i + 1, y0 + h, hides ? 0xFFC0564A : 0xFF7E9A62);
        }
        for (int i = 0; i < w; i += 3) {
            double sight = eye + (end - eye) * i / Math.max(1, w - 1);
            int y = y0 + h - (int) Math.round((sight - low) * k);
            pen.fill(x0 + i, y, x0 + i + 1, y + 1, 0xFFFFFFFF);
        }
        pen.words(I18nText.of(clear ? "screen.forkioama.seen" : "screen.forkioama.hidden"), x0, y0 - 13, 0xFFFFFF);
    }

    static double clamp(double x, double least, double most) {
        return Math.max(least, Math.min(most, x));
    }

    /** N, NE, E, ... for a direction on the ground. */
    protected static String compass(double dx, double dz) {
        String[] names = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return names[Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)];
    }

    // ---- hands ---------------------------------------------------------------------------------------------------------------------------

    @Override
    protected boolean press(double x, double y, int button) {
        if (flat != null && button == 0 && MapButton.over(this, flat, x, y)) {
            flat();
            return true;
        }
        pressedX = x;
        pressedY = y;
        dragged = false;
        return true;
    }

    @Override
    protected boolean drag(double x, double y, int button, double dx, double dy) {
        if (!dragged && Math.abs(x - pressedX) + Math.abs(y - pressedY) < 3) return true;
        dragged = true;
        if (button == 1 || button == 2) {
            yaw += dx * 0.009;
            tilt = clamp(tilt + dy * 0.007, Math.toRadians(18), Math.toRadians(88));
        } else {
            double right = -dx / scale;
            double away = dy / scale / Math.max(0.3, Math.sin(tilt));
            centreX += right * Math.cos(yaw) + away * Math.sin(yaw);
            centreZ += right * Math.sin(yaw) - away * Math.cos(yaw);
        }
        dirty = true;
        return true;
    }

    @Override
    protected boolean release(double x, double y, int button) {
        if (dragged) {
            dragged = false;
            return true;
        }
        int[] at = groundAt(x, y);
        return at != null && onGround(at[0], at[1], at[2], button);
    }

    @Override
    protected boolean wheel(double x, double y, double way) {
        int[] under = groundAt(x, y);
        double before = scale;
        scale = clamp(scale * Math.pow(1.22, way), FARTHEST, NEAREST);
        if (under != null) { // what is under the mouse stays there
            double k = 1 - before / scale;
            centreX += (under[0] - centreX) * k;
            centreZ += (under[2] - centreZ) * k;
        }
        dirty = true;
        return true;
    }

    @Override
    protected boolean key(int key, int mods, boolean opens) {
        Minecraft mc = Minecraft.getInstance();
        switch (key) {
            case InputConstants.KEY_SPACE -> {
                if (mc.player != null) lookAt(mc.player.getX(), mc.player.getZ());
            }
            case InputConstants.KEY_R -> yaw = 0;
            case InputConstants.KEY_H -> profile = !profile;
            case InputConstants.KEY_P -> bare = !bare;
            case InputConstants.KEY_E -> Settings.ENTITIES.set(!Settings.ENTITIES.get());
            case InputConstants.KEY_TAB -> visit((mods & 3) != 0); // left and right shift since 26.3, shift or Ctrl before
            case InputConstants.KEY_W, InputConstants.KEY_UP -> move(0, 1);
            case InputConstants.KEY_S, InputConstants.KEY_DOWN -> move(0, -1);
            case InputConstants.KEY_A, InputConstants.KEY_LEFT -> move(-1, 0);
            case InputConstants.KEY_D, InputConstants.KEY_RIGHT -> move(1, 0);
            case InputConstants.KEY_F1 -> {
                Settings.KEYS.set(!Settings.KEYS.get());
                if (!Settings.KEYS.get()) say(I18nText.of("screen.forkioama.keys_back"));
            }
            case InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE -> {
                Pin p = pinAt(mouseAtX, mouseAtY);
                if (p == null || mc.level == null) return true;
                if (OwnPins.remove(Game.dimension(mc.level), p)) pinsIn = 0;
                else say(I18nText.of("screen.forkioama.not_ours", p.source()));
            }
            case InputConstants.KEY_C -> {
                int[] at = groundAt(mouseAtX, mouseAtY);
                if (at == null) return true;
                mc.keyboardHandler.setClipboard(String.format(Locale.ROOT, "%d %s %d", at[0], at[1] == Relief.UNKNOWN ? "~" : String.valueOf(at[1] + 1), at[2]));
                say(I18nText.of("screen.forkioama.copied"));
            }
            default -> {
                if (opens) onClose();
                return opens;
            }
        }
        dirty = true;
        return true;
    }
}
