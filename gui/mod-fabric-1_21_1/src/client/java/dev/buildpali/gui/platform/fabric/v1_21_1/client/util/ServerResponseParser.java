package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VlmCritiqueOverlayRenderer;

/**
 * BuildPali 서버 응답 메시지 파싱.
 *
 * <h3>파싱 대상 메시지 예시</h3>
 * <pre>
 *   "Set 1024 blocks in 0.12s"
 *   "Replaced 512 stone with granite"
 *   "Selection: (100, 64, 200) → (116, 72, 216) [1024 blocks]"
 *   "Undo: fill stone (1024 blocks)"
 *   "Redo available"
 *   "Brush applied (128 blocks)"
 * </pre>
 *
 * <p>파싱 결과는 {@link EditorState}에 반영되어 HUD, 히스토리, 토스트 등에 표시된다.</p>
 */
public final class ServerResponseParser {

    // ── 정규식 패턴 ──────────────────────────────────────

    private static final Pattern COLOR_CODE_PATTERN = Pattern.compile("§[0-9a-fklmnorA-FK-NOR]");

    /** "Set N blocks in X.Xs" / "Changed N blocks" */
    private static final Pattern BLOCKS_CHANGED = Pattern.compile(
        "(?:Set|Changed|Filled|Replaced|Applied)\\s+(\\d[\\d,]*)\\s+blocks?(?:\\s+in\\s+([\\d.]+)s)?",
        Pattern.CASE_INSENSITIVE);

    /** "Selection: (x, y, z) → (x, y, z) [N blocks]" */
    private static final Pattern SELECTION_INFO = Pattern.compile(
        "Selection.*?\\(([-\\d]+),\\s*([-\\d]+),\\s*([-\\d]+)\\).*?\\(([-\\d]+),\\s*([-\\d]+),\\s*([-\\d]+)\\).*?(\\d[\\d,]*)\\s+blocks?",
        Pattern.CASE_INSENSITIVE);

    /** "Pos1: (x, y, z)" */
    private static final Pattern POS1 = Pattern.compile(
        "Pos1.*?\\(([-\\d]+),\\s*([-\\d]+),\\s*([-\\d]+)\\)",
        Pattern.CASE_INSENSITIVE);

    /** "Pos2: (x, y, z)" */
    private static final Pattern POS2 = Pattern.compile(
        "Pos2.*?\\(([-\\d]+),\\s*([-\\d]+),\\s*([-\\d]+)\\)",
        Pattern.CASE_INSENSITIVE);

    /** Undo / Redo 응답 */
    private static final Pattern UNDO_REDO = Pattern.compile(
        "(Undo|Redo)(?:ne)?[:\\s]+(.+?)(?:\\s+\\(([\\d,]+)\\s+blocks?\\))?$",
        Pattern.CASE_INSENSITIVE);

    /** "/bp system gui open <screenId>" 응답 */
    private static final Pattern GUI_OPEN = Pattern.compile(
        "(?:Opening GUI|GUI 열기):\\s*([a-z0-9_.-]+)",
        Pattern.CASE_INSENSITIVE);

    /** "/bp" 명령 결과 ([BP] / [BuildPali] 전용) */
    private static final Pattern BP_RESULT = Pattern.compile(
        "\\[(?:BP|BuildPali)]\\s+(.+)",
        Pattern.CASE_INSENSITIVE);

    /** VLM 및 물리적 구조 결함 좌표 파싱 (AR 오버레이용, 영문/국문 키워드 및 괄호/대괄호 좌표 지원) */
    private static final Pattern STRUCTURAL_FLAW = Pattern.compile(
        "(?:cantilever|overhang|flaw|floating|instability|unsupported|캔틸레버|돌출|결함|부유|불안정|붕괴).*?[\\(\\[]([-\\d]+),\\s*([-\\d]+),\\s*([-\\d]+)[\\)\\]]",
        Pattern.CASE_INSENSITIVE);

    private ServerResponseParser() {}

    /**
     * Fabric 메시지 이벤트에 등록한다.
     * Game message 이벤트는 API 버전에 따라 try-catch로 안전하게 등록.
     */
    public static void register() {
        // 채팅 메시지
        try {
            ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, ts) -> {
                String senderName = (sender != null) ? sender.getName() : null;
                try {
                    OmniChatManager.getInstance().onReceivePlayerChat(message.getString(), senderName);
                } catch (Exception ignored) {}
                parseEditorStats(message.getString());
                return true;
            });
        } catch (Exception ignored) {}

        // 시스템 메시지 (ALLOW_GAME — Fabric API 버전별로 존재 여부 다름)
        try {
            ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
                parseMessage(message.getString(), !overlay, overlay);
                return true;
            });
        } catch (Exception ignored) {}
    }

    /** InGameHudMixin / ActionBar 등에서 직접 호출 */
    public static void parseOverlayMessage(String raw) {
        parseMessage(raw, false, true);
    }

    // ── 파싱 로직 ─────────────────────────────────────────

    static void parseMessage(String raw) {
        parseMessage(raw, false, false);
    }

    static void parseMessage(String raw, boolean isGameMessage) {
        parseMessage(raw, isGameMessage, false);
    }

    static void parseMessage(String raw, boolean isGameMessage, boolean isOverlay) {
        if (raw == null || raw.isBlank()) return;
        if (!isOverlay) {
            try {
                OmniChatManager.getInstance().onReceiveGameMessage(raw, isGameMessage);
            } catch (Exception ignored) {}
        }
        parseEditorStats(raw, isOverlay);
    }

    private static void parseEditorStats(String raw) {
        parseEditorStats(raw, false);
    }

    private static void parseEditorStats(String raw, boolean isOverlay) {
        if (raw == null || raw.isBlank()) return;
        // 색상 코드 제거
        String text = COLOR_CODE_PATTERN.matcher(raw).replaceAll("").trim();

        EditorState f = EditorState.get();

        // 0. VLM 비평 및 구조적 결함 좌표 AR 오버레이 마커 등록
        Matcher sfm = STRUCTURAL_FLAW.matcher(text);
        while (sfm.find()) {
            try {
                int fx = Integer.parseInt(sfm.group(1));
                int fy = Integer.parseInt(sfm.group(2));
                int fz = Integer.parseInt(sfm.group(3));
                VlmCritiqueOverlayRenderer.addBlockFlaw(
                    fx, fy, fz, text, 8
                );
            } catch (Exception ignored) {}
        }

        // 1. 블록 수 변경 결과
        Matcher m = BLOCKS_CHANGED.matcher(text);
        if (m.find()) {
            int count = Integer.parseInt(m.group(1).replace(",", ""));   // counts come grouped: 1,000,000
            String time = m.group(2) != null ? m.group(2) + "s" : "?";
            String msg = GuiText.tr("gui.server_parser.blocks_changed", count, time).getString();
            f.addHistory(msg, count);
            f.showToast(msg, false);
            f.completeJob(); // 작업 큐 다음으로
            return;
        }

        // 2. 선택 영역 정보
        m = SELECTION_INFO.matcher(text);
        if (m.find()) {
            int x1 = Integer.parseInt(m.group(1)), y1 = Integer.parseInt(m.group(2)), z1 = Integer.parseInt(m.group(3));
            int x2 = Integer.parseInt(m.group(4)), y2 = Integer.parseInt(m.group(5)), z2 = Integer.parseInt(m.group(6));
            int blocks = Integer.parseInt(m.group(7).replace(",", ""));
            f.updatePos1(new BlockPos(x1, y1, z1));
            f.updatePos2(new BlockPos(x2, y2, z2));
            f.selectionSize = (Math.abs(x2-x1)+1) + " × " + (Math.abs(y2-y1)+1) + " × " + (Math.abs(z2-z1)+1)
                + " (" + GuiText.tr("gui.server_parser.blocks_count", blocks).getString() + ")";
            f.hasSelection = true;
            return;
        }

        // 3. Pos1
        m = POS1.matcher(text);
        if (m.find()) {
            f.updatePos1(new BlockPos(
                Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))));
            return;
        }

        // 4. Pos2
        m = POS2.matcher(text);
        if (m.find()) {
            f.updatePos2(new BlockPos(
                Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3))));
            return;
        }

        // 5. Undo / Redo
        m = UNDO_REDO.matcher(text);
        if (m.find()) {
            boolean isUndo = "undo".equalsIgnoreCase(m.group(1));
            String desc = m.group(2).trim();
            f.showToast((isUndo ? Text.translatable("gui.server_parser.undo_prefix").getString() : Text.translatable("gui.server_parser.redo_prefix").getString()) + desc, false);
            AiStructureGhostPreview.clear();
            return;
        }

        // 6. BuildPali GUI 열기 응답 (/bp system gui [open <screen>])
        Matcher gm = GUI_OPEN.matcher(text);
        if (gm.find()) {
            String targetScreen = gm.group(1).trim().toLowerCase(java.util.Locale.ROOT);
            net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc != null) {
                mc.execute(() -> {
                    if (!dev.buildpali.gui.GuiManager.canOpenOnCurrentServer(mc)) return;
                    if (!(mc.currentScreen instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen)) {
                        dev.buildpali.gui.GuiManager.getInstance().openMainGui();
                    }
                    if (!"editor".equals(targetScreen) && !targetScreen.isBlank()
                        && mc.currentScreen instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen scr) {
                        scr.openScreen(targetScreen);
                    }
                });
            }
            return;
        }

        // 7. BuildPali 전용 응답
        m = BP_RESULT.matcher(text);
        if (m.find()) {
            String content = m.group(1).trim();
            f.showToast(content, false);
            if (!isOverlay && !AiSessionManager.getInstance().isStructuredProtocolActive()
                    && (content.startsWith("[AI]") || content.startsWith("AI") || content.startsWith("ai"))) {
                AiSessionManager.getInstance().appendServerResponse(content);
            }
            return;
        }

        // 7. [AI] 직렬 응답 (구조화 S2C 프로토콜 비활성 + 액션바 오버레이가 아닌 경우에만 레거시 파싱)
        if (!isOverlay && !AiSessionManager.getInstance().isStructuredProtocolActive()
                && (text.startsWith("[AI]") || text.startsWith("§6[AI]") || text.startsWith("§e[AI]") || text.startsWith("§b[AI]"))) {
            AiSessionManager.getInstance().appendServerResponse(text);
        }
    }
}


