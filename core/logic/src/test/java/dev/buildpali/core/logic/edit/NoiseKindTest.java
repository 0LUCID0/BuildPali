package dev.buildpali.core.logic.edit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.buildpali.core.logic.brush.NoiseBrush;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Checks that the height-field noise kinds come from one set and that the command and the brush sample the same field. */
class NoiseKindTest {

    @Test
    void otherNamesReadAsTheirKindAndUnknownOnesAreNot() {
        assertEquals(NoiseKind.VORONOI, NoiseKind.of("Cellular"));
        assertEquals(NoiseKind.VORONOI, NoiseKind.of("worley"));
        assertEquals(NoiseKind.RIDGED, NoiseKind.of(" ridged "));
        assertNull(NoiseKind.of("fractal"));
        assertNull(NoiseKind.of(null));
        assertEquals(Arrays.asList("perlin", "simplex", "value", "ridged", "billow", "voronoi"), NoiseKind.words());
    }

    @Test
    void theCommandFieldIsTheKindsField() {
        for (NoiseKind k : NoiseKind.values()) {
            long fieldSeed = new java.util.Random(7).nextLong();
            double viaCommand = WorldEditCommandsHelper.noiseField(k.word(), 7, "java").applyAsDouble(3.7, -1.2);
            assertEquals(k.field(fieldSeed).applyAsDouble(3.7, -1.2), viaCommand, 1e-12, k.word());
            assertTrue(Math.abs(viaCommand) <= 1.0001, k.word() + " stays in -1..1");
        }
    }

    @Test
    void theBrushNamesItsKindByTheCanonicalWord() {
        assertEquals("noise_voronoi", new NoiseBrush(4, "cellular", 1.0).getBrushId());
        assertEquals("noise_perlin", new NoiseBrush(4, null, 1.0).getBrushId());
    }
}
