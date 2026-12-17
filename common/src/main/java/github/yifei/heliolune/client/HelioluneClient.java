package github.yifei.heliolune.client;

import dev.architectury.registry.client.particle.ParticleProviderRegistry;
import github.yifei.heliolune.Heliolune;

/**
 * Loader-independent client initialization. Both the Fabric and NeoForge
 * client entry points call this after the common mod initialization so that
 * the custom buff particle provider is registered for the right runtime.
 */
public final class HelioluneClient {
    private static boolean initialized;

    private HelioluneClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        ParticleProviderRegistry.register(Heliolune.HARMONY_PARTICLE,
                sprites -> new HarmonyParticleProvider(sprites));
        Heliolune.LOGGER.info("Heliolune client particle providers registered");
    }
}
