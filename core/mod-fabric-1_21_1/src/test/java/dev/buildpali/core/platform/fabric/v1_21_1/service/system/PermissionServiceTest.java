package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which nodes survival mode takes away: those that build, a new one included, not those that manage the server. */
class PermissionServiceTest {

    @Test
    void survivalTakesTheBuildingNodes() {
        for (String node : List.of("buildpali.edit", "buildpali.selection", "buildpali.brush", "buildpali.editor",
                "buildpali.history", "buildpali.history.rollback.others", "buildpali.ai", "buildpali.some_new_tool")) {
            assertTrue(PermissionService.isToolNode(node), node);
        }
    }

    @Test
    void managingTheServerDoesNotDependOnTheMode() {
        for (String node : List.of("buildpali.survival", "buildpali.config", "buildpali.custom", "buildpali.alias.manage",
                "buildpali.args.global", "buildpali.preset.manage", "buildpali.blockentity.privileged",
                "buildpali.bypass.protection", "buildpali.tutorial.apply", "other.mod.node")) {
            assertFalse(PermissionService.isToolNode(node), node);
        }
    }
}
