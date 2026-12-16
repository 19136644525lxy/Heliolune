package github.yifei.heliolune.mixin;

import github.yifei.heliolune.client.HelioluneClientConfig;
import github.yifei.heliolune.client.HelioluneSkyState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the eclipse dimming to the fog / clear colour and the cloud colour
 * as well as to the sky colour, so the whole sky darkens during totality
 * instead of only the upper sky.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Inject(method = "extract", at = @At("TAIL"))
    private void heliolune$dimEclipseAtmosphere(
            DeltaTracker deltaTracker, Camera camera, float worldPartialTicks, CallbackInfo ci
    ) {
        HelioluneSkyState.Snapshot snapshot = HelioluneSkyState.current();
        HelioluneClientConfig.Settings config = HelioluneClientConfig.get();
        if (snapshot.active() && snapshot.eclipseObscuration() > 0.0 && config.darkenSkyDuringEclipse()) {
            float dim = (float) (1.0 - 0.88 * Math.pow(snapshot.eclipseObscuration(), 3.0));
            FogData fog = this.levelRenderState.cameraRenderState.fogData;
            Vector4f fogColor = fog.color;
            fogColor.x *= dim;
            fogColor.y *= dim;
            fogColor.z *= dim;

            int cloudColor = this.levelRenderState.cloudColor;
            int alpha = (cloudColor >>> 24) & 0xFF;
            int red = (int) (((cloudColor >> 16) & 0xFF) * dim);
            int green = (int) (((cloudColor >> 8) & 0xFF) * dim);
            int blue = (int) ((cloudColor & 0xFF) * dim);
            this.levelRenderState.cloudColor = (alpha << 24) | (red << 16) | (green << 8) | blue;
        }
    }
}
