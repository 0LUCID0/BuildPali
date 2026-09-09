package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.WorldEditorSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.AiSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.ClipboardSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.HistorySectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.IoSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.ObjectSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.SelectionSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.SettingsSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.ShapeSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.section.TerrainSectionRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.renderer.ui.PanelUiToolkit;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
/**
 * 월드 에디터 도킹 패널 렌더러 파사드 (SOLID 리팩터링).
 *
 * <p>SRP — 정적 API 노출 + 섹션 렌더러 위임만 담당.
 * DIP — 상위 계층(DockablePanel)이 인터페이스 뒤 구현체에 의존.
 * OCP — 새 섹션 추가 시 구현체와 파사드 필드 하나만 추가.</p>
 *
 * <p>원본은 2444줄이었고 데드 코드 7개 섹션과 halfW 중복 선언 컴파일 에러를
 * 포함했다. 리팩터링으로 데드 코드는 legacy/로 이동해 보존, 컴파일 에러는 수정.
 * DockablePanel API는 100% 하위 호환.</p>
 */
public final class WorldEditorPanelRenderer {
    private WorldEditorPanelRenderer() {}
    // ══════════════ 레이아웃 상수 (DockablePanel이 참조) ══════════════
    public static final int PAD     = PanelUiToolkit.PAD;
    public static final int BTN_H   = PanelUiToolkit.BTN_H;
    public static final int ROW_GAP = PanelUiToolkit.ROW_GAP;
    public static final int SEC_H   = PanelUiToolkit.SEC_H;
    public static final int SEC_PAD = PanelUiToolkit.SEC_PAD;
    public static final int LABEL_H = PanelUiToolkit.LABEL_H;
    // ══════════════ 콘텐츠 높이 상수 (스크롤 계산용) ══════════════
    public static final int SHAPE_CONTENT_H     = ShapeSectionRenderer.CONTENT_H;
    public static final int SELECTION_CONTENT_H = SelectionSectionRenderer.CONTENT_H;
    public static final int CLIPBOARD_CONTENT_H = ClipboardSectionRenderer.CONTENT_H;
    public static final int HISTORY_CONTENT_H   = HistorySectionRenderer.CONTENT_H;
    public static final int TERRAIN_CONTENT_H   = TerrainSectionRenderer.CONTENT_H;
    public static final int IO_CONTENT_H        = IoSectionRenderer.CONTENT_H;
    public static final int AI_CONTENT_H        = AiSectionRenderer.CONTENT_H;
    public static final int SETTINGS_CONTENT_H  = SettingsSectionRenderer.CONTENT_H;
    public static final int OBJECT_CONTENT_H    = ObjectSectionRenderer.CONTENT_H;
    // ══════════════ 섹션 렌더러 싱글턴 ══════════════
    private static final WorldEditorSectionRenderer SHAPE     = new ShapeSectionRenderer();
    private static final WorldEditorSectionRenderer SELECTION = new SelectionSectionRenderer();
    private static final WorldEditorSectionRenderer CLIPBOARD = new ClipboardSectionRenderer();
    private static final WorldEditorSectionRenderer HISTORY   = new HistorySectionRenderer();
    private static final WorldEditorSectionRenderer TERRAIN   = new TerrainSectionRenderer();
    private static final WorldEditorSectionRenderer IO        = new IoSectionRenderer();
    private static final WorldEditorSectionRenderer AI        = new AiSectionRenderer();
    private static final WorldEditorSectionRenderer SETTINGS  = new SettingsSectionRenderer();
    private static final WorldEditorSectionRenderer OBJECT    = new ObjectSectionRenderer();
    // ══════════════ 위임 API ══════════════
    public static void renderShape(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { SHAPE.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleShapeClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return SHAPE.handleClick(mx, my, px, py, pw, s); }
    public static void renderSelection(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { SELECTION.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleSelectionClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return SELECTION.handleClick(mx, my, px, py, pw, s); }
    public static void renderClipboard(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { CLIPBOARD.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleClipboardClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return CLIPBOARD.handleClick(mx, my, px, py, pw, s); }
    public static void renderHistory(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { HISTORY.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleHistoryClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return HISTORY.handleClick(mx, my, px, py, pw, s); }
    public static void renderTerrain(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { TERRAIN.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleTerrainClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return TERRAIN.handleClick(mx, my, px, py, pw, s); }
    public static void renderIo(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { IO.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleIoClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return IO.handleClick(mx, my, px, py, pw, s); }
    public static void renderAi(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { AI.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleAiClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return AI.handleClick(mx, my, px, py, pw, s); }
    public static void renderSettings(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { SETTINGS.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleSettingsClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return SETTINGS.handleClick(mx, my, px, py, pw, s); }
    public static void renderObject(DrawContext ctx, TextRenderer tr, int px, int py, int pw, int ph, int mouseX, int mouseY, WorldEditorPanelState s) { OBJECT.render(ctx, tr, px, py, pw, ph, mouseX, mouseY, s); }
    public static boolean handleObjectClick(double mx, double my, int px, int py, int pw, WorldEditorPanelState s) { return OBJECT.handleClick(mx, my, px, py, pw, s); }
    // ══════════════ 하위 호환용 유틸 ══════════════
    /** @deprecated {@link PanelUiToolkit#isOver} 사용을 권장. */
    @Deprecated
    public static boolean isOver(double mx, double my, int x, int y, int w, int h) {
        return PanelUiToolkit.isOver(mx, my, x, y, w, h);
    }
    /** @deprecated {@link PanelUiToolkit#handleStepperClick} 사용을 권장. */
    @Deprecated
    public static int handleStepperClick(double mx, double my, int x, int y, int w, boolean[] hit) {
        return PanelUiToolkit.handleStepperClick(mx, my, x, y, w, hit);
    }
}