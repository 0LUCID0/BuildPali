package dev.buildpali.api.platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The extension modules' permission checks: refused without a core, and answered by the checker the core installed. */
class PermissionUtilTest {

    @AfterEach
    void noChecker() {
        PermissionUtil.install(null);
    }

    @Test
    void refusedUntilACoreAnswers() {
        Object source = new Object();
        assertFalse(PermissionUtil.hasPermission(source, "buildpali.ai", 0));
        PermissionUtil.install((s, node, level) -> s == source && "buildpali.ai".equals(node) && level == 2);
        assertTrue(PermissionUtil.hasPermission(source, "buildpali.ai", 2), "a refusal from before the core must not stick");
        assertFalse(PermissionUtil.hasPermission(source, "buildpali.other", 2));
        assertFalse(PermissionUtil.hasPermission(null, "buildpali.ai", 2));
    }
}
