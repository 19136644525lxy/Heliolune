package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G03: zombies spawned during a blood moon can break doors unconditionally.
 */
@Mixin(Zombie.class)
public abstract class ZombieMixin {
    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void heliolune$bloodMoonDoorBreaking(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason spawnReason, SpawnGroupData groupData,
                                                  CallbackInfoReturnable<SpawnGroupData> cir) {
        if (HelioluneGameplayService.isBloodMoonGameplay(level.getLevel())) {
            ((Zombie) (Object) this).setCanBreakDoors(true);
        }
    }
}
