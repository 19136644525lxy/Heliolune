package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G01: the blood moon raises the global hostile mob cap by 50%.
 */
@Mixin(targets = "net.minecraft.world.level.NaturalSpawner$SpawnState")
public abstract class NaturalSpawnerSpawnStateMixin {
    @Shadow
    private int spawnableChunkCount;

    @Shadow
    private Object2IntOpenHashMap<MobCategory> mobCategoryCounts;

    @Inject(method = "canSpawnForCategoryGlobal", at = @At("HEAD"), cancellable = true)
    private void heliolune$bloodMoonSpawnCap(MobCategory category, CallbackInfoReturnable<Boolean> cir) {
        if (category != MobCategory.MONSTER) {
            return;
        }
        double multiplier = HelioluneGameplayService.monsterCapMultiplier();
        if (multiplier <= 1.0) {
            return;
        }
        int max = (int) (category.getMaxInstancesPerChunk() * (double) this.spawnableChunkCount / 289.0 * multiplier);
        if (this.mobCategoryCounts.getInt(category) < max) {
            cir.setReturnValue(true);
        }
    }
}
