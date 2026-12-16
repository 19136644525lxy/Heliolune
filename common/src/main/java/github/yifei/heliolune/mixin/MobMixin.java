package github.yifei.heliolune.mixin;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G02: monsters spawned during a blood moon are faster, hit harder and may
 * receive a quiet resistance effect.
 */
@Mixin(Mob.class)
public abstract class MobMixin {
    private static final Identifier HELIOLUNE_BLOOD_SPEED = Heliolune.id("blood_moon_speed");
    private static final Identifier HELIOLUNE_BLOOD_DAMAGE = Heliolune.id("blood_moon_damage");

    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void heliolune$bloodMoonBoost(ServerLevelAccessor level, DifficultyInstance difficulty,
                                           EntitySpawnReason spawnReason, SpawnGroupData groupData,
                                           CallbackInfoReturnable<SpawnGroupData> cir) {
        Mob self = (Mob) (Object) this;
        if (!(self instanceof Monster)) {
            return;
        }
        ServerLevel serverLevel = level.getLevel();
        if (!HelioluneGameplayService.isBloodMoonMonsterEffects(serverLevel)) {
            return;
        }
        AttributeInstance speed = self.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(HELIOLUNE_BLOOD_SPEED)) {
            speed.addTransientModifier(new AttributeModifier(HELIOLUNE_BLOOD_SPEED, 0.20,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        AttributeInstance damage = self.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && !damage.hasModifier(HELIOLUNE_BLOOD_DAMAGE)) {
            damage.addTransientModifier(new AttributeModifier(HELIOLUNE_BLOOD_DAMAGE, 0.15,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        if (self.getRandom().nextFloat() < 0.10F && !self.hasEffect(MobEffects.RESISTANCE)) {
            self.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 5, 0,
                    false, false, false));
        }
    }

    /**
     * M14: Hunter's Moon gives monster experience a 10% bonus (rounded to the
     * nearest point, at least the original value).
     */
    @Inject(method = "getBaseExperienceReward", at = @At("RETURN"), cancellable = true)
    private void heliolune$huntersMoonExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
        int value = cir.getReturnValue();
        if (value <= 0 || !((Object) this instanceof Monster)) {
            return;
        }
        if (HelioluneGameplayService.isHuntersMoonXpEnabled(level)) {
            cir.setReturnValue(Math.max(value, (int) Math.round(value * 1.10)));
        }
    }
}
