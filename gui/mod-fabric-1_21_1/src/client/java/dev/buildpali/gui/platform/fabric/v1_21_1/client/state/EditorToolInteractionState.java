package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import java.util.Locale;
import net.minecraft.text.Text;

/**
 * Manages viewport interaction states: mirror/symmetry, eyedropper, toasts, clipboard preview, and drag painting.
 */
public class EditorToolInteractionState extends EditorSelectionState {

    // ── 미러 모드 ───────────────────────────────────────
    public boolean mirrorX = false;
    public boolean mirrorY = false;
    public boolean mirrorZ = false;
    public boolean previewEnabled = true;
    public boolean autoSave = true;
    public int speedTenths = 10;

    /** Rotational symmetry about the origin's vertical axis: 1 (off), 2 or 4 copies. */
    public int symmetryRotation = 1;

    public boolean anyMirror() { return mirrorX || mirrorY || mirrorZ || symmetryRotation > 1; }

    public String mirrorSummary() {
        StringBuilder sb = new StringBuilder();
        if (mirrorX) sb.append("X ");
        if (mirrorY) sb.append("Y ");
        if (mirrorZ) sb.append("Z ");
        if (symmetryRotation > 1) sb.append("R").append(symmetryRotation);
        return sb.toString().trim();
    }

    public void toggleMirrorX() { mirrorX = !mirrorX; }
    public void toggleMirrorY() { mirrorY = !mirrorY; }
    public void toggleMirrorZ() { mirrorZ = !mirrorZ; }

    // ── 스포이드 ────────────────────────────────────────
    public boolean eyedropperActive = false;

    // ── 라디얼 메뉴 ─────────────────────────────────────
    public boolean radialOpen = false;

    // ── 토스트 알림 ─────────────────────────────────────
    public String  toastMessage   = "";
    public long    toastExpireMs  = 0;
    public boolean toastIsError   = false;

    public void showToast(String msg, boolean error) {
        toastMessage  = msg == null ? "" : msg;
        toastExpireMs = System.currentTimeMillis() + 2500;
        toastIsError  = error;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.currentScreen != null && !toastMessage.isBlank()) {
            ToastNotificationManager.getInstance().showToast(
                    toastMessage,
                    error ? ToastNotificationManager.ToastType.ERROR : ToastNotificationManager.ToastType.INFO,
                    2500L
            );
        }
    }

    public boolean toastActive() {
        return !toastMessage.isEmpty() && System.currentTimeMillis() < toastExpireMs;
    }

    // ── 뷰포트 드래그 페인트 (AXIOM 스타일: 도구 arm 후 좌드래그로 연속 적용) ──
    /** 마지막으로 드래그 적용한 블록(BlockPos.asLong). 없으면 hasDragPaintPos=false. */
    public long    dragPaintLastPos  = 0L;
    public boolean hasDragPaintPos   = false;
    public long    dragPaintLastMs   = 0L;
    /** 연속 적용 최소 간격(ms) — 명령 스팸/서버 rate limit 방지. */
    public long    dragPaintMinIntervalMs = 110L;
    /** 드래그 스트로크 진행 중 (stroke_begin 패킷을 보냈고 stroke_end 는 아직 안 보냄). */
    public boolean strokePaintActive = false;
    /** A new target came sooner than the interval allows and nothing was applied there yet. */
    public boolean dragPaintOwed = false;
    /** The box select tool's corner held down: its box follows the cursor only until the button is let go. */
    public boolean boxDragging = false;

    /** 드래그 스트로크 시작/종료 시 호출 — 다음 적용이 즉시 일어나도록 상태 리셋. */
    public void resetDragPaint() {
        hasDragPaintPos = false;
        dragPaintOwed = false;
        dragPaintLastMs = 0L;
    }

    /**
     * 이 틱에 드래그 페인트를 적용해도 되는지 판정 후, 허용되면 내부 상태를 갱신한다.
     * 타겟 블록이 바뀌었고(또는 첫 적용) 최소 간격이 지났을 때만 true.
     */
    public boolean tryConsumeDragPaint(long packedPos) {
        long now = System.currentTimeMillis();
        boolean posChanged = !hasDragPaintPos || packedPos != dragPaintLastPos;
        boolean intervalOk = (now - dragPaintLastMs) >= dragPaintMinIntervalMs;
        dragPaintOwed = posChanged && !intervalOk;
        if (!posChanged || !intervalOk) return false;
        dragPaintLastPos = packedPos;
        hasDragPaintPos  = true;
        dragPaintLastMs  = now;
        return true;
    }

    // ── Ruler ───────────────────────────────────────────
    public BlockPos rulerA, rulerB;

    /** "dx 3  dy 0  dz 4  = 5.0 blocks" for the ruler's two ends (inclusive block counts too). */
    public String rulerReadout() {
        if (rulerA == null || rulerB == null) return "";
        return rulerReadout(rulerA, rulerB);
    }

    /** "dx dy dz = length blocks (w×h×d)" from {@code a} to {@code b}. */
    public static String rulerReadout(BlockPos a, BlockPos b) {
        int dx = Math.abs(b.getX() - a.getX());
        int dy = Math.abs(b.getY() - a.getY());
        int dz = Math.abs(b.getZ() - a.getZ());
        double len = Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz);
        return Text.translatable("gui.tool_state.ruler_readout", dx, dy, dz,
            String.format(Locale.ROOT, "%.1f", len), dx + 1, dy + 1, dz + 1).getString();
    }

    // ── 클립보드 붙여넣기 프리뷰 ──────────────────────────
    public boolean clipboardPreviewActive = false;
    /** 3-state entity carry filter for clipboard and selection edits: "off", "decor", or "all". */
    public String entityMode = "off";

    public String effectiveEntityMode() {
        return ("decor".equals(entityMode) || "all".equals(entityMode)) ? entityMode : "off";
    }

    /** True when clipboard/selection operations should carry entities ("decor" or "all"). */
    public boolean includesEntities() {
        return !"off".equals(effectiveEntityMode());
    }

    public void setEntityMode(String mode) {
        this.entityMode = ("decor".equals(mode) || "all".equals(mode)) ? mode : "off";
    }

    /** Toggles entity inclusion without creating a second independent boolean source of truth. */
    public void setIncludeEntities(boolean include) {
        if (!include) {
            this.entityMode = "off";
        } else if ("off".equals(effectiveEntityMode())) {
            this.entityMode = "all";
        }
    }
    /** Mirrors the server's per-player physics setting (default off, Axiom-style). */
    public boolean physicsEnabled = false;
    public int clipboardW = 0, clipboardH = 0, clipboardD = 0;
    public boolean stampRandomRotate = false;
    public boolean stampRandomFlip = false;

    public void setClipboard(int w, int h, int d) {
        clipboardW = w; clipboardH = h; clipboardD = d;
        clipboardPreviewActive = (w > 0 && h > 0 && d > 0);
    }

    public void clearClipboard() {
        clipboardPreviewActive = false;
        clipboardW = clipboardH = clipboardD = 0;
    }
}
