package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;

/**
 * 에디터 도구 방사형 퀵메뉴 화면.
 *
 * <p>R키를 누르면 화면 중앙에 원형 메뉴가 나타난다.
 * 마우스를 원하는 도구 방향으로 이동 후 클릭하면 해당 owo 패널이 열린다.</p>
 *
 * <h3>배치 (8방향)</h3>
 * <pre>
 *        [히스트]
 *   [마스크]  [도형]
 * [편집]    ●    [선택]
 *   [패턴]  [브러시]
 *        [지형/AI]
 * </pre>
 */
public class EditorRadialScreen extends Screen {

    private static final int RADIUS      = 90;   // 아이콘 중심까지 거리
    private static final int ITEM_R      = 28;   // 아이콘 원 반지름
    private static final int CENTER_R    = 20;   // 중앙 원 반지름

    private static final int C_BG        = 0xCC0D0D0D;
    private static final int C_RING      = 0xFF2A2A2A;
    private static final int C_HOVER     = 0xFF1A3A5C;
    private static final int C_ACTIVE    = 0xFF4A9EFF;
    private static final int C_TEXT      = 0xFFEEEEEE;
    private static final int C_MUTED     = 0xFF888888;
    private static final int C_CENTER    = 0xFF1A1A1A;

    private final Screen parentScreen;

    /** 방사형 메뉴 항목 정의 */
    private record RadialItem(String label, String panelKey, double angleDeg,
                               boolean available) {}

    private static final RadialItem[] ITEMS = {
        new RadialItem("선택",  "sel",   270.0, true),  // 위
        new RadialItem("도형",  "shape", 315.0, true),  // 우상
        new RadialItem("편집",  "ops",   225.0, true),  // 좌상
        new RadialItem("브러시","brush", 330.0, true),  // 우
        new RadialItem("패턴",  "pat",   210.0, true),  // 좌
        new RadialItem("마스크","mask",  250.0, true),  // 좌하
        new RadialItem("히스트","hist",  290.0, true),  // 위 약간 오른쪽
        // 실제 각도 재배치: 8방향 균등
    };

    // 8방향 균등 배치로 재정의
    private static final String[] PANEL_KEYS   = {"sel","shape","ops","brush","pat","mask","hist","set"};
    private static final String[] PANEL_LABELS = {"선택","도형","편집","브러시","패턴","마스크","히스트","설정"};
    private static final boolean[] PANEL_AVAIL = {true,true,true,true,true,true,true,true};

    private int hoveredIndex = -1;
    private int cx, cy; // 메뉴 중심 (화면 중앙)

    public EditorRadialScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.tool_select"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected void init() {
        cx = this.width  / 2;
        cy = this.height / 2;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 1. 반투명 오버레이
        context.fill(0, 0, this.width, this.height, 0x88000000);

        // 2. 중앙 원
        fillCircle(context, cx, cy, CENTER_R + 8, C_RING);
        fillCircle(context, cx, cy, CENTER_R, C_CENTER);

        TextRenderer tr = this.textRenderer;

        // 3. 현재 선택 도구 표시 (중앙)
        String centerText = hoveredIndex >= 0 ? PANEL_LABELS[hoveredIndex] : "●";
        int ctw = tr.getWidth(centerText);
        context.drawTextWithShadow(tr, centerText,
                cx - ctw / 2, cy - 4, C_ACTIVE);

        // 4. 방사형 항목들
        int n = PANEL_KEYS.length;
        for (int i = 0; i < n; i++) {
            double angle = Math.toRadians(270.0 + (360.0 / n) * i); // 12시 방향부터 시계
            int ix = cx + (int)(RADIUS * Math.cos(angle));
            int iy = cy + (int)(RADIUS * Math.sin(angle));

            // 호버 판정
            double dist = Math.hypot(mouseX - ix, mouseY - iy);
            boolean hovered = dist <= ITEM_R + 4;
            if (hovered) hoveredIndex = i;

            // 선 (중심 → 아이콘)
            drawLine(context, cx, cy, ix, iy, 0xFF2A2A2A);

            // 아이콘 원
            int bgColor = hovered ? C_HOVER : C_RING;
            fillCircle(context, ix, iy, ITEM_R, bgColor);
            if (hovered) fillCircle(context, ix, iy, ITEM_R - 3, 0xFF1E3A5A);

            // 테두리
            drawCircleBorder(context, ix, iy, ITEM_R, hovered ? C_ACTIVE : 0xFF333333);

            // 레이블
            String lbl = PANEL_LABELS[i];
            int lw = tr.getWidth(lbl);
            context.drawTextWithShadow(tr, lbl, ix - lw / 2, iy - 4,
                    hovered ? C_ACTIVE : C_TEXT);
        }

        // 5. 단축키 안내
        String hint = "클릭: 선택 | ESC: 닫기";
        int hw = tr.getWidth(hint);
        context.drawTextWithShadow(tr, "§7" + hint,
                cx - hw / 2, cy + RADIUS + ITEM_R + 10, C_MUTED);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        int n = PANEL_KEYS.length;
        for (int i = 0; i < n; i++) {
            double angle = Math.toRadians(270.0 + (360.0 / n) * i);
            int ix = cx + (int)(RADIUS * Math.cos(angle));
            int iy = cy + (int)(RADIUS * Math.sin(angle));
            double dist = Math.hypot(mouseX - ix, mouseY - iy);
            if (dist <= ITEM_R + 4) {
                openPanel(PANEL_KEYS[i]);
                return true;
            }
        }
        // 중앙 클릭 = 닫기
        if (Math.hypot(mouseX - cx, mouseY - cy) <= CENTER_R) {
            close();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        EditorState.get().radialOpen = false;
        if (this.client != null) this.client.setScreen(parentScreen);
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 게임 세계가 뒤에 보임
    }

    // ── 패널 열기 ────────────────────────────────────────

    private void openPanel(String panelKey) {
        if (this.client == null) return;
        EditorState.get().radialOpen = false;

        if (!ModuleAvailabilityRegistry.isOwoPanelAvailable(panelKey)) {
            String mod = ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey);
            if (this.client.player != null)
                this.client.player.sendMessage(
                    Text.translatable("gui.module.required", mod), true);
            this.client.setScreen(parentScreen);
            return;
        }

        // 부모가 BuildPaliOwoMainScreen이면 거기서 패널 열기
        // 아니면 새 BuildPaliOwoMainScreen을 열고 패널로 이동
        net.minecraft.client.gui.screen.Screen screen = switch (panelKey) {
            case "sel"   -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoSelectionScreen(parentScreen);
            case "shape" -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoShapeScreen(parentScreen);
            case "ops"   -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoOperationsScreen(parentScreen);
            case "brush" -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoBrushScreen(parentScreen);
            case "pat"   -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoPatternScreen(parentScreen);
            case "mask"  -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoMaskScreen(parentScreen);
            case "hist"  -> (net.minecraft.client.gui.screen.Screen)(Object)
                    new dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoHistoryScreen(parentScreen);
            case "set"   -> {
                    if (parentScreen instanceof BuildPaliOwoMainScreen mainScreen) {
                        mainScreen.openSettingsModal();
                        yield mainScreen;
                    }
                    BuildPaliOwoMainScreen.openWithSettingsModal(this.client);
                    yield this.client.currentScreen;
                }
            default      -> parentScreen;
        };
        this.client.setScreen(screen);
    }

    // ── 드로우 헬퍼 ──────────────────────────────────────

    private static void fillCircle(DrawContext ctx, int x, int y, int r, int color) {
        // 근사 원 (픽셀 사각형 채우기)
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.sqrt(Math.max(0, r * r - dy * dy));
            ctx.fill(x - hw, y + dy, x + hw, y + dy + 1, color);
        }
    }

    private static void drawCircleBorder(DrawContext ctx, int x, int y, int r, int color) {
        int steps = 64;
        for (int i = 0; i < steps; i++) {
            double a1 = 2 * Math.PI * i / steps;
            double a2 = 2 * Math.PI * (i + 1) / steps;
            int x1 = x + (int)(r * Math.cos(a1));
            int y1 = y + (int)(r * Math.sin(a1));
            int x2 = x + (int)(r * Math.cos(a2));
            int y2 = y + (int)(r * Math.sin(a2));
            ctx.fill(x1, y1, x1 + 1, y1 + 1, color);
        }
    }

    private static void drawLine(DrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        int dx = Math.abs(x2 - x1), dy = Math.abs(y2 - y1);
        int sx = x1 < x2 ? 1 : -1, sy = y1 < y2 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            ctx.fill(x1, y1, x1 + 1, y1 + 1, color);
            if (x1 == x2 && y1 == y2) break;
            int e2 = 2 * err;
            if (e2 > -dy) { err -= dy; x1 += sx; }
            if (e2 < dx)  { err += dx; y1 += sy; }
        }
    }
}

