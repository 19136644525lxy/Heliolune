package github.yifei.heliolune.effect;

import github.yifei.heliolune.Heliolune;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * The single custom buff of the Sun-Moon Harmony event. Everything the player
 * sees is contained in this one effect: the custom icon, creative-style flight
 * (maintained server-side), Strength V, Speed III, saturation and Resistance III
 * (the last one via LivingEntityMixin). No vanilla status effects are applied.
 */
public final class SunMoonHarmonyEffect extends MobEffect {
    public static final int COLOR = 0xFFD76A;
    /** Strength V: +3.0 attack damage per level * 5 = +15.0. */
    public static final double ATTACK_DAMAGE_BONUS = 15.0;
    /** Speed III: +20% per level * 3 = +60%. */
    public static final double MOVEMENT_SPEED_BONUS = 0.6;
    /** Resistance III: incoming damage multiplier after magic absorption (25 - 15) / 25 = 0.4. */
    public static final float RESISTANCE_DAMAGE_MULTIPLIER = 0.4F;

    public SunMoonHarmonyEffect() {
        super(MobEffectCategory.BENEFICIAL, COLOR, Heliolune.HARMONY_PARTICLE);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, Heliolune.id("effect.sun_moon_harmony.strength"),
                ATTACK_DAMAGE_BONUS, AttributeModifier.Operation.ADD_VALUE);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, Heliolune.id("effect.sun_moon_harmony.speed"),
                MOVEMENT_SPEED_BONUS, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplifier) {
        return tickCount % 20 == 0;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplifier) {
        if (mob instanceof Player player) {
            // Equivalent to vanilla Saturation I: 1 food point and saturation modifier 1.0 per second.
            player.getFoodData().eat(amplifier + 1, 1.0F);
        }
        return true;
    }
}
