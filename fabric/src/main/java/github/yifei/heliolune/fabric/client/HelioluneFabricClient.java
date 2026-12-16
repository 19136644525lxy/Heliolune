package github.yifei.heliolune.fabric.client;

import github.yifei.heliolune.Heliolune;
import net.fabricmc.api.ClientModInitializer;

public final class HelioluneFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Heliolune.LOGGER.info("Heliolune Fabric client initialized");
    }
}
