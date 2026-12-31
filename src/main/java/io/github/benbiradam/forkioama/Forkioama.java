package io.github.benbiradam.forkioama;

import com.mojang.logging.LogUtils;
import io.github.benbiradam.forkioama.client.ClientSetup;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.NetworkConstants;
import org.slf4j.Logger;

/** A relief map on the table. Only the player's side does anything; on a server it is allowed to be there and does nothing. */
@Mod(Forkioama.ID)
public final class Forkioama {
    public static final String ID = "forkioama";
    public static final Logger LOG = LogUtils.getLogger();

    public Forkioama() {
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (version, network) -> true));
        if (FMLEnvironment.dist == Dist.CLIENT) ClientSetup.init(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
