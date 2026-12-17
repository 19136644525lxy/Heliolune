package github.yifei.heliolune.neoforge;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.client.HelioluneClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(Heliolune.MOD_ID)
public final class HelioluneNeoForge {
    public HelioluneNeoForge() {
        Heliolune.init();
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            HelioluneClient.init();
        }
    }
}
