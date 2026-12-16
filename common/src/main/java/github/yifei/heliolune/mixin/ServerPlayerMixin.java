package github.yifei.heliolune.mixin;

import com.mojang.datafixers.util.Either;
import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G05: sleeping is silently unavailable while the blood moon is active.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Shadow
    public abstract ServerLevel level();

    @Inject(method = "startSleepInBed", at = @At("HEAD"), cancellable = true)
    private void heliolune$blockSleepDuringBloodMoon(AbstractBedBlock bedBlock, BlockState bedBlockState,
                                                      BedRule rule, BlockPos pos,
                                                      CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir) {
        if (HelioluneGameplayService.isSleepBlocked(this.level())) {
            cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
        }
    }
}
