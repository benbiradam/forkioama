package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.benbiradam.forkioama.Forkioama;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** What the game calls differently from version to version. */
final class Game {
    private Game() {}

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Forkioama.ID, path);
    }

    static Component words(String key) {
        return Component.translatable(key);
    }

    static KeyMapping key(int key) {
        return new KeyMapping("key.forkioama.open", InputConstants.Type.KEYBOARD, key, KeyMapping.Category.register(id("keys")));
    }

    static Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    static void open(Screen to) {
        Minecraft.getInstance().gui.setScreen(to);
    }

    /** minecraft:overworld and the like */
    static String dimension(Level level) {
        return level.dimension().identifier().toString();
    }

    /** How many chunks one sees. */
    static int view() {
        return Minecraft.getInstance().options.getEffectiveRenderDistance();
    }

    static int bottom(LevelHeightAccessor level) {
        return level.getMinY();
    }

    static int chunkX(Entity e) {
        return e.chunkPosition().x();
    }

    static int chunkZ(Entity e) {
        return e.chunkPosition().z();
    }

    /** 0xAABBGGRR */
    static int get(NativeImage image, int x, int y) {
        return ARGB.toABGR(image.getPixel(x, y));
    }

    /** Null when this game does not know it. */
    static Block block(String id) {
        Identifier at = Identifier.tryParse(id);
        return at == null || !BuiltInRegistries.BLOCK.containsKey(at) ? null : BuiltInRegistries.BLOCK.getValue(at);
    }

    /** Null when this world does not know it. */
    static Biome biome(ClientLevel level, String id) {
        Identifier at = Identifier.tryParse(id);
        return at == null ? null : level.registryAccess().lookupOrThrow(Registries.BIOME).getValue(at);
    }

    /** Number of a block's colour on the game's paper maps; {@link Kind} has those that count here. */
    static int kind(BlockState state, ClientLevel level, BlockPos at) {
        return state.getMapColor(level, at).id;
    }

    static int kind(Block block) {
        return block.defaultMapColor().id;
    }

    /** 0xRRGGBB */
    static int colour(int kind) {
        return MapColor.byId(kind).col;
    }

    /** What the biome, or the mod a block is from, puts on its picture; -1 for nothing. */
    static int tint(BlockState state, ClientLevel level, BlockPos at, int index) {
        BlockTintSource from = Minecraft.getInstance().getBlockColors().getTintSource(state, index);
        return from == null ? -1 : from.colorInWorld(state, level, at);
    }
}
