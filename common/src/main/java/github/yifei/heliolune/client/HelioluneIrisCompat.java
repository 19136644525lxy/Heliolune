package github.yifei.heliolune.client;

import github.yifei.heliolune.Heliolune;
import java.lang.reflect.Method;

/**
 * Optional bridge to Iris. Iris cancels the vanilla sun and moon draws when a
 * shader pack draws its own celestial bodies, and its render pipeline decides
 * how a draw is classified from the current {@code WorldRenderingPhase}. When a
 * pack is active Heliolune tags its custom celestial draws as SUN/MOON so the
 * pack's sky pass treats them as celestial geometry instead of plain sky, then
 * restores the SKY phase.
 *
 * <p>All access is reflective because Iris is an optional runtime mod.</p>
 */
public final class HelioluneIrisCompat {
    private static boolean initialized;
    private static boolean unavailable;
    private static Method getPipelineManager;
    private static Method getPipelineNullable;
    private static Method setPhase;
    private static Class<?> phaseClass;
    private static Object skyPhase;
    private static Object sunPhase;
    private static Object moonPhase;
    private static boolean packCheckResolved;
    private static Method isPackInUseQuick;
    private static boolean irisPresentResolved;
    private static boolean irisPresent;
    private static boolean packNameResolved;
    private static Method getCurrentPackName;
    private static boolean sodiumResolved;
    private static boolean sodiumPresent;
    private static boolean apiInitialized;
    private static boolean apiUnavailable;
    private static Object irisApi;
    private static Method assignPipeline;
    private static Class<?> irisProgramClass;
    private static boolean pipelineAssigned;
    private static boolean pipelineAssignFailed;

    private HelioluneIrisCompat() {
    }

    /**
     * Switches Iris to the given rendering phase. Returns {@code false} when
     * Iris is absent or has no active shader pipeline.
     */
    public static boolean enterPhase(String phaseName) {
        if (!initialize()) {
            return false;
        }
        try {
            Object manager = getPipelineManager.invoke(null);
            Object pipeline = getPipelineNullable.invoke(manager);
            if (pipeline == null) {
                return false;
            }
            Object phase = switch (phaseName) {
                case "SUN" -> sunPhase;
                case "MOON" -> moonPhase;
                default -> skyPhase;
            };
            if (phase == null) {
                return false;
            }
            setPhase.invoke(pipeline, phase);
            return true;
        } catch (Throwable throwable) {
            markUnavailable(throwable);
            return false;
        }
    }

    public static void restoreSky() {
        if (initialize()) {
            enterPhase("SKY");
        }
    }

    /**
     * Returns true while Iris has an active shader pack. Iris maps render
     * pipelines by identity and skips unknown custom pipelines such as
     * {@code heliolune:pipeline/celestial}; in that case Heliolune lets the
     * vanilla (Iris-handled) sky draw both bodies instead of cancelling it and
     * leaving the sky without a Sun or Moon.
     */
    public static boolean isShaderPackActive() {
        if (!packCheckResolved) {
            packCheckResolved = true;
            try {
                Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
                isPackInUseQuick = iris.getMethod("isPackInUseQuick");
            } catch (Throwable absent) {
                isPackInUseQuick = null;
            }
        }
        if (isPackInUseQuick == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isPackInUseQuick.invoke(null));
        } catch (Throwable throwable) {
            packCheckResolved = false;
            isPackInUseQuick = null;
            return false;
        }
    }

    /** True when Iris (Fabric) or Oculus (NeoForge) is present at runtime. */
    public static boolean isIrisPresent() {
        if (!irisPresentResolved) {
            irisPresentResolved = true;
            try {
                Class.forName("net.irisshaders.iris.Iris");
                irisPresent = true;
            } catch (Throwable absent) {
                irisPresent = false;
            }
        }
        return irisPresent;
    }

    /** Name of the shader pack Iris currently has selected, or null. */
    public static String currentPackName() {
        if (!isIrisPresent()) {
            return null;
        }
        try {
            if (!packNameResolved) {
                packNameResolved = true;
                getCurrentPackName = Class.forName("net.irisshaders.iris.Iris")
                        .getMethod("getCurrentPackName");
            }
            if (getCurrentPackName == null) {
                return null;
            }
            Object value = getCurrentPackName.invoke(null);
            return value instanceof String name && !name.isBlank() ? name : null;
        } catch (Throwable throwable) {
            packNameResolved = false;
            getCurrentPackName = null;
            return null;
        }
    }

    /** True when Sodium (Fabric) or a Sodium-compatible runtime is present. */
    public static boolean isSodiumPresent() {
        if (!sodiumResolved) {
            sodiumResolved = true;
            try {
                Class.forName("net.caffeinemc.mods.sodium.client.SodiumClientMod");
                sodiumPresent = true;
            } catch (Throwable absent) {
                sodiumPresent = false;
            }
        }
        return sodiumPresent;
    }

    /**
     * Registers Heliolune's celestial render pipeline with Iris so an active
     * shader pack can handle the pipeline instead of skipping it as unknown.
     * This is an explicit opt-in bridge used by {@code shader_mode=NATIVE}.
     * Returns true only when the registration succeeded.
     */
    public static boolean assignCelestialPipeline(Object pipeline) {
        if (pipelineAssigned) {
            return true;
        }
        if (pipeline == null || pipelineAssignFailed || !initializeApi()) {
            return false;
        }
        try {
            @SuppressWarnings("unchecked")
            Class<? extends Enum> programEnum = (Class<? extends Enum>) irisProgramClass;
            Object skyTextured = Enum.valueOf(programEnum, "SKY_TEXTURED");
            assignPipeline.invoke(irisApi, pipeline, skyTextured);
            pipelineAssigned = true;
            Heliolune.LOGGER.info(
                    "Heliolune Iris bridge: celestial pipeline assigned to Iris programme SKY_TEXTURED");
            return true;
        } catch (Throwable throwable) {
            pipelineAssignFailed = true;
            Heliolune.LOGGER.warn("Heliolune Iris pipeline bridge unavailable: {}", throwable.toString());
            return false;
        }
    }

    private static boolean initializeApi() {
        if (apiUnavailable) {
            return false;
        }
        if (apiInitialized) {
            return true;
        }
        try {
            Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            irisApi = apiClass.getMethod("getInstance").invoke(null);
            irisProgramClass = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            Class<?> renderPipelineClass = Class.forName("com.mojang.blaze3d.pipeline.RenderPipeline");
            assignPipeline = apiClass.getMethod("assignPipeline", renderPipelineClass, irisProgramClass);
            apiInitialized = true;
            return true;
        } catch (Throwable absent) {
            apiUnavailable = true;
            return false;
        }
    }

    private static boolean initialize() {
        if (unavailable) {
            return false;
        }
        if (initialized) {
            return true;
        }
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            getPipelineManager = iris.getMethod("getPipelineManager");
            Class<?> pipelineManager = Class.forName("net.irisshaders.iris.pipeline.PipelineManager");
            getPipelineNullable = pipelineManager.getMethod("getPipelineNullable");
            phaseClass = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPhase");
            Class<?> pipeline = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPipeline");
            setPhase = pipeline.getMethod("setPhase", phaseClass);
            skyPhase = enumConstant("SKY");
            sunPhase = enumConstant("SUN");
            moonPhase = enumConstant("MOON");
            initialized = true;
            Heliolune.LOGGER.info("Heliolune Iris bridge available");
            return true;
        } catch (Throwable absent) {
            unavailable = true;
            return false;
        }
    }

    private static Object enumConstant(String name) {
        @SuppressWarnings("unchecked")
        Class<? extends Enum> enumClass = (Class<? extends Enum>) phaseClass;
        return Enum.valueOf(enumClass, name);
    }

    private static void markUnavailable(Throwable throwable) {
        unavailable = true;
        Heliolune.LOGGER.warn("Heliolune Iris bridge disabled: {}", throwable.toString());
    }
}
