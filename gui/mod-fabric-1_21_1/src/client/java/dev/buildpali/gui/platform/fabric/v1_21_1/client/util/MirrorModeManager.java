package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.Text;import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.integration.GuiEditorPackets;

/**
 * X/Y/Z 미러(대칭) 빌딩 모드 관리자.
 *
 * <p>미러 모드가 활성화된 경우, 명령 실행 시 대칭 축에 해당하는
 * 추가 명령을 자동으로 전송한다.</p>
 *
 * <h3>동작 방식</h3>
 * <pre>
 *   mirrorX 켜짐 + //fill stone 실행
 *   → 원래 영역에 fill
 *   → 선택 영역을 X축 대칭으로 flip 후 fill
 *   → 선택 영역 원복
 * </pre>
 *
 * <p>현재는 서버 명령 기반으로 구현되며,
 * {@code /bp edit flip x}, {@code /bp edit flip z} 등을 활용한다.</p>
 */
public final class MirrorModeManager {

    private MirrorModeManager() {}

    /** Where the mirror planes cross: set when symmetry turns on, kept while any axis stays on. */
    private static BlockPos origin;

    /**
     * Tells the server the mirror axes and origin. It repeats every brush dab and shape
     * placement mirrored across them (Axiom's symmetry). Turning the first axis on puts the
     * origin at the selection's centre, or at the player without a selection.
     */
    public static void sync() {
        EditorState f = EditorState.get();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.getNetworkHandler() == null) return;
        if (!f.anyMirror()) origin = null;
        else if (origin == null) origin = defaultOrigin(f, client);
        GuiEditorPackets.symmetry(f.mirrorX, f.mirrorY, f.mirrorZ, f.symmetryRotation, origin);
    }

    /** Moves the mirror planes to cross at {@code pos} (turns nothing on). */
    public static void setOrigin(BlockPos pos) {
        origin = pos;
        if (EditorState.get().anyMirror()) sync();
    }

    public static BlockPos origin() {
        return origin;
    }

    private static BlockPos defaultOrigin(EditorState f, MinecraftClient client) {
        if (f.selectionPos1 != null && f.selectionPos2 != null) {
            return new BlockPos((f.selectionPos1.getX() + f.selectionPos2.getX()) / 2,
                (f.selectionPos1.getY() + f.selectionPos2.getY()) / 2,
                (f.selectionPos1.getZ() + f.selectionPos2.getZ()) / 2);
        }
        return client.player.getBlockPos();
    }

    // ── 상태 전환 편의 메서드 ──────────────────────────

    public static void toggleX() {
        EditorState.get().toggleMirrorX();
        sync();
        notifyPlayer(Text.translatable(EditorState.get().mirrorX ? "gui.mirror.x_on" : "gui.mirror.x_off"));
    }

    public static void toggleY() {
        EditorState.get().toggleMirrorY();
        sync();
        notifyPlayer(Text.translatable(EditorState.get().mirrorY ? "gui.mirror.y_on" : "gui.mirror.y_off"));
    }

    public static void toggleZ() {
        EditorState.get().toggleMirrorZ();
        sync();
        notifyPlayer(Text.translatable(EditorState.get().mirrorZ ? "gui.mirror.z_on" : "gui.mirror.z_off"));
    }

    /** Rotational symmetry: off → 2 → 4 → off. */
    public static void cycleRotation() {
        EditorState f = EditorState.get();
        f.symmetryRotation = f.symmetryRotation == 1 ? 2 : f.symmetryRotation == 2 ? 4 : 1;
        sync();
        notifyPlayer(Text.translatable("gui.mirror.rotation", f.symmetryRotation == 1 ? "-" : "×" + f.symmetryRotation));
    }

    public static void clearAll() {
        EditorState f = EditorState.get();
        f.mirrorX = f.mirrorY = f.mirrorZ = false;
        f.symmetryRotation = 1;
        sync();
        notifyPlayer(Text.translatable("gui.mirror.all_off"));
    }

    private static void notifyPlayer(Text text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(text, true);
    }
}




