package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.text.Text;

/**
 * 블록 스포이드 — 게임 세계에서 블록을 선택해 패턴/마스크에 추가.
 *
 * <p>E키(또는 설정 키)를 누르면 플레이어가 바라보는 블록의 ID를
 * 패턴 팔레트 슬롯에 추가하거나 클립보드에 복사한다.</p>
 */
public final class BlockEyedropper {

    private BlockEyedropper() {}

    /**
     * 현재 바라보는 블록을 스포이드로 선택한다.
     *
     * @param targetSlot 0~8 (패턴 슬롯 인덱스), -1이면 단순 HUD 표시만
     * @return 선택된 블록 ID (null이면 블록 없음)
     */
    public static String eyedrop(int targetSlot) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return null;

        HitResult hit = client.crosshairTarget;
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
            client.player.sendMessage(Text.translatable("gui.eyedrop.no_block"), true);
            return null;
        }

        BlockHitResult blockHit = (BlockHitResult) hit;
        Block block = client.world.getBlockState(blockHit.getBlockPos()).getBlock();
        String blockId = Registries.BLOCK.getId(block).toString();

        EditorState f = EditorState.get();
        f.eyedropBlock = blockId;

        // HUD 피드백
        String shortId = blockId.replace("minecraft:", "");
        if (targetSlot >= 0 && targetSlot <= 8) {
            client.player.sendMessage(
                Text.translatable("gui.eyedrop.selected_slot", shortId, targetSlot + 1), true);
        } else {
            client.player.sendMessage(
                Text.translatable("gui.eyedrop.selected", shortId), true);
        }

        return blockId;
    }

    /**
     * 스포이드 결과를 패턴 명령으로 전송.
     * 예: //fill §blockId (현재 선택 영역에 바로 적용)
     */
    public static void eyedropAndFill() {
        String blockId = eyedrop(-1);
        if (blockId == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        dev.buildpali.gui.integration.GuiEditorPackets.bpCommand("edit set " + blockId);   // there is no edit fill
    }

    /**
     * 스포이드로 선택 후 서버에 명령으로 전달.
     * @param command 템플릿, {block} 자리에 블록 ID가 들어감
     */
    public static void eyedropAndSend(String command) {
        String blockId = eyedrop(-1);
        if (blockId == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        String cmd = command.replace("{block}", blockId);
        dev.buildpali.gui.integration.GuiEditorPackets.bpCommand(cmd.startsWith("bp ") ? cmd.substring(3) : cmd);
    }

    /** 스포이드 모드 토글 */
    public static void toggleMode() {
        EditorState f = EditorState.get();
        f.eyedropperActive = !f.eyedropperActive;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(
                Text.translatable(f.eyedropperActive ? "gui.eyedrop.toggle_on" : "gui.eyedrop.toggle_off"), true);
    }
}
