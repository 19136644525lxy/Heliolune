package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G02: during a total solar eclipse the day counts as night for hostile spawns.
 */
@Mixin(Monster.class)
public abstract class MonsterMixin {
    @Inject(method = "isDarkEnoughToSpawn", at = @At("HEAD"), cancellable = true)
    private static void heliolune$eclipseDarkEnough(ServerLevelAccessor level, BlockPos pos,
                                                      RandomSource random,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (HelioluneGameplayService.isTotalSolarGameplay(level.getLevel())) {
            cir.setReturnValue(Boolean.TRUE);
            return;
        }
        // M12: a black moon relaxes the spawn light threshold by one level.
        if (HelioluneGameplayService.isBlackMoonSpawnEnabled(level.getLevel())) {
            if (level.getBrightness(LightLayer.SKY, pos) > random.nextInt(32)) {
                cir.setReturnValue(Boolean.FALSE);
                return;
            }
            DimensionType dimensionType = level.dimensionType();
            int blockLightLimit = dimensionType.monsterSpawnBlockLightLimit();
            if (blockLightLimit < 15 && level.getBrightness(LightLayer.BLOCK, pos) > blockLightLimit) {
                cir.setReturnValue(Boolean.FALSE);
                return;
            }
            int brightness = level.getLevel().isThundering()
                    ? level.getLevel().getMaxLocalRawBrightness(pos, 10)
                    : level.getLevel().getMaxLocalRawBrightness(pos);
            cir.setReturnValue(brightness <= dimensionType.monsterSpawnLightTest().sample(random) + 1);
        }
    }
}
