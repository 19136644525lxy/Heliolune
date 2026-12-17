package github.yifei.heliolune.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

final class HarmonyParticleProvider implements ParticleProvider<SimpleParticleType> {
    private final SpriteSet sprites;

    HarmonyParticleProvider(SpriteSet sprites) {
        this.sprites = sprites;
    }

    @Override
    public Particle createParticle(SimpleParticleType options, ClientLevel level,
                                   double x, double y, double z,
                                   double xd, double yd, double zd,
                                   RandomSource random) {
        return new HarmonyParticle(level, x, y, z, xd, yd, zd, this.sprites.get(random));
    }
}
