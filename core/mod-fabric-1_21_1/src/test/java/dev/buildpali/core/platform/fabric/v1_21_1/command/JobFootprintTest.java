package dev.buildpali.core.platform.fabric.v1_21_1.command;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which jobs of different players have to wait for one another. */
class JobFootprintTest {

    @Test
    void anUnknownJobOverlapsEveryBoxButNoEntityEdit() {
        JobFootprint box = JobFootprint.box("w", 0, 0, 0, 5, 5, 5, 0);
        assertTrue(JobFootprint.UNKNOWN.overlaps(box));
        assertTrue(box.overlaps(JobFootprint.UNKNOWN));
        assertFalse(JobFootprint.UNKNOWN.overlaps(JobFootprint.NO_BLOCKS), "another player's brush holds up nobody's entities");
        assertFalse(JobFootprint.NO_BLOCKS.overlaps(JobFootprint.UNKNOWN));
        assertFalse(JobFootprint.NO_BLOCKS.overlaps(box));
        assertFalse(JobFootprint.NO_BLOCKS.overlaps(JobFootprint.NO_BLOCKS));
    }
}
