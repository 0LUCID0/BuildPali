package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.logic.network.ProtectionPreviewLimit;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostSemanticOverlay;
import net.minecraft.util.math.BlockPos;

/**
 * Client-side cache for the current selection/preview box's protected-block bitset received from
 * {@code protection_preview} S2C packets. Drives {@link GhostSemanticOverlay} so blocked blocks render
 * as gray hatched skip cells (§7 / §9.5), and tells when a part of the selection has no answer: that part is not free.
 */
public final class ClientProtectionStore {

    /** The look at a box, which the server answers with {@link #set}. */
    interface Asker {
        void ask(BlockPos origin, int sizeX, int sizeY, int sizeZ);
    }

    static Asker asker = GuiEditorPackets::queryProtection;

    private static volatile BlockPos origin = BlockPos.ORIGIN;
    private static volatile int sizeX = 0;
    private static volatile int sizeY = 0;
    private static volatile int sizeZ = 0;
    private static volatile byte[] blockedBits = new byte[0];

    private static String lastQueryKey = "";
    static long lastQueryMs = 0L;
    /** The box of the last answer, as {@link #key} writes it. */
    private static volatile String answeredKey = "";

    private ClientProtectionStore() {}

    public static void set(BlockPos boxOrigin, int sx, int sy, int sz, byte[] bits) {
        origin = boxOrigin != null ? boxOrigin : BlockPos.ORIGIN;
        sizeX = Math.max(0, sx);
        sizeY = Math.max(0, sy);
        sizeZ = Math.max(0, sz);
        blockedBits = bits != null ? bits : new byte[0];
        answeredKey = key(origin, sizeX, sizeY, sizeZ);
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
        answeredKey = "";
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

    private static String key(BlockPos min, int sx, int sy, int sz) {
        return min.getX() + "," + min.getY() + "," + min.getZ() + ":" + sx + "," + sy + "," + sz;
    }

    /**
     * Whether a part of the box between {@code p1} and {@code p2} has no answer: it is asked at this moment, the server
     * dropped the question, or the box is larger than one look. Nothing may call that part free.
     */
    public static boolean unchecked(BlockPos p1, BlockPos p2) {
        if (!ClientPermissionStore.isLandProtectionActive() || p1 == null || p2 == null) return false;
        BlockPos min = BlockPos.min(p1, p2), max = BlockPos.max(p1, p2), from = origin;
        return answeredKey.isEmpty() || min.getX() < from.getX() || min.getY() < from.getY() || min.getZ() < from.getZ()
            || max.getX() >= from.getX() + sizeX || max.getY() >= from.getY() + sizeY || max.getZ() >= from.getZ() + sizeZ;
    }

    public static void maybeQuery(BlockPos p1, BlockPos p2) {
        maybeQuery(p1, p2, System.currentTimeMillis());
    }

    static void maybeQuery(BlockPos p1, BlockPos p2, long now) {
        if (!ClientPermissionStore.isLandProtectionActive() || p1 == null || p2 == null) {
            if (!answeredKey.isEmpty() || !lastQueryKey.isEmpty()) clear();
            return;
        }
        BlockPos min = BlockPos.min(p1, p2), max = BlockPos.max(p1, p2);
        int sx = ProtectionPreviewLimit.side(max.getX() - min.getX() + 1);
        int sy = ProtectionPreviewLimit.side(max.getY() - min.getY() + 1);
        int sz = ProtectionPreviewLimit.side(max.getZ() - min.getZ() + 1);
        String key = key(min, sx, sy, sz);
        // the same box again now and then, as claims change; at once when the question went unanswered
        boolean known = key.equals(lastQueryKey) && key.equals(answeredKey);
        if (now - lastQueryMs < ProtectionPreviewLimit.INTERVAL_MS * (known ? 4L : 1L)) return;
        lastQueryKey = key;
        lastQueryMs = now;
        asker.ask(min, sx, sy, sz);
    }
}
