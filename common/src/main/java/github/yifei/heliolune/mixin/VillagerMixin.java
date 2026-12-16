package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.schedule.Activity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * G04: villagers silently panic during a blood moon while their normal
 * schedule resumes once the eclipse ends.
 */
@Mixin(Villager.class)
public abstract class VillagerMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void heliolune$bloodMoonPanic(CallbackInfo ci) {
        Villager self = (Villager) (Object) this;
        if (self.level() instanceof ServerLevel serverLevel
                && HelioluneGameplayService.isBloodMoonMonsterEffects(serverLevel)
                && !self.getBrain().getActiveActivities().contains(Activity.PANIC)) {
            self.getBrain().setActiveActivityIfPossible(Activity.PANIC);
        }
    }
}
