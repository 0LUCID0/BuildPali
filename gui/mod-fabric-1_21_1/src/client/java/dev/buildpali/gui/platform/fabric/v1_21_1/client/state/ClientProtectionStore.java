package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostSemanticOverlay;
import net.minecraft.util.math.BlockPos;

/**
 * Client-side cache for the current selection/preview box's protected-block bitset received from
 * {@code protection_preview} S2C packets. Drives {@link GhostSemanticOverlay} so blocked blocks render
 * as gray hatched skip cells (§7 / §9.5).
 */
public final class ClientProtectionStore {

    private static final int MAX_DIM = 48;
    private static final long QUERY_INTERVAL_MS = 250L;

    private static volatile BlockPos origin = BlockPos.ORIGIN;
    private static volatile int sizeX = 0;
    private static volatile int sizeY = 0;
    private static volatile int sizeZ = 0;
    private static volatile byte[] blockedBits = new byte[0];

    private static String lastQueryKey = "";
    private static long lastQueryMs = 0L;

    private ClientProtectionStore() {}

    public static void set(BlockPos boxOrigin, int sx, int sy, int sz, byte[] bits) {
        origin = boxOrigin != null ? boxOrigin : BlockPos.ORIGIN;
        sizeX = Math.max(0, sx);
        sizeY = Math.max(0, sy);
        sizeZ = Math.max(0, sz);
        blockedBits = bits != null ? bits : new byte[0];
        if (blockedBits.length == 0 || sizeX == 0 || sizeY == 0 || sizeZ == 0) {
            GhostSemanticOverlay.setProtectedSkipPredicate(null);
        } else {
            GhostSemanticOverlay.setProtectedSkipPredicate(ClientProtectionStore::isBlocked);
        }
    }

    public static void clear() {
        sizeX = 0;
        sizeY = 0;
        sizeZ = 0;
        blockedBits = new byte[0];
        lastQueryKey = "";
        GhostSemanticOverlay.setProtectedSkipPredicate(null);
    }

    public static boolean isBlocked(BlockPos pos) {
        byte[] bits = blockedBits;
        if (pos == null || bits == null || bits.length == 0) return false;
        BlockPos org = origin;
        int sx = sizeX;
        int sy = sizeY;
        int sz = sizeZ;
        if (sx <= 0 || sy <= 0 || sz <= 0) return false;
        int dx = pos.getX() - org.getX();
        int dy = pos.getY() - org.getY();
        int dz = pos.getZ() - org.getZ();
        if (dx < 0 || dx >= sx || dy < 0 || dy >= sy || dz < 0 || dz >= sz) return false;
        int idx = dx + sx * (dz + sz * dy);
        int byteIdx = idx >>> 3;
        if (byteIdx < 0 || byteIdx >= bits.length) return false;
        return ((bits[byteIdx] >>> (idx & 7)) & 1) != 0;
    }

    public static void maybeQuery(BlockPos p1, BlockPos p2) {
        if (!ClientPermissionStore.isLandProtectionActive() || p1 == null || p2 == null) {
            if (blockedBits.length > 0 || !lastQueryKey.isEmpty()) clear();
            return;
        }
        int minX = Math.min(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ());
        int sx = Math.min(MAX_DIM, Math.abs(p1.getX() - p2.getX()) + 1);
        int sy = Math.min(MAX_DIM, Math.abs(p1.getY() - p2.getY()) + 1);
        int sz = Math.min(MAX_DIM, Math.abs(p1.getZ() - p2.getZ()) + 1);
        String key = minX + "," + minY + "," + minZ + ":" + sx + "," + sy + "," + sz;
        long now = System.currentTimeMillis();
        if (key.equals(lastQueryKey) && (now - lastQueryMs) < QUERY_INTERVAL_MS * 4L) {
            return;
        }
        if ((now - lastQueryMs) < QUERY_INTERVAL_MS) {
            return;
        }
        lastQueryKey = key;
        lastQueryMs = now;
        GuiEditorPackets.queryProtection(new BlockPos(minX, minY, minZ), sx, sy, sz);
    }
}
