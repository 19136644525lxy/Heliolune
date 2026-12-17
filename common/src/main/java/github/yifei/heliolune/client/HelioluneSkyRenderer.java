package github.yifei.heliolune.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.astronomy.Vec3;
import github.yifei.heliolune.client.HelioluneClientConfig.Quality;
import github.yifei.heliolune.client.HelioluneClientConfig.ShaderMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import java.util.function.Supplier;

/**
 * P3 celestial renderer: one custom pipeline for both the Sun and the Moon.
 *
 * <p>The fragment shader receives Heliolune's eclipse geometry through the
 * columns of {@code DynamicTransforms.TextureMat}, so no custom uniform
 * buffers or push constants are required. The Sun and Moon are billboards
 * placed on the vanilla sky angles. During a solar eclipse the real lunar
 * texture is drawn in front of the Sun; while the Sun-Moon Harmony buff is
 * active a second, fully lit silver moon is drawn beside the Sun, matching
 * the buff icon.</p>
 */
public final class HelioluneSkyRenderer {
    private static final Identifier SUN_TEXTURE =
            Identifier.fromNamespaceAndPath(Heliolune.MOD_ID, "textures/environment/sun.png");
    private static final Identifier MOON_TEXTURE =
            Identifier.fromNamespaceAndPath(Heliolune.MOD_ID, "textures/environment/moon.png");
    private static final Identifier SHADER_ID =
            Identifier.fromNamespaceAndPath(Heliolune.MOD_ID, "core/celestial");
    private static final Identifier PIPELINE_ID =
            Identifier.fromNamespaceAndPath(Heliolune.MOD_ID, "pipeline/celestial");
    private static final float CELESTIAL_HEIGHT = 100.0F;
    /** Must match {@code SUN_EXTENT} in celestial.fsh. */
    private static final float SUN_EXTENT = 3.2F;
    private static final float MOON_TYPE = 5.0F;
    private static final float HARMONY_MOON_TYPE = 6.0F;
    private static final float ECLIPSE_MOON_TYPE = 7.0F;
    private static final float SUN_TYPE = 4.0F;
    /**
     * Harmony geometry is expressed as fractions of the configured disc radii,
     * so both sun_size_scale and moon_size_scale visibly resize the pair.
     */
    private static final float HARMONY_DAY_MOON_RADIUS_FACTOR = 0.45F;
    private static final float HARMONY_DAY_RIGHT_OFFSET = 0.64F;
    private static final float HARMONY_DAY_DOWN_OFFSET = 0.56F;
    private static final float HARMONY_NIGHT_SUN_LEFT_OFFSET = 0.60F;
    private static final float HARMONY_NIGHT_SUN_UP_OFFSET = 0.50F;
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
    private static final Supplier<String> SUN_DEBUG_GROUP = () -> "Heliolune Sun";
    private static final Supplier<String> MOON_DEBUG_GROUP = () -> "Heliolune Moon";
    private static final Supplier<String> ECLIPSE_MOON_DEBUG_GROUP = () -> "Heliolune Eclipse Moon";
    private static final Supplier<String> HARMONY_MOON_DEBUG_GROUP = () -> "Heliolune Harmony Moon";
    private static final Matrix4f SCRATCH_MODEL = new Matrix4f();
    private static final Matrix4f SCRATCH_MODEL_VIEW = new Matrix4f();
    private static final Matrix4f SCRATCH_PARAMETERS = new Matrix4f();
    private static final Vector4f SCRATCH_VECTOR = new Vector4f();
    private static final Vector4f UNIT_COLOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    private static final Vector3f ZERO_TRANSLATION = new Vector3f();

    private static GpuBuffer quadBuffer;
    private static RenderPipeline pipeline;
    private static boolean disabled;
    private static boolean texturesPreloaded;
    private static boolean loggedActive;
    private static String loggedSkyModeKey;
    private static String loggedEnvironmentKey;

    private HelioluneSkyRenderer() {
    }

    public static boolean canReplace() {
        if (disabled || !texturesPreloaded) {
            return false;
        }
        HelioluneClientConfig.Settings config = HelioluneClientConfig.get();
        if (!config.enabled() || config.forceVanilla() || config.quality() == Quality.LOW) {
            return false;
        }
        if (Minecraft.getInstance().level == null || !HelioluneSkyState.current().active()) {
            return false;
        }
        if (!HelioluneIrisCompat.isShaderPackActive()) {
            return true;
        }
        return resolveShaderPackMode(config.shaderMode());
    }

    private static boolean resolveShaderPackMode(ShaderMode mode) {
        if (mode == ShaderMode.VANILLA_PACK || mode == ShaderMode.AUTO) {
            // AUTO is a safe downgrade: Iris skips custom pipelines it has no
            // mapping for, so let the pack's sky draw both bodies instead of
            // cancelling the vanilla draw and leaving the sky empty.
            logSkyMode(mode, false, false);
            return false;
        }
        boolean bridgeReady = HelioluneIrisCompat.assignCelestialPipeline(pipeline());
        logSkyMode(mode, true, bridgeReady);
        return bridgeReady;
    }

    private static void logSkyMode(ShaderMode configured, boolean nativeRequested, boolean bridgeReady) {
        String pack = HelioluneIrisCompat.currentPackName();
        HelioluneShaderPacks.Tier tier = HelioluneShaderPacks.classify(pack);
        String effective = !nativeRequested ? "VANILLA_PACK" : (bridgeReady ? "NATIVE_BRIDGE" : "VANILLA_PACK");
        String key = configured + "|" + effective + "|" + pack + "|" + tier;
        if (key.equals(loggedSkyModeKey)) {
            return;
        }
        loggedSkyModeKey = key;
        if (!nativeRequested) {
            Heliolune.LOGGER.info(
                    "Heliolune shader mode resolved: configured={}, effective={}, pack={}, tier={} "
                            + "(Iris/Oculus shader-pack Sun and Moon are used)",
                    configured, effective, pack == null ? "none" : pack, tier);
        } else if (bridgeReady) {
            Heliolune.LOGGER.info(
                    "Heliolune shader mode resolved: configured={}, effective={}, pack={}, tier={} "
                            + "(Heliolune celestial pipeline handled by the shader pack; experimental)",
                    configured, effective, pack == null ? "none" : pack, tier);
        } else {
            Heliolune.LOGGER.warn(
                    "Heliolune shader mode resolved: configured={}, effective={}, pack={}, tier={} "
                            + "(could not register the Iris pipeline; native sky paused)",
                    configured, effective, pack == null ? "none" : pack, tier);
        }
    }

    /**
     * Logs the detected shader environment once per change. Called on client
     * ticks so the P7 compatibility matrix can be checked from the log.
     */
    public static void logEnvironment() {
        HelioluneClientConfig.Settings config = HelioluneClientConfig.get();
        boolean irisPresent = HelioluneIrisCompat.isIrisPresent();
        boolean irisActive = irisPresent && HelioluneIrisCompat.isShaderPackActive();
        String pack = irisActive ? HelioluneIrisCompat.currentPackName() : null;
        HelioluneShaderPacks.Tier tier = HelioluneShaderPacks.classify(pack);
        boolean sodium = HelioluneIrisCompat.isSodiumPresent();
        String key = config.shaderMode() + "|" + irisPresent + "|" + irisActive + "|"
                + pack + "|" + tier + "|" + sodium;
        if (key.equals(loggedEnvironmentKey)) {
            return;
        }
        loggedEnvironmentKey = key;
        Heliolune.LOGGER.info(
                "Heliolune shader environment: irisPresent={}, irisActive={}, pack={}, tier={}, sodium={}, shaderMode={}",
                irisPresent, irisActive, pack == null ? "none" : pack, tier, sodium, config.shaderMode());
    }

    public static void disable(Throwable throwable) {
        disabled = true;
        Heliolune.LOGGER.error("Heliolune custom sky renderer failed; falling back to vanilla", throwable);
    }

    /**
     * Uploads the Heliolune textures ahead of the sky render pass. Must be called
     * outside an open render pass.
     */
    public static void preloadTextures() {
        if (texturesPreloaded || disabled) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        try {
            TextureManager textureManager = minecraft.getTextureManager();
            textureManager.getTexture(SUN_TEXTURE);
            textureManager.getTexture(MOON_TEXTURE);
            texturesPreloaded = true;
            Heliolune.LOGGER.info("Heliolune sky textures loaded");
        } catch (Throwable throwable) {
            disable(throwable);
        }
    }

    public static void renderSun(RenderPass renderPass, float rainBrightness, PoseStack poseStack) {
        HelioluneSkyState.Snapshot snapshot = HelioluneSkyState.current();
        if (!snapshot.active() || snapshot.sunAltitudeDeg() < -1.0) {
            return;
        }
        HelioluneClientConfig.Settings config = HelioluneClientConfig.get();
        float scale = config.quality() == Quality.HIGH && config.realisticSizes()
                ? (float) (Math.tan(Math.toRadians(snapshot.sunAngularRadiusDeg()))
                * CELESTIAL_HEIGHT * config.sunSizeScale() * SUN_EXTENT)
                : 30.0F * SUN_EXTENT;
        computeBillboardModelView(snapshot.sunDirection(), scale);
        drawBody(renderPass, SUN_DEBUG_GROUP, "SUN", SUN_TEXTURE, SCRATCH_MODEL_VIEW,
                packParameters(SUN_TYPE, snapshot, rainBrightness));
    }

    public static void renderMoon(RenderPass renderPass, float rainBrightness, PoseStack poseStack) {
        HelioluneSkyState.Snapshot snapshot = HelioluneSkyState.current();
        if (!snapshot.active()) {
            return;
        }
        HelioluneClientConfig.Settings config = HelioluneClientConfig.get();
        boolean sunVisible = snapshot.sunAltitudeDeg() >= -1.0;
        boolean moonVisible = snapshot.moonAltitudeDeg() >= -1.0;
        float sunDiscRadius = sunDiscRadiusWorld(config, snapshot);
        float moonDiscRadius = moonDiscRadiusWorld(config, snapshot);
        if (sunVisible && snapshot.solarEclipseActive()) {
            // The real lunar texture is drawn in front of the Sun with the exact
            // visual radius ratio; it occludes the Sun disc and corona behind it.
            float radius = (float) (sunDiscRadius * snapshot.solarMoonRadiusRatio());
            double rightOffset = snapshot.solarMoonX() * sunDiscRadius;
            double upOffset = snapshot.solarMoonY() * sunDiscRadius;
            computeOffsetBillboardModelView(snapshot.sunDirection(), rightOffset, upOffset, radius);
            drawBody(renderPass, ECLIPSE_MOON_DEBUG_GROUP, "MOON", MOON_TEXTURE, SCRATCH_MODEL_VIEW,
                    packParameters(ECLIPSE_MOON_TYPE, snapshot, rainBrightness));
            return;
        }
        if (snapshot.harmonyActive()) {
            if (sunVisible) {
                // Daytime Sun-Moon Harmony: a fully lit silver moon overlaps the
                // lower-right limb of the Sun, mirroring the mob-effect icon.
                // Both discs and their offsets scale with the configured sun and
                // moon sizes, and the pair stays locked to world directions.
                float radius = (sunDiscRadius + moonDiscRadius) * HARMONY_DAY_MOON_RADIUS_FACTOR;
                double separation = sunDiscRadius + radius;
                double rightOffset = separation * HARMONY_DAY_RIGHT_OFFSET;
                double upOffset = -separation * HARMONY_DAY_DOWN_OFFSET;
                computeOffsetBillboardModelView(snapshot.sunDirection(), rightOffset, upOffset, radius);
                drawBody(renderPass, HARMONY_MOON_DEBUG_GROUP, "MOON", MOON_TEXTURE, SCRATCH_MODEL_VIEW,
                        packParameters(HARMONY_MOON_TYPE, snapshot, rainBrightness));
                return;
            }
            if (moonVisible && !snapshot.lunarShadowActive()) {
                // Nighttime Sun-Moon Harmony: anchor the silver full moon on the
                // real lunar direction and draw the golden Sun symbol with its
                // corona above-left of it, again matching the buff icon. The
                // sun quad must include SUN_EXTENT because the shader divides
                // the sun disc coordinates by that value.
                float moonRadius = moonDiscRadius;
                float sunRadius = sunDiscRadius;
                double separation = sunRadius + moonRadius;
                double leftOffset = -separation * HARMONY_NIGHT_SUN_LEFT_OFFSET;
                double upOffset = separation * HARMONY_NIGHT_SUN_UP_OFFSET;
                computeOffsetBillboardModelView(snapshot.moonDirection(), leftOffset, upOffset,
                        sunRadius * SUN_EXTENT);
                drawBody(renderPass, SUN_DEBUG_GROUP, "SUN", SUN_TEXTURE, SCRATCH_MODEL_VIEW,
                        packParameters(SUN_TYPE, snapshot, rainBrightness));
                computeBillboardModelView(snapshot.moonDirection(), moonRadius);
                drawBody(renderPass, HARMONY_MOON_DEBUG_GROUP, "MOON", MOON_TEXTURE, SCRATCH_MODEL_VIEW,
                        packParameters(HARMONY_MOON_TYPE, snapshot, rainBrightness));
                return;
            }
        }
        if (!moonVisible) {
            return;
        }
        computeBillboardModelView(snapshot.moonDirection(), moonDiscRadius);
        drawBody(renderPass, MOON_DEBUG_GROUP, "MOON", MOON_TEXTURE, SCRATCH_MODEL_VIEW,
                packParameters(MOON_TYPE, snapshot, rainBrightness));
    }

    private static float sunDiscRadiusWorld(HelioluneClientConfig.Settings config,
                                            HelioluneSkyState.Snapshot snapshot) {
        return config.quality() == Quality.HIGH && config.realisticSizes()
                ? (float) (Math.tan(Math.toRadians(snapshot.sunAngularRadiusDeg()))
                * CELESTIAL_HEIGHT * config.sunSizeScale())
                : 30.0F;
    }

    private static float moonDiscRadiusWorld(HelioluneClientConfig.Settings config,
                                             HelioluneSkyState.Snapshot snapshot) {
        return config.quality() == Quality.HIGH && config.realisticSizes()
                ? (float) (Math.tan(Math.toRadians(snapshot.moonAngularRadiusDeg()))
                * CELESTIAL_HEIGHT * config.moonSizeScale() * snapshot.moonVisualScale())
                : (float) (20.0F * snapshot.moonVisualScale());
    }

    private static void computeBillboardModelView(Vec3 direction, float scale) {
        computeOffsetBillboardModelView(direction, 0.0, 0.0, scale);
    }

    private static void computeOffsetBillboardModelView(Vec3 direction, double rightOffset,
                                                        double upOffset, float scale) {
        Vec3 d = direction.normalize();
        Vec3 right = d.cross(UP);
        if (right.length() < 1e-6) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        right = right.normalize();
        Vec3 up = right.cross(d).normalize();
        Vec3 center = d.scale(CELESTIAL_HEIGHT).add(right.scale(rightOffset)).add(up.scale(upOffset));
        buildBillboardModelView(center, right, up, scale);
    }

    private static void buildBillboardModelView(Vec3 center, Vec3 right, Vec3 up, float scale) {
        Matrix4f model = SCRATCH_MODEL;
        model.identity();
        // JOML's mXY methods are column X, row Y (column-major storage).
        model.m00((float) (right.x() * scale));
        model.m01((float) (right.y() * scale));
        model.m02((float) (right.z() * scale));
        model.m10(0.0F);
        model.m11(0.0F);
        model.m12(0.0F);
        model.m20((float) (up.x() * scale));
        model.m21((float) (up.y() * scale));
        model.m22((float) (up.z() * scale));
        model.m30((float) center.x());
        model.m31((float) center.y());
        model.m32((float) center.z());
        model.m03(0.0F);
        model.m13(0.0F);
        model.m23(0.0F);
        model.m33(1.0F);
        SCRATCH_MODEL_VIEW.set(RenderSystem.getModelViewStack()).mul(model);
    }

    private static Matrix4f packParameters(float type, HelioluneSkyState.Snapshot snapshot, float rainBrightness) {
        Matrix4f params = SCRATCH_PARAMETERS;
        params.identity();
        params.setColumn(0, SCRATCH_VECTOR.set(
                type,
                (float) snapshot.phaseFraction(),
                (float) snapshot.illumination(),
                rainBrightness));
        params.setColumn(1, SCRATCH_VECTOR.set(
                (float) snapshot.solarMoonX(),
                (float) snapshot.solarMoonY(),
                (float) snapshot.solarMoonRadiusRatio(),
                (float) snapshot.moonEventTint()));
        params.setColumn(2, SCRATCH_VECTOR.set(
                (float) snapshot.lunarShadowX(),
                (float) snapshot.lunarShadowY(),
                (float) snapshot.lunarUmbraRadius(),
                (float) snapshot.lunarPenumbraRadius()));
        params.setColumn(3, SCRATCH_VECTOR.set(
                snapshot.lunarShadowActive() ? 1.0F : 0.0F,
                (float) Math.toRadians(snapshot.librationLongitudeDeg()),
                (float) Math.toRadians(snapshot.librationLatitudeDeg()),
                (float) snapshot.eclipseObscuration()));
        return params;
    }

    private static RenderPipeline pipeline() {
        if (pipeline == null) {
            pipeline = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(PIPELINE_ID)
                    .withVertexShader(SHADER_ID)
                    .withFragmentShader(SHADER_ID)
                    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withCull(false)
                    .build();
        }
        return pipeline;
    }

    private static void drawBody(
            RenderPass renderPass,
            Supplier<String> debugGroup,
            String irisPhase,
            Identifier textureId,
            Matrix4f modelView,
            Matrix4f parameters
    ) {
        TextureHandle texture = Minecraft.getInstance().getTextureManager().getTexture(textureId);
        boolean irisPhaseSet = HelioluneIrisCompat.enterPhase(irisPhase);
        renderPass.pushDebugGroup(debugGroup);
        try {
            renderPass.setPipeline(RenderSystem.getCompiledPipeline(
                    pipeline(),
                    renderPass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(renderPass);
            // DynamicGpuDataStorageMapped compares this transform with the
            // previous one using record equality. The matrices passed to the
            // dynamic uniform must therefore be snapshots: reusing the
            // scratch matrices would make the previous transform mutate too,
            // so every consecutive call would compare equal and keep reusing
            // the first (Sun) buffer slice for the Moon as well.
            Matrix4f modelViewSnapshot = new Matrix4f(modelView);
            Matrix4f parameterSnapshot = new Matrix4f(parameters);
            renderPass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms()
                    .writeTransform(modelViewSnapshot, UNIT_COLOR, ZERO_TRANSLATION, parameterSnapshot));
            renderPass.setUniform("Sampler0", texture.textureView(), texture.sampler());
            renderPass.setVertexBuffer(0, ensureQuadBuffer().slice());
            RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
            renderPass.setIndexBuffer(indices.getBuffer(6), indices.type());
            renderPass.drawIndexed(6, 1, 0, 0, 0);
        } finally {
            if (irisPhaseSet) {
                HelioluneIrisCompat.restoreSky();
            }
            renderPass.popDebugGroup();
        }
        if (!loggedActive) {
            loggedActive = true;
            Heliolune.LOGGER.info("Heliolune celestial shader active (quality={}, sunScale={}, moonScale={})",
                    HelioluneClientConfig.get().quality(),
                    HelioluneClientConfig.get().sunSizeScale(),
                    HelioluneClientConfig.get().moonSizeScale());
        }
    }

    private static GpuBuffer ensureQuadBuffer() {
        if (quadBuffer == null) {
            VertexFormat format = DefaultVertexFormat.POSITION_TEX;
            try (ByteBufferBuilder byteBuffer = ByteBufferBuilder.exactlySized(4 * format.getVertexSize())) {
                BufferBuilder builder = new BufferBuilder(byteBuffer, PrimitiveTopology.QUADS, format);
                builder.addVertex(-1.0F, 0.0F, -1.0F).setUv(0.0F, 1.0F);
                builder.addVertex(1.0F, 0.0F, -1.0F).setUv(1.0F, 1.0F);
                builder.addVertex(1.0F, 0.0F, 1.0F).setUv(1.0F, 0.0F);
                builder.addVertex(-1.0F, 0.0F, 1.0F).setUv(0.0F, 0.0F);
                try (MeshData mesh = builder.buildOrThrow()) {
                    quadBuffer = RenderSystem.getDevice().createBuffer(
                            () -> "Heliolune celestial quad", 32, mesh.vertexBuffer());
                }
            }
        }
        return quadBuffer;
    }

}
