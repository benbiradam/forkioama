package io.github.benbiradam.forkioama.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/forkioama-client.toml */
public final class Settings {
    static final ForgeConfigSpec SPEC;
    static final ForgeConfigSpec.BooleanValue SHADOWS;
    static final ForgeConfigSpec.BooleanValue CONTOURS;
    static final ForgeConfigSpec.DoubleValue EXAGGERATION;
    static final ForgeConfigSpec.BooleanValue REMEMBER;
    static final ForgeConfigSpec.IntValue CHUNKS_A_TICK;
    static final ForgeConfigSpec.BooleanValue JOURNEYMAP;
    static final ForgeConfigSpec.BooleanValue XAERO;
    static final ForgeConfigSpec.BooleanValue OTHER_PLAYERS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("look");
        SHADOWS = b.comment("Hills throw shadows").define("shadows", true);
        CONTOURS = b.comment("Height lines").define("contours", true);
        EXAGGERATION = b.comment("How much steeper than life hills are shown").defineInRange("exaggeration", 1.35, 0.5, 4);
        b.pop().push("ground");
        REMEMBER = b.comment("Remember the ground you have seen, in the folder forkioama of the game").define("remember", true);
        CHUNKS_A_TICK = b.comment("How many loaded chunks are looked at in one tick").defineInRange("chunksPerTick", 2, 0, 16);
        b.pop().push("with");
        JOURNEYMAP = b.comment("Use the map pictures and the waypoints JourneyMap has saved").define("journeymap", true);
        XAERO = b.comment("Show the waypoints of Xaero's Minimap").define("xaero", true);
        OTHER_PLAYERS = b.comment("Show players the game itself shows you").define("otherPlayers", true);
        b.pop();
        SPEC = b.build();
    }

    private Settings() {}
}
