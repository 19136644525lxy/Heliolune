package github.yifei.heliolune.client;

import java.util.Locale;

/**
 * Lightweight shader-pack classification used for logging and the P7
 * compatibility matrix. It never reads or modifies pack files; classification
 * is based only on the active pack name reported by Iris.
 */
public final class HelioluneShaderPacks {
    public enum Tier {
        /** Priority packs from docs/RENDERING.md section 6.3. */
        T1,
        /** Secondary packs checked for safe fallback. */
        T2,
        /** Any other pack: only safe detection and fallback are promised. */
        OTHER
    }

    private HelioluneShaderPacks() {
    }

    public static Tier classify(String packName) {
        if (packName == null || packName.isBlank()) {
            return Tier.OTHER;
        }
        String compact = packName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
        if (containsAny(compact, "complementaryreimagined", "complementaryunbound", "bsl", "photon")) {
            return Tier.T1;
        }
        if (containsAny(compact,
                "solas", "bliss", "makeup", "rethinkingvoxels", "mellow",
                "superdupervanilla", "insanity", "astralex")) {
            return Tier.T2;
        }
        return Tier.OTHER;
    }

    private static boolean containsAny(String value, String... needles) {
        for (String needle : needles) {
            if (value.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
