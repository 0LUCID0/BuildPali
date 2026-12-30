package dev.buildpali.core.platform.fabric.v1_21_1.service;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Installing a shared blueprint never replaces one that has the same name. */
class BlueprintInstallTest {

    @Test
    void aTakenNameGetsANumber() {
        assertEquals("installed/house", BlueprintInstall.freeName("installed/house", Set.<String>of()::contains));
        assertEquals("installed/house-3",
            BlueprintInstall.freeName("installed/house", Set.of("installed/house", "installed/house-2")::contains));
    }
}
