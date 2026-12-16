package github.yifei.heliolune.mixin;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.effect.SunMoonHarmonyEffect;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Supplies the Resistance III component of the Sun-Moon Harmony buff without
 * adding a second (vanilla) status effect to the player.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
    private void heliolune$sunMoonHarmonyResistance(DamageSource source, float damage,
                                                    CallbackInfoReturnable<Float> cir) {
        if (damage <= 0.0F) {
            return;
        }
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!entity.hasEffect(Heliolune.SUN_MOON_HARMONY.asHolder())) {
            return;
        }
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS) || source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            return;
        }
        cir.setReturnValue(cir.getReturnValueF() * SunMoonHarmonyEffect.RESISTANCE_DAMAGE_MULTIPLIER);
    }
}
