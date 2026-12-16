package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G01: moon events rewrite hostile spawn weights (blood moon x3, full moon
 * zombie/skeleton/creeper x1.25, new moon and micromoon +15%).
 */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {
    @Inject(method = "mobsAt", at = @At("RETURN"), cancellable = true)
    private static void heliolune$eventSpawnWeights(ServerLevel level, StructureManager structureManager,
                                                     ChunkGenerator generator, MobCategory mobCategory,
                                                     BlockPos pos,
                                                     CallbackInfoReturnable<WeightedList<MobSpawnSettings.SpawnerData>> cir) {
        if (mobCategory != MobCategory.MONSTER) {
            return;
        }
        WeightedList<MobSpawnSettings.SpawnerData> original = cir.getReturnValue();
        if (original == null || original.isEmpty()) {
            return;
        }
        WeightedList.Builder<MobSpawnSettings.SpawnerData> builder = WeightedList.builder();
        boolean changed = false;
        for (Weighted<MobSpawnSettings.SpawnerData> entry : original.unwrap()) {
            double factor = HelioluneGameplayService.monsterSpawnWeight(level, entry.value().type());
            int weight = (int) Math.max(1L, Math.round(entry.weight() * factor));
            if (weight != entry.weight()) {
                changed = true;
            }
            builder.add(entry.value(), weight);
        }
        if (changed) {
            cir.setReturnValue(builder.build());
        }
    }
}
