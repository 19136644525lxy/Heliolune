package github.yifei.heliolune.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Slow, gently rising sun/moon pixel particle emitted by the Sun-Moon
 * Harmony status effect. It uses one of the two sprites taken from the
 * mod's pixel-art buff icon.
 */
final class HarmonyParticle extends SingleQuadParticle {
    HarmonyParticle(ClientLevel level, double x, double y, double z,
                    double xd, double yd, double zd, TextureAtlasSprite sprite) {
        super(level, x, y, z, xd, yd, zd, sprite);
        this.lifetime = 28 + this.random.nextInt(20);
        this.quadSize = 0.11F + this.random.nextFloat() * 0.05F;
        this.gravity = -0.012F;
        this.friction = 0.97F;
        this.hasPhysics = false;
        this.setColor(1.0F, 1.0F, 1.0F);
        this.alpha = 0.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.age <= this.lifetime) {
            float progress = Math.min(1.0F, (float) this.age / (float) Math.max(1, this.lifetime));
            float fadeIn = Math.min(1.0F, progress / 0.18F);
            float fadeOut = Math.min(1.0F, (1.0F - progress) / 0.30F);
            this.alpha = Math.max(0.0F, Math.min(fadeIn, fadeOut));
        }
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }
}
