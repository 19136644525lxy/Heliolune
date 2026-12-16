package github.yifei.heliolune.client;

import github.yifei.heliolune.Heliolune;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.SkyRenderState;

/**
 * Client sky hooks. The extract hook computes the Heliolune sky state and
 * applies eclipse dimming; the render hook only records first contact (the
 * actual replacement is performed by {@code SkyRendererMixin} through
 * {@link HelioluneSkyRenderer}).
 */
public final class HelioluneSkyHooks {
    private static boolean extractLogged;
    private static boolean renderLogged;

    private HelioluneSkyHooks() {
    }

    public static void onSkyStateExtracted(ClientLevel level, float partialTicks, Camera camera,
                                           SkyRenderState state) {
        HelioluneSkyState.update(level, partialTicks, camera, state);
        if (!extractLogged) {
            extractLogged = true;
            Heliolune.LOGGER.info("Heliolune sky hook active (SkyRenderer.extractRenderState)");
        }
    }

    public static void onSkyRender(SkyRenderState state) {
        if (!renderLogged) {
            renderLogged = true;
            Heliolune.LOGGER.info("Heliolune sky hook active (SkyRenderer.render)");
        }
    }

    /**
     * Runs at the start of a client tick, outside any render pass, where it is
     * safe to upload the Heliolune textures through the texture manager.
     */
    public static void onClientTick() {
        HelioluneClientConfig.loadIfNeeded();
        HelioluneSkyRenderer.preloadTextures();
        HelioluneSkyRenderer.logEnvironment();
    }
}
