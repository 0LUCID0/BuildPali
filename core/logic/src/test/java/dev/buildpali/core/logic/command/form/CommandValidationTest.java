package dev.buildpali.core.logic.command.form;

import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.core.logic.expression.ExpressionParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link CommandValidation} diagnostic formatting, and plans: their variables, formulas and the places in their steps.
 */
class CommandValidationTest {

    @BeforeEach
    void registerFormula() {
        CommandValidation.setFormula(ExpressionParser.VALUES);
    }

    @AfterEach
    void clearFormula() {
        CommandValidation.setFormula(null);
    }

    @Test
    void resultFormattingIncludesColumnExpectedAndExample() {
        CommandValidation.Result ok = CommandValidation.Result.ok("bp edit set stone");
        assertTrue(ok.valid);
        assertEquals("", ok.formatError());

        CommandValidation.Result fail = CommandValidation.Result.fail(
            "bp edit bogus", 8, "Unknown subcommand", Arrays.asList("set", "replace"), "/bp edit set stone");
        assertFalse(fail.valid);
        String msg = fail.formatError();
        assertTrue(msg.contains("Unknown subcommand"));
        assertTrue(msg.contains("at col 9"));
        assertTrue(msg.contains("set, replace"));
        assertTrue(msg.contains("/bp edit set stone"));
    }

    @Test
    void validatePlanSubstitutesOriginVarsAssignmentsAndInlineCalc() {
        Map<String, String> vars = new LinkedHashMap<String, String>();
        vars.put("wall", "stone_bricks");
        vars.put("top_y", "$calc($oy + 2**3)");
        List<String> steps = Arrays.asList(
            "/bp generate cuboid $wall 5 4 5 at=$origin",
            "/bp edit set air box=$ox,$oy,$oz..$calc($ox+4),$top_y,$calc($oz+4)"
        );

        CommandValidation.PlanResult first = CommandValidation.validatePlan(
            new int[]{10, 64, 20}, vars, steps, CommandValidation.Result::ok);

        assertTrue(first.valid);
        assertTrue(first.errors.isEmpty());
        assertEquals("/bp generate cuboid stone_bricks 5 4 5 at=10,64,20", first.steps.get(0).resolvedCommand);
        assertEquals("/bp edit set air box=10,64,20..14,72,24", first.steps.get(1).resolvedCommand);

        Map<String, String> parserVars = Collections.singletonMap("h", "$calc(floor(max(4, $oy / 8)))");
        CommandValidation.PlanResult parserPlan = CommandValidation.validatePlan(
            new int[]{10, 64, 20}, parserVars,
            Collections.singletonList("/bp generate cylinder stone 5 $h at=$origin"),
            CommandValidation.Result::ok);
        assertTrue(parserPlan.valid);
        assertEquals("/bp generate cylinder stone 5 8 at=10,64,20", parserPlan.steps.get(0).resolvedCommand);
    }

    @Test
    void validatePlanReportsUndefinedVariableBadCalcAndInvalidStep() {
        Map<String, String> vars = Collections.singletonMap("mat", "stone");
        List<String> steps = Arrays.asList(
            "/bp edit set $missing",
            "/bp generate sphere $mat $calc(1+",
            "/bp edit badcmd"
        );

        CommandValidation.PlanResult plan = CommandValidation.validatePlan(
            new int[]{0, 64, 0}, vars, steps,
            line -> line.contains("badcmd")
                ? CommandValidation.Result.fail(line, 9, "Unknown subcommand", Arrays.asList("set"), "/bp edit set stone")
                : CommandValidation.Result.ok(line));

        assertFalse(plan.valid);
        assertFalse(plan.steps.get(0).validation.valid);
        assertEquals(13, plan.steps.get(0).validation.position);
        assertTrue(plan.steps.get(0).validation.expected.contains("$mat"));

        assertFalse(plan.steps.get(1).validation.valid);
        assertTrue(plan.steps.get(1).validation.message.contains("$calc"));

        assertFalse(plan.steps.get(2).validation.valid);
        assertEquals("Unknown subcommand", plan.steps.get(2).validation.message);
    }

    private static CommandValidation.PlanResult plan(Map<String, String> vars, String... steps) {
        return CommandValidation.validatePlan(new int[]{10, 64, 20}, vars, Arrays.asList(steps), CommandValidation.Result::ok);
    }

    @Test
    void aPlanVariableHasOneValueAndSeesOnlyTheOnesBefore() {
        for (String taken : new String[]{"ox", "origin", "calc", "facing", "Wall", "2nd", ""}) {
            assertFalse(plan(Collections.singletonMap(taken, "1"), "/bp a").valid, taken);
        }
        assertFalse(plan(Collections.singletonMap("n", "$calc($n + 1)"), "/bp a").valid, "its own value");
        Map<String, String> forward = new LinkedHashMap<String, String>();
        forward.put("a", "$b");
        forward.put("b", "2");
        assertFalse(plan(forward, "/bp $a").valid, "a value declared later");
        Map<String, String> inOrder = new LinkedHashMap<String, String>();
        inOrder.put("b", "2");
        inOrder.put("a", "$calc($b * 3)");
        assertEquals("/bp 6 2", plan(inOrder, "/bp $a $b").steps.get(0).resolvedCommand);
    }

    @Test
    void anEqualsSignDoesNotCalculate() {
        CommandValidation.PlanResult plan = plan(Collections.singletonMap("h", "=oy - 60"), "/bp a");
        assertFalse(plan.valid);
        assertTrue(plan.errors.get(0).contains("$calc($oy - 60)"), plan.errors.get(0));
        assertEquals("/bp mask y(..63)", plan(Collections.singletonMap("m", "y(..63)"), "/bp mask $m").steps.get(0).resolvedCommand);
    }

    @Test
    void aStepIsWrittenBackAsACommandLine() {
        Map<String, String> vars = Collections.singletonMap("text", "costs $$5");
        CommandValidation.PlanResult plan = plan(vars, "/bp say $text or $$6", "/bp fill $text? $gone?", "/bp mask regex('a$')");
        assertTrue(plan.valid);
        assertEquals("/bp say costs $$5 or $$6", plan.steps.get(0).resolvedCommand);
        assertEquals("/bp fill text=costs $$5", plan.steps.get(1).resolvedCommand);
        assertEquals("/bp mask regex('a$')", plan.steps.get(2).resolvedCommand);
    }

    @Test
    void withoutAFormulaLayerOnlyFormulasAreRefused() {
        CommandValidation.setFormula(null);
        assertTrue(plan(Collections.singletonMap("m", "stone"), "/bp set $m").valid);
        assertFalse(plan(null, "/bp set $calc(1+1)").valid);
        assertFalse(plan(Collections.singletonMap("m", "$calc(1+1)"), "/bp set $m").valid);
    }
}
