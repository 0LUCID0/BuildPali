package dev.buildpali.core.logic.permission;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies {@link GroupLimits} resolution rules for server-wide defaults, single groups, and overlapping groups.
 */
class GroupLimitsTest {

    private static final GroupLimits.Resolved DEFAULTS = new GroupLimits.Resolved(
        10_000_000, 64, 64, 128, 256, 64, 20, 4
    );

    @Test
    void returnsDefaultsWhenNoGroupMatches() {
        Map<String, GroupLimits.Entry> groups = Collections.singletonMap(
            "vip", new GroupLimits.Entry(50_000_000, 96, 96, 256, 512, 128, 50, 8)
        );
        GroupLimits.Resolved got = GroupLimits.resolve(DEFAULTS, groups, node -> false);
        assertEquals(DEFAULTS, got);
    }

    @Test
    void singleGroupOverridesOnlySetFields() {
        GroupLimits.Entry builder = new GroupLimits.Entry();
        builder.maxBlocksPerEdit = 20_000_000;
        builder.maxUndoSteps = 40;
        Map<String, GroupLimits.Entry> groups = Collections.singletonMap("builder", builder);
        Set<String> perms = new HashSet<>(Collections.singletonList("buildpali.limits.builder"));

        GroupLimits.Resolved got = GroupLimits.resolve(DEFAULTS, groups, perms::contains);
        assertEquals(20_000_000, got.maxBlocksPerEdit());
        assertEquals(40, got.maxUndoSteps());
        assertEquals(DEFAULTS.maxBrushRadius(), got.maxBrushRadius());
        assertEquals(DEFAULTS.maxJobs(), got.maxJobs());
    }

    @Test
    void multipleGroupsTakeLargestValuePerLimit() {
        Map<String, GroupLimits.Entry> groups = new LinkedHashMap<>();
        groups.put("a", new GroupLimits.Entry(5_000_000, 80, 48, 128, 256, 64, 30, 2));
        groups.put("b", new GroupLimits.Entry(30_000_000, 50, 96, 128, 256, 64, 10, 6));
        Set<String> perms = new HashSet<>(Arrays.asList("buildpali.limits.a", "buildpali.limits.b"));

        GroupLimits.Resolved got = GroupLimits.resolve(DEFAULTS, groups, perms::contains);
        assertEquals(30_000_000, got.maxBlocksPerEdit());
        assertEquals(80, got.maxBrushRadius());
        assertEquals(96, got.maxShapeRadius());
        assertEquals(30, got.maxUndoSteps());
        assertEquals(6, got.maxJobs());
    }

    @Test
    void refusalMessageNamesTheExceededLimit() {
        String msg = GroupLimits.refusalMessage("max_blocks", 1500, 1000);
        assertTrue(msg.contains("max_blocks"));
        assertTrue(msg.contains("1500"));
        assertTrue(msg.contains("1000"));
    }
}
