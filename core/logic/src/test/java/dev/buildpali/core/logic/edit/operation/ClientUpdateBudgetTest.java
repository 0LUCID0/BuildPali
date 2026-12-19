package dev.buildpali.core.logic.edit.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Checks that edit resends follow the slowest client's reported chunk rate within the floor and the ceiling. */
class ClientUpdateBudgetTest {

    @Test
    void followsReportedRateBetweenFloorAndCeiling() {
        assertEquals(64, ClientUpdateBudget.effectiveChunks(64, 64.0F));
        assertEquals(40, ClientUpdateBudget.effectiveChunks(64, 39.2F));
        assertEquals(64, ClientUpdateBudget.effectiveChunks(64, 500.0F));
    }

    @Test
    void slowClientKeepsFloor() {
        assertEquals(16, ClientUpdateBudget.effectiveChunks(64, 0.01F));
    }

    @Test
    void unreportedRateUsesCeiling() {
        assertEquals(64, ClientUpdateBudget.effectiveChunks(64, Float.NaN));
    }

    @Test
    void configuredCeilingBelowFloorWins() {
        assertEquals(4, ClientUpdateBudget.effectiveChunks(4, 64.0F));
        assertEquals(4, ClientUpdateBudget.effectiveChunks(4, Float.NaN));
    }

    @Test
    void byteCapScalesWithChunkShare() {
        assertEquals(262_144, ClientUpdateBudget.effectiveBytes(1_048_576, 64, 16));
        assertEquals(1_048_576, ClientUpdateBudget.effectiveBytes(1_048_576, 64, 64));
        assertEquals(ClientUpdateBudget.MIN_BYTES_PER_TICK, ClientUpdateBudget.effectiveBytes(16_384, 64, 1));
    }
}
