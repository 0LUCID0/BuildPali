package dev.buildpali.core.logic.command.form;

import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.core.logic.expression.ExpressionParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link CommandValidation} diagnostic formatting, fallback arithmetic, {@link ExpressionParser} hook, and plan resolution.
 */
class CommandValidationTest {

    @AfterEach
    void clearEvaluator() {
        CommandValidation.setExprEvaluator(null);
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
        vars.put("topY", "=oy + 2**3");
        List<String> steps = Arrays.asList(
            "/bp generate cuboid $wall 5 4 5 at=$origin",
            "/bp edit set air box=$ox,$oy,$oz..$calc($ox+4),$topY,$calc($oz+4)"
        );

        CommandValidation.PlanResult fallbackPlan = CommandValidation.validatePlan(
            new int[]{10, 64, 20}, vars, steps, CommandValidation.Result::ok);

        assertTrue(fallbackPlan.valid);
        assertTrue(fallbackPlan.errors.isEmpty());
        assertEquals("/bp generate cuboid stone_bricks 5 4 5 at=10,64,20", fallbackPlan.steps.get(0).resolvedCommand);
        assertEquals("/bp edit set air box=10,64,20..14,72,24", fallbackPlan.steps.get(1).resolvedCommand);

        CommandValidation.setExprEvaluator((expr, x, y, z) -> new ExpressionParser(expr).evaluate(x, y, z));
        Map<String, String> parserVars = Collections.singletonMap("h", "=floor(max(4, y / 8))");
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
}
