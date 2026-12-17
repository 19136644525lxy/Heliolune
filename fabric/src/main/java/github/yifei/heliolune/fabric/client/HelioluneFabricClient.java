package github.yifei.heliolune.fabric.client;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.client.HelioluneClient;
import net.fabricmc.api.ClientModInitializer;

public final class HelioluneFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HelioluneClient.init();
        Heliolune.LOGGER.info("Heliolune Fabric client initialized");
    }
}
