package dev.buildpali.ai.logic.analysis;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pins the structural validator passing a grounded pillar and failing a floating island and an overlong cantilever. */
public class StructuralIntegrityValidatorTest {

    @Test
    void testGroundedPillarPasses() {
        StructuralIntegrityValidator validator = new StructuralIntegrityValidator(4);
        List<String> commands = Arrays.asList(
                "@offset 0 0 0 minecraft:stone",
                "@offset 0 1 0 minecraft:stone",
                "@offset 0 2 0 minecraft:stone",
                "@offset 0 3 0 minecraft:stone"
        );

        StructuralIntegrityValidator.ValidationReport report =
                validator.validateCommands(commands, 0, 64, 0, 64);

        assertTrue(report.isPassed(), "Grounded pillar starting at y=64 should pass");
        assertEquals(0, report.getIssues().size());
    }

    @Test
    void testFloatingIslandFails() {
        StructuralIntegrityValidator validator = new StructuralIntegrityValidator(4);
        List<String> commands = Arrays.asList(
                "@offset 10 20 10 minecraft:stone",
                "@offset 11 20 10 minecraft:stone",
                "@offset 10 21 10 minecraft:stone"
        );

        // Ground level is 64, but blocks are at anchorY + 20 = 84!
        StructuralIntegrityValidator.ValidationReport report =
                validator.validateCommands(commands, 0, 64, 0, 64);

        assertFalse(report.isPassed(), "Floating blocks at y=84 without foundation should fail");
        assertEquals(1, report.getIssues().size());
        assertEquals(StructuralIntegrityValidator.IssueType.FLOATING_CLUSTER, report.getIssues().get(0).getType());
        assertFalse(report.getSuggestedPillarCommands().isEmpty());
    }

    @Test
    void testExcessiveCantileverOverhang() {
        StructuralIntegrityValidator validator = new StructuralIntegrityValidator(3); // max 3 blocks
        List<String> commands = new ArrayList<String>();
        // Grounded pillar at (0, 64..70, 0)
        for (int y = 0; y <= 6; y++) {
            commands.add("@offset 0 " + y + " 0 minecraft:stone");
        }
        // Horizontal beam extending 6 blocks along X at y=70 (exceeds max 3)
        for (int x = 1; x <= 6; x++) {
            commands.add("@offset " + x + " 6 0 minecraft:oak_planks");
        }

        StructuralIntegrityValidator.ValidationReport report =
                validator.validateCommands(commands, 0, 64, 0, 64);

        assertFalse(report.isPassed(), "6-block cantilever overhang should trigger excessive cantilever warning");
        boolean foundCantilever = false;
        for (StructuralIntegrityValidator.StructuralIssue issue : report.getIssues()) {
            if (issue.getType() == StructuralIntegrityValidator.IssueType.EXCESSIVE_CANTILEVER) {
                foundCantilever = true;
                break;
            }
        }
        assertTrue(foundCantilever, "Should have detected EXCESSIVE_CANTILEVER issue");
    }
}
