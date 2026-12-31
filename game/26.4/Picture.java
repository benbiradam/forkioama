package io.github.benbiradam.forkioama.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** A picture that is painted while the game runs. */
final class Picture {
    static final Identifier AT = Game.id("dynamic/diorama");
    private NativeImage image;
    private TextureResources texture;

    /** @param points 0xAABBGGRR, line after line */
    void paint(int[] points, int w, int h) {
        boolean other = image == null || image.getWidth() != w || image.getHeight() != h;
        if (other) {
            close();
            image = new NativeImage(w, h, false);
        }
        for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++, i++) image.setPixelABGR(x, y, points[i]);
        if (other) {
            texture = TextureResources.from2dImage(() -> "Forkioama", image);
            Minecraft.getInstance().getTextureManager().registerProvider(AT, new ExternalTextureProvider(texture));
        } else {
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
        }
    }

    void close() {
        if (image == null) return;
        Minecraft.getInstance().getTextureManager().release(AT);
        texture.close();
        image.close();
        texture = null;
        image = null;
    }
}
