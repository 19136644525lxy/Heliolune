package github.yifei.heliolune.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import github.yifei.heliolune.client.HelioluneSkyHooks;
import github.yifei.heliolune.client.HelioluneSkyRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V",
            at = @At("RETURN")
    )
    private void heliolune$afterExtractState(ClientLevel level, float partialTicks, Camera camera,
                                             SkyRenderState state, CallbackInfo ci) {
        HelioluneSkyHooks.onSkyStateExtracted(level, partialTicks, camera, state);
    }

    @Inject(
            method = "render(Lnet/minecraft/client/renderer/state/level/SkyRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;Lorg/joml/Vector4f;)V",
            at = @At("HEAD")
    )
    private void heliolune$beforeRender(SkyRenderState state, RenderPass renderPass, Vector4f fogColor,
                                        CallbackInfo ci) {
        HelioluneSkyHooks.onSkyRender(state);
    }

    @Inject(
            method = "renderSunMoonAndStars",
            at = @At("HEAD"),
            cancellable = true
    )
    private void heliolune$replaceSunMoonAndStars(RenderPass renderPass, PoseStack poseStack,
                                                  float sunAngle, float moonAngle, float starAngle,
                                                  MoonPhase moonPhase, float rainBrightness,
                                                  float starBrightness, CallbackInfo ci) {
        if (!HelioluneSkyRenderer.canReplace()) {
            return;
        }
        try {
            poseStack.pushPose();
            try {
                poseStack.rotateDegrees(Axis.YP, -90.0F);
                // Stars are drawn before the Sun and Moon so neither body can
                // ever be covered by a star sprite, even when their quads
                // overlap during an eclipse or the Sun-Moon Harmony effect.
                if (starBrightness > 0.0F) {
                    poseStack.pushPose();
                    try {
                        poseStack.rotate(Axis.XP, starAngle);
                        ((SkyRendererAccessor) (Object) this)
                                .heliolune$renderStars(renderPass, starBrightness, poseStack);
                    } finally {
                        poseStack.popPose();
                    }
                }
                poseStack.pushPose();
                try {
                    poseStack.rotate(Axis.XP, sunAngle);
                    HelioluneSkyRenderer.renderSun(renderPass, rainBrightness, poseStack);
                } finally {
                    poseStack.popPose();
                }
                poseStack.pushPose();
                try {
                    poseStack.rotate(Axis.XP, moonAngle);
                    HelioluneSkyRenderer.renderMoon(renderPass, rainBrightness, poseStack);
                } finally {
                    poseStack.popPose();
                }
            } finally {
                poseStack.popPose();
            }
            ci.cancel();
        } catch (Throwable throwable) {
            HelioluneSkyRenderer.disable(throwable);
        }
    }
}
