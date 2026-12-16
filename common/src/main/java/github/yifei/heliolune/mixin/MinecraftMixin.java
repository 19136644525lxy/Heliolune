package github.yifei.heliolune.mixin;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.client.HelioluneSkyHooks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    private static boolean heliolune$logged;

    @Inject(method = "tick", at = @At("HEAD"))
    private void heliolune$onTick(CallbackInfo ci) {
        HelioluneSkyHooks.onClientTick();
        if (!heliolune$logged) {
            heliolune$logged = true;
            Heliolune.LOGGER.info("Heliolune mixin active (Minecraft.tick)");
        }
    }
}
