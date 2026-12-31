package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.benbiradam.forkioama.Forkioama;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a block looks like from above: the mean colour of its own picture, whichever mod it comes from and whatever resource pack is in use. The colour the game keeps for
 * its paper maps is only a rough one, and many mods never set it.
 *
 * @param colour 0xRRGGBB without what the biome adds
 * @param cover how much of the picture is not see-through, 0 to 1
 * @param tint number under which the game asks for the colour of the biome, -1 for none
 */
record Skin(int colour, double cover, int tint) {
    private static final Skin NONE = new Skin(0, 0, -1);
    private static final Map<BlockState, Skin> SEEN = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, double[]> PICTURES = new ConcurrentHashMap<>();
    private static final double[] NO_PICTURE = new double[4];

    /** Null when it has no picture, for example because another mod draws it by itself. May be called from any thread. */
    static Skin of(BlockState state) {
        Skin s = SEEN.get(state);
        if (s == null) {
            try {
                s = read(state);
            } catch (RuntimeException strange) { // a model that only works in the world
                Forkioama.LOG.debug("No picture of {}", state, strange);
                s = NONE;
            }
            SEEN.put(state, s);
        }
        return s == NONE ? null : s;
    }

    /** Resource packs have been changed. */
    static void forget() {
        SEEN.clear();
        PICTURES.clear();
    }

    private static Skin read(BlockState state) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        RandomSource luck = RandomSource.create(42);
        List<BakedQuad> sides = model.getQuads(state, Direction.UP, luck);
        if (sides.isEmpty()) sides = model.getQuads(state, null, luck); // plants, stairs, machines: whatever they are made of
        double r = 0;
        double g = 0;
        double b = 0;
        double cover = 0;
        int tint = -1;
        int n = 0;
        for (BakedQuad q : sides) {
            double[] c = picture(q.getSprite());
            if (c[3] <= 0) continue;
            if (n == 0) tint = q.isTinted() ? q.getTintIndex() : -1; // the lowest layer gives the colour, what lies over it is mixed in
            r += c[0] * c[3];
            g += c[1] * c[3];
            b += c[2] * c[3];
            cover += c[3];
            n++;
        }
        if (n == 0) {
            double[] c = picture(model.getParticleIcon()); // chests, banners and the like are drawn by code: the crumbs they leave have the right colour
            if (c[3] <= 0) return NONE;
            return new Skin(pack(c[0], c[1], c[2]), c[3], -1);
        }
        return new Skin(pack(r / cover, g / cover, b / cover), cover / n, tint);
    }

    private static int pack(double r, double g, double b) {
        return (int) Math.round(r) << 16 | (int) Math.round(g) << 8 | (int) Math.round(b);
    }

    /** Mean red, green and blue, and how much of it is there. */
    private static double[] picture(TextureAtlasSprite sprite) {
        ResourceLocation name = sprite.contents().name();
        if (name.getPath().equals("missingno")) return NO_PICTURE;
        return PICTURES.computeIfAbsent(name, k -> {
            var file = Minecraft.getInstance().getResourceManager().getResource(k.withPrefix("textures/").withSuffix(".png"));
            if (file.isEmpty()) return NO_PICTURE; // put together by the game itself
            try (InputStream in = file.get().open(); NativeImage image = NativeImage.read(in)) {
                double r = 0;
                double g = 0;
                double b = 0;
                double sum = 0;
                int w = image.getWidth();
                int h = image.getHeight();
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        int c = Game.get(image, x, y);
                        double a = (c >>> 24) / 255.0;
                        if (a < 0.1) continue;
                        r += (c & 255) * a;
                        g += (c >> 8 & 255) * a;
                        b += (c >> 16 & 255) * a;
                        sum += a;
                    }
                }
                return sum <= 0 ? NO_PICTURE : new double[] {r / sum, g / sum, b / sum, sum / (w * h)};
            } catch (IOException unreadable) {
                return NO_PICTURE;
            }
        });
    }

    /** With the colour of the biome on it and as bright as a map wants it: pictures are painted for the light of the game and look too dark here. */
    int with(int tintColour) {
        int c = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double v = (colour >> shift & 255) / 255.0 * ((tintColour >> shift & 255) / 255.0);
            c |= (int) Math.round(255 * Math.pow(v, 0.80)) << shift;
        }
        return c;
    }
}
