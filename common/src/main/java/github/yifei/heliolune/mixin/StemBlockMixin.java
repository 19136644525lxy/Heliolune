package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * G06: Harvest Moon gives pumpkin/melon stems an extra growth roll.
 */
@Mixin(StemBlock.class)
public abstract class StemBlockMixin {
    @Inject(method = "randomTick", at = @At("RETURN"))
    private void heliolune$harvestMoonStemGrowth(BlockState state, ServerLevel level, BlockPos pos,
                                                  RandomSource random, CallbackInfo ci) {
        if (!HelioluneGameplayService.isHarvestMoonGrowth(level)) {
            return;
        }
        BlockState current = level.getBlockState(pos);
        if (!(current.getBlock() instanceof StemBlock)) {
            return;
        }
        int age = current.getValue(StemBlock.AGE);
        if (age < StemBlock.MAX_AGE && random.nextInt(25) == 0) {
            level.setBlock(pos, current.setValue(StemBlock.AGE, age + 1), 2);
        }
    }
}
