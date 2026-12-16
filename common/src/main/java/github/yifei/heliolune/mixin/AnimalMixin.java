package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * G04/G07: eclipses pause breeding; Harvest Moon halves the breeding cooldown.
 */
@Mixin(Animal.class)
public abstract class AnimalMixin {
    @Inject(method = "spawnChildFromBreeding", at = @At("HEAD"), cancellable = true)
    private void heliolune$pauseBreeding(ServerLevel level, Animal partner, CallbackInfo ci) {
        if (HelioluneGameplayService.isBreedingPaused(level)) {
            ci.cancel();
        }
    }

    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("RETURN"))
    private void heliolune$halveBreedingCooldown(ServerLevel level, Animal partner,
                                                  net.minecraft.world.entity.AgeableMob offspring,
                                                  CallbackInfo ci) {
        if (HelioluneGameplayService.isBreedingHalfCooldown(level)) {
            Animal self = (Animal) (Object) this;
            self.setAge(3000);
            partner.setAge(3000);
        }
    }
}
