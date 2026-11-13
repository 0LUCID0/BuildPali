package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.Axis;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.modal.DecisionModalScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import java.util.function.IntConsumer;

/**
 * 선택 박스 이동 시 충돌 검사 및 겹침 확인 모달을 관리하는 헬퍼.
 */
public final class SelectionGrabCollisionHandler {

    private static final int MAX_COLLISION_SCAN_BLOCKS = 120000;
    private static boolean overlapModalOpen = false;
    private static int pendingShiftAmount = 0;

    private SelectionGrabCollisionHandler() {}

    public static boolean isOverlapModalOpen() {
        return overlapModalOpen;
    }

    public static void reset() {
        overlapModalOpen = false;
        pendingShiftAmount = 0;
    }

    public static CollisionCheckResult checkCollisionForShift(SelectionObject3D objectPreview, Axis grabbedAxis, int amount) {
        if (objectPreview == null || grabbedAxis == Axis.NONE || amount == 0) {
            return CollisionCheckResult.none();
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client != null ? client.world : null;
        if (world == null) {
            return CollisionCheckResult.none();
        }

        BlockPos srcPos1 = objectPreview.previewPos1();
        BlockPos srcPos2 = objectPreview.previewPos2();
        int dx = grabbedAxis == Axis.X ? amount : 0;
        int dy = grabbedAxis == Axis.Y ? amount : 0;
        int dz = grabbedAxis == Axis.Z ? amount : 0;
        BlockPos dstPos1 = srcPos1.add(dx, dy, dz);
        BlockPos dstPos2 = srcPos2.add(dx, dy, dz);

        int minX = Math.min(dstPos1.getX(), dstPos2.getX());
        int maxX = Math.max(dstPos1.getX(), dstPos2.getX());
        int minY = Math.min(dstPos1.getY(), dstPos2.getY());
        int maxY = Math.max(dstPos1.getY(), dstPos2.getY());
        int minZ = Math.min(dstPos1.getZ(), dstPos2.getZ());
        int maxZ = Math.max(dstPos1.getZ(), dstPos2.getZ());

        long volume = ((long) (maxX - minX + 1)) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_COLLISION_SCAN_BLOCKS) {
            return CollisionCheckResult.skipped();
        }

        int srcMinX = Math.min(srcPos1.getX(), srcPos2.getX());
        int srcMaxX = Math.max(srcPos1.getX(), srcPos2.getX());
        int srcMinY = Math.min(srcPos1.getY(), srcPos2.getY());
        int srcMaxY = Math.max(srcPos1.getY(), srcPos2.getY());
        int srcMinZ = Math.min(srcPos1.getZ(), srcPos2.getZ());
        int srcMaxZ = Math.max(srcPos1.getZ(), srcPos2.getZ());

        int collisions = 0;
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (x >= srcMinX && x <= srcMaxX
                            && y >= srcMinY && y <= srcMaxY
                            && z >= srcMinZ && z <= srcMaxZ) {
                        continue;
                    }
                    mutable.set(x, y, z);
                    if (!world.getBlockState(mutable).isAir()) {
                        collisions++;
                    }
                }
            }
        }
        return new CollisionCheckResult(collisions, false);
    }

    public static void openOverlapModal(int amount, CollisionCheckResult result, IntConsumer onAllow) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || overlapModalOpen || client.currentScreen != null) {
            return;
        }

        overlapModalOpen = true;
        pendingShiftAmount = amount;
        String line1 = result.skippedCheck()
                ? Text.translatable("gui.grab.modal.skipped").getString()
                : Text.translatable("gui.grab.modal.collision", result.collisionCount()).getString();
        final DecisionModalScreen[] ref = new DecisionModalScreen[1];
        DecisionModalScreen screen = new DecisionModalScreen(
                Text.translatable("gui.grab.modal.title").getString(),
                Text.translatable("gui.grab.modal.header").getString(),
                line1,
                Text.translatable("gui.grab.modal.warning").getString(),
                Text.translatable("gui.grab.modal.remember").getString(),
                Text.translatable("gui.grab.modal.allow").getString(),
                Text.translatable("gui.grab.modal.cancel").getString(),
                0xFFEFB06B,
                () -> {
                    if (ref[0] != null && ref[0].rememberChoice()) {
                        SelectionOverlapPolicyManager.persist(EditorState.OverlapResolutionPolicy.ALWAYS_ALLOW);
                    }
                    int shift = pendingShiftAmount;
                    overlapModalOpen = false;
                    pendingShiftAmount = 0;
                    onAllow.accept(shift);
                },
                () -> {
                    if (ref[0] != null && ref[0].rememberChoice()) {
                        SelectionOverlapPolicyManager.persist(EditorState.OverlapResolutionPolicy.ALWAYS_CANCEL);
                    }
                    overlapModalOpen = false;
                    pendingShiftAmount = 0;
                }
        );
        ref[0] = screen;
        client.setScreen(screen);
    }

    public record CollisionCheckResult(int collisionCount, boolean skippedCheck) {
        public static CollisionCheckResult none() {
            return new CollisionCheckResult(0, false);
        }

        public static CollisionCheckResult skipped() {
            return new CollisionCheckResult(0, true);
        }

        public boolean hasCollision() {
            return skippedCheck || collisionCount > 0;
        }
    }
}
