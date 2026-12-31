package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ARGB;

/** A picture that is painted while the game runs. */
final class Picture {
    static final ResourceLocation AT = Game.id("dynamic/diorama");
    private DynamicTexture texture;

    /** @param points 0xAABBGGRR, line after line */
    void paint(int[] points, int w, int h) {
        NativeImage image = texture == null ? null : texture.getPixels();
        if (image == null || image.getWidth() != w || image.getHeight() != h) {
            texture = new DynamicTexture(image = new NativeImage(w, h, false));
            Minecraft.getInstance().getTextureManager().register(AT, texture); // closes the one that was there
        }
        for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++, i++) image.setPixel(x, y, ARGB.fromABGR(points[i]));
        texture.upload();
    }

    void close() {
        Minecraft.getInstance().getTextureManager().release(AT);
        texture = null;
    }
}
