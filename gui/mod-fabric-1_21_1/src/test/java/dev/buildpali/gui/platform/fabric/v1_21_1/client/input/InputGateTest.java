package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that harness input can reach screens without releasing the real cursor gate. */
class InputGateTest {
    @Test
    void syntheticInputNeverEnablesNativeCursorChanges() {
        boolean previous = InputGate.harness;
        int passed = InputGate.passed;
        try {
            InputGate.harness = false;
            assertFalse(InputGate.blocksCursorChanges());
            InputGate.harness = true;
            assertTrue(InputGate.blocksCursorChanges());
            InputGate.inject(() -> {
                assertFalse(InputGate.blocksReal());
                assertTrue(InputGate.blocksCursorChanges());
            });
            assertTrue(InputGate.blocksCursorChanges());
        } finally {
            InputGate.harness = previous;
            InputGate.passed = passed;
        }
    }
}
