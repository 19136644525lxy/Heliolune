package github.yifei.heliolune.client;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HelioluneClientConfigTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void parsesShaderModesCaseInsensitivelyAndFallsBackToAuto() {
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO,
                HelioluneClientConfig.parseShaderMode(null));
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO,
                HelioluneClientConfig.parseShaderMode(" auto "));
        assertEquals(HelioluneClientConfig.ShaderMode.NATIVE,
                HelioluneClientConfig.parseShaderMode("native"));
        assertEquals(HelioluneClientConfig.ShaderMode.VANILLA_PACK,
                HelioluneClientConfig.parseShaderMode("VANILLA_PACK"));
        assertEquals(HelioluneClientConfig.ShaderMode.AUTO,
                HelioluneClientConfig.parseShaderMode("not-a-mode"));
    }
}
