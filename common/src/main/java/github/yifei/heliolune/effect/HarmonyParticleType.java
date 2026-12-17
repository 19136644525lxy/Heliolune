package github.yifei.heliolune.effect;

import net.minecraft.core.particles.SimpleParticleType;

/**
 * Public particle type for the Sun-Moon Harmony buff. Minecraft's
 * {@link SimpleParticleType} constructor is protected, so a tiny public
 * subclass is needed for common-side construction.
 */
public final class HarmonyParticleType extends SimpleParticleType {
    public HarmonyParticleType(boolean overrideLimiter) {
        super(overrideLimiter);
    }
}
