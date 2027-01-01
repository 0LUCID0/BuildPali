package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A selection the server has not answered for is never taken for free land, and is asked for again soon. */
class ClientProtectionStoreTest {

    private static final BlockPos A = new BlockPos(0, 60, 0), B = new BlockPos(9, 69, 9);

    private final List<String> asked = new ArrayList<>();
    private ClientProtectionStore.Asker was;
    private ClientPermissionStore.Snapshot permissions;

    @BeforeEach
    void protectedServer() {
        was = ClientProtectionStore.asker;
        permissions = ClientPermissionStore.snapshot();
        ClientProtectionStore.clear();
        ClientProtectionStore.lastQueryMs = 0L;
        ClientPermissionStore.set(Map.of(), true, false);
        ClientProtectionStore.asker = (origin, x, y, z) -> asked.add(x + "x" + y + "x" + z);
    }

    @AfterEach
    void restore() {
        ClientProtectionStore.asker = was;
        ClientProtectionStore.clear();
        ClientPermissionStore.restore(permissions);
    }

    @Test
    void unansweredIsSaidAndAskedAgainSoon() {
        long now = 1_000_000L;
        ClientProtectionStore.maybeQuery(A, B, now);
        assertEquals(List.of("10x10x10"), asked);
        assertTrue(ClientProtectionStore.unchecked(A, B));
        ClientProtectionStore.maybeQuery(A, B, now + 250);   // the server dropped the first
        assertEquals(2, asked.size());

        ClientProtectionStore.set(A, 10, 10, 10, new byte[0]);
        assertFalse(ClientProtectionStore.unchecked(A, B));
        ClientProtectionStore.maybeQuery(A, B, now + 500);   // known: once a second is enough
        assertEquals(2, asked.size());
        ClientProtectionStore.maybeQuery(A, B, now + 1250);
        assertEquals(3, asked.size());
    }

    @Test
    void anAnswerForThePlaceBeforeIsNone() {
        ClientProtectionStore.set(A, 10, 10, 10, new byte[0]);
        assertTrue(ClientProtectionStore.unchecked(A.east(), B.east()));
        assertFalse(ClientProtectionStore.unchecked(A.up(), B.down()));
    }

    @Test
    void whatIsBeyondOneLookStaysUnchecked() {
        long now = 2_000_000L;
        BlockPos far = A.add(63, 0, 0);
        ClientProtectionStore.maybeQuery(far, A, now);
        assertEquals(List.of("48x1x1"), asked);
        ClientProtectionStore.set(A, 48, 1, 1, new byte[0]);
        assertTrue(ClientProtectionStore.unchecked(A, far));
        ClientProtectionStore.maybeQuery(far, A, now + 300);   // the same look would say no more
        assertEquals(1, asked.size());
    }

    @Test
    void withoutLandProtectionNothingIsSaid() {
        ClientPermissionStore.set(Map.of(), false, false);
        assertFalse(ClientProtectionStore.unchecked(A, B));
        ClientProtectionStore.maybeQuery(A, B, 3_000_000L);
        assertEquals(List.of(), asked);
    }
}
