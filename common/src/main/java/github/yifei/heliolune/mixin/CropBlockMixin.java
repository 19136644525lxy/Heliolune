package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * G06: Harvest Moon gives crops a second growth roll (growth speed x2).
 */
@Mixin(CropBlock.class)
public abstract class CropBlockMixin {
    @Inject(method = "randomTick", at = @At("RETURN"))
    private void heliolune$harvestMoonExtraGrowth(BlockState state, ServerLevel level, BlockPos pos,
                                                   RandomSource random, CallbackInfo ci) {
        if (!HelioluneGameplayService.isHarvestMoonGrowth(level)) {
            return;
        }
        CropBlock self = (CropBlock) (Object) this;
        BlockState current = level.getBlockState(pos);
        if (current.getBlock() != self) {
            return;
        }
        int age = self.getAge(current);
        if (age >= self.getMaxAge()) {
            return;
        }
        // Second independent roll: 4% per random tick (matches the pumpkin and
        // melon stem logic and avoids loader-specific growth-speed helpers).
        if (random.nextInt(25) == 0) {
            level.setBlock(pos, self.getStateForAge(age + 1), 2);
        }
    }
}
