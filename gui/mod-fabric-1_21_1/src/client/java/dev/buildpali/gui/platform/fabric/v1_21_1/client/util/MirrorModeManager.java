package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import dev.buildpali.gui.integration.CommandBuilder;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.integration.CommandBuilder;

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

    /**
     * 미러 명령 전송: 현재 미러 설정에 따라 flip 명령을 전송한다.
     *
     * <p>예: mirrorX=true → "edit flip x" 추가 전송</p>
     */
    public static void applyMirrorFill(String block) {
        EditorState f = EditorState.get();
        if (!f.anyMirror()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        // 원래 fill은 이미 호출됨. 미러 축에 대해 반전 fill 추가.
        if (f.mirrorX) {
            send(client, "clip copy");
            send(client, "edit flip x");
            send(client, "edit fill " + block);
            send(client, "edit flip x");    // 복원
        }
        if (f.mirrorZ) {
            send(client, "clip copy");
            send(client, "edit flip z");
            send(client, "edit fill " + block);
            send(client, "edit flip z");
        }
        if (f.mirrorY) {
            send(client, "clip copy");
            send(client, "edit flip y");
            send(client, "edit fill " + block);
            send(client, "edit flip y");
        }
    }

    private static void send(MinecraftClient client, String cmd) {
        try {
            client.player.networkHandler.sendChatCommand(
                    cmd.startsWith("bp ") ? cmd : "bp " + cmd);
        } catch (Exception ignored) {}
    }

    // ── 상태 전환 편의 메서드 ──────────────────────────

    public static void toggleX() {
        EditorState.get().toggleMirrorX();
        notifyPlayer(net.minecraft.text.Text.translatable(EditorState.get().mirrorX ? "gui.mirror.x_on" : "gui.mirror.x_off"));
    }

    public static void toggleY() {
        EditorState.get().toggleMirrorY();
        notifyPlayer(net.minecraft.text.Text.translatable(EditorState.get().mirrorY ? "gui.mirror.y_on" : "gui.mirror.y_off"));
    }

    public static void toggleZ() {
        EditorState.get().toggleMirrorZ();
        notifyPlayer(net.minecraft.text.Text.translatable(EditorState.get().mirrorZ ? "gui.mirror.z_on" : "gui.mirror.z_off"));
    }

    public static void clearAll() {
        EditorState f = EditorState.get();
        f.mirrorX = f.mirrorY = f.mirrorZ = false;
        notifyPlayer(net.minecraft.text.Text.translatable("gui.mirror.all_off"));
    }

    private static void notifyPlayer(net.minecraft.text.Text text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(text, true);
    }
}




