package io.github.benbiradam.forkioama.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** The pictures a block is made of. */
final class Look {
    /** A picture as namespace:path, and the number under which the game asks for its colour, -1 for none. */
    record Side(String picture, int tint) {}

    private Look() {}

    /** Another object after the resource packs have been changed. */
    static Object models() {
        return Minecraft.getInstance().getModelManager().getMissingBlockStateModel();
    }

    /** What one sees from above, or all of it when there is no top. */
    static List<Side> above(BlockState state) {
        List<BlockModelPart> parts = model(state).collectParts(RandomSource.create(42));
        List<BakedQuad> quads = new ArrayList<>();
        for (BlockModelPart p : parts) quads.addAll(p.getQuads(Direction.UP));
        if (quads.isEmpty()) for (BlockModelPart p : parts) quads.addAll(p.getQuads(null));
        List<Side> out = new ArrayList<>();
        for (BakedQuad q : quads) out.add(new Side(q.sprite().contents().name().toString(), q.isTinted() ? q.tintIndex() : -1));
        return out;
    }

    /** The one its crumbs have. */
    static String crumbs(BlockState state) {
        return model(state).particleIcon().contents().name().toString();
    }

    private static BlockStateModel model(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    /** Null when there is no such file. */
    static InputStream open(String picture) throws IOException {
        ResourceLocation at = ResourceLocation.tryParse(picture.replaceFirst(":", ":textures/") + ".png");
        Optional<Resource> file = at == null ? Optional.empty() : Minecraft.getInstance().getResourceManager().getResource(at);
        return file.isEmpty() ? null : file.get().open();
    }
}
