package github.yifei.heliolune.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HelioluneShaderPacksTest {
    @Test
    void classifiesPriorityShaderPacks() {
        assertEquals(HelioluneShaderPacks.Tier.T1,
                HelioluneShaderPacks.classify("ComplementaryUnbound_r5.10.1.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T1,
                HelioluneShaderPacks.classify("ComplementaryReimagined_r5.5.1.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T1, HelioluneShaderPacks.classify("BSL_v10.0.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T1, HelioluneShaderPacks.classify("Photon_v1.1.zip"));
    }

    @Test
    void classifiesSecondaryShaderPacks() {
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("Solas_v2.1.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("Bliss_v2.1.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("MakeUp-UltraFast-9.3.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("RethinkingVoxels_v1.0.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("Mellow_Shaders_1.0.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("SuperDuperVanilla_v2.0.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("Insanity_Shader.zip"));
        assertEquals(HelioluneShaderPacks.Tier.T2, HelioluneShaderPacks.classify("AstraLex_Shaders.zip"));
    }

    @Test
    void unknownOrAbsentPackFallsBackToOther() {
        assertEquals(HelioluneShaderPacks.Tier.OTHER, HelioluneShaderPacks.classify("Some Custom Pack.zip"));
        assertEquals(HelioluneShaderPacks.Tier.OTHER, HelioluneShaderPacks.classify(null));
        assertEquals(HelioluneShaderPacks.Tier.OTHER, HelioluneShaderPacks.classify("  "));
    }
}
