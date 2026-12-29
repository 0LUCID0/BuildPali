package dev.buildpali.core.logic.command.macro;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Pins how a macro's line is read and written, and that moving one keeps the others in order. */
class MacroStepTest {

    @Test
    void theSameCommandIsOneStepHoweverItIsWritten() {
        for (String written : Arrays.asList("edit set stone", "bp edit set stone", "/bp edit set stone", "  /bp  edit set stone ")) {
            assertEquals(new MacroStep("edit set stone", true), MacroStep.of(written), written);
        }
    }

    @Test
    void aCommandOfTheGameIsRun() {
        assertEquals("run fill 1 2 3 4 5 6 stone", MacroStep.of("/fill 1 2 3 4 5 6 stone").command());
        assertEquals("run /set stone", MacroStep.of("//set stone").command(), "another mod's command keeps its own slash");
        assertEquals("run bpm 3", MacroStep.of("/bpm 3").command(), "bp is a word, not a beginning");
    }

    @Test
    void aStepThatIsOffComesBackOff() {
        MacroStep off = new MacroStep("edit set stone", true).on(false);
        assertEquals("#edit set stone", off.written());
        assertEquals(off, MacroStep.of(off.written()));
        assertFalse(MacroStep.of("# /bp edit set stone").enabled());
        assertEquals("edit set stone", MacroStep.of("# /bp edit set stone").command());
    }

    @Test
    void movingKeepsTheOthersInOrder() {
        java.util.List<MacroStep> steps = MacroStep.all(Arrays.asList("a", "b", "c", "d"));
        assertEquals(Arrays.asList("b", "c", "a", "d"), MacroStep.written(MacroStep.moved(steps, 0, 2)));
        assertEquals(Arrays.asList("d", "a", "b", "c"), MacroStep.written(MacroStep.moved(steps, 3, 0)));
        assertEquals(Arrays.asList("a", "b", "c", "d"), MacroStep.written(MacroStep.moved(steps, 1, 1)));
        assertEquals(Collections.singletonList("a"), MacroStep.written(MacroStep.moved(MacroStep.all(Collections.singletonList("a")), 0, 0)));
    }
}
