package github.yifei.heliolune.fabric;

import github.yifei.heliolune.Heliolune;
import net.fabricmc.api.ModInitializer;

public final class HelioluneFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Heliolune.init();
    }
}
