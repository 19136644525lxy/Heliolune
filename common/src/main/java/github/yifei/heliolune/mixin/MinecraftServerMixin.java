package github.yifei.heliolune.mixin;

import github.yifei.heliolune.Heliolune;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    private static boolean heliolune$logged;

    @Inject(method = "tickServer", at = @At("HEAD"))
    private void heliolune$onTickServer(CallbackInfo ci) {
        if (!heliolune$logged) {
            heliolune$logged = true;
            Heliolune.LOGGER.info("Heliolune mixin active (MinecraftServer.tickServer)");
        }
    }
}
