package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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

    // 8방향 균등 배치
    private static final String[] PANEL_KEYS       = {"sel", "shape", "ops", "brush", "pat", "mask", "hist", "set"};
    private static final String[] PANEL_LABEL_KEYS = {
        "gui.radial.sel", "gui.radial.shape", "gui.radial.ops", "gui.radial.brush",
        "gui.radial.pat", "gui.radial.mask", "gui.radial.hist", "gui.radial.set"
    };
    private static final boolean[] PANEL_AVAIL     = {true, true, true, true, true, true, true, true};

    private static final int[] OFFSET_X;
    private static final int[] OFFSET_Y;
    private static final Text[] LABEL_TEXTS;
    private static final Text HINT_TEXT;
    private static final Text DOT_TEXT = Text.literal("●");
    private static final int HOVER_R_SQ = (ITEM_R + 4) * (ITEM_R + 4);
    private static final int CENTER_R_SQ = CENTER_R * CENTER_R;

    private static final int BORDER_STEPS = 64;
    private static final double[] UNIT_CIRCLE_COS = new double[BORDER_STEPS];
    private static final double[] UNIT_CIRCLE_SIN = new double[BORDER_STEPS];

    static {
        int n = PANEL_KEYS.length;
        OFFSET_X = new int[n];
        OFFSET_Y = new int[n];
        LABEL_TEXTS = new Text[n];
        for (int i = 0; i < n; i++) {
            double angle = Math.toRadians(270.0 + (360.0 / n) * i);
            OFFSET_X[i] = (int) Math.round(RADIUS * Math.cos(angle));
            OFFSET_Y[i] = (int) Math.round(RADIUS * Math.sin(angle));
            LABEL_TEXTS[i] = Text.translatable(PANEL_LABEL_KEYS[i]);
        }
        HINT_TEXT = Text.literal("§7").append(Text.translatable("gui.radial.hint"));

        for (int i = 0; i < BORDER_STEPS; i++) {
            double a = 2.0 * Math.PI * i / BORDER_STEPS;
            UNIT_CIRCLE_COS[i] = Math.cos(a);
            UNIT_CIRCLE_SIN[i] = Math.sin(a);
        }
    }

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
        Text centerText = hoveredIndex >= 0 ? LABEL_TEXTS[hoveredIndex] : DOT_TEXT;
        int ctw = tr.getWidth(centerText);
        context.drawTextWithShadow(tr, centerText,
                cx - ctw / 2, cy - 4, C_ACTIVE);

        // 4. 방사형 항목들
        int n = PANEL_KEYS.length;
        for (int i = 0; i < n; i++) {
            int ix = cx + OFFSET_X[i];
            int iy = cy + OFFSET_Y[i];

            // 호버 판정: hypot 대신 정수 거리 제곱 비교
            int mdx = mouseX - ix;
            int mdy = mouseY - iy;
            boolean hovered = (mdx * mdx + mdy * mdy) <= HOVER_R_SQ;
            if (hovered) hoveredIndex = i;

            // 선 (중심 → 아이콘)
            drawLine(context, cx, cy, ix, iy, 0xFF2A2A2A);

            // 아이콘 원
            int bgColor = hovered ? C_HOVER : C_RING;
            fillCircle(context, ix, iy, ITEM_R, bgColor);
            if (hovered) fillCircle(context, ix, iy, ITEM_R - 3, 0xFF1E3A5A);

            // 테두리
            drawCircleBorder(context, ix, iy, ITEM_R, hovered ? C_ACTIVE : 0xFF333333);

            // 레이블: 캐시된 Text 바로 전달
            Text lbl = LABEL_TEXTS[i];
            int lw = tr.getWidth(lbl);
            context.drawTextWithShadow(tr, lbl, ix - lw / 2, iy - 4,
                    hovered ? C_ACTIVE : C_TEXT);
        }

        // 5. 단축키 안내
        int hw = tr.getWidth(HINT_TEXT);
        context.drawTextWithShadow(tr, HINT_TEXT,
                cx - hw / 2, cy + RADIUS + ITEM_R + 10, C_MUTED);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        int n = PANEL_KEYS.length;
        for (int i = 0; i < n; i++) {
            int ix = cx + OFFSET_X[i];
            int iy = cy + OFFSET_Y[i];
            double ddx = mouseX - ix;
            double ddy = mouseY - iy;
            if (ddx * ddx + ddy * ddy <= HOVER_R_SQ) {
                openPanel(PANEL_KEYS[i]);
                return true;
            }
        }
        // 중앙 클릭 = 닫기
        double cdx = mouseX - cx;
        double cdy = mouseY - cy;
        if (cdx * cdx + cdy * cdy <= CENTER_R_SQ) {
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

        BuildPaliOwoMainScreen targetMainScreen;
        if (parentScreen instanceof BuildPaliOwoMainScreen mainScreen) {
            targetMainScreen = mainScreen;
        } else {
            targetMainScreen = new BuildPaliOwoMainScreen();
        }

        this.client.setScreen(targetMainScreen);
        BuildPaliSubScreenRouter.routeToPanel(targetMainScreen, panelKey);
    }

    // ── 드로우 헬퍼 ──────────────────────────────────────

    private static void fillCircle(DrawContext ctx, int x, int y, int r, int color) {
        // 근사 원 (픽셀 사각형 채우기)
        int rSq = r * r;
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.sqrt(rSq - dy * dy);
            ctx.fill(x - hw, y + dy, x + hw, y + dy + 1, color);
        }
    }

    private static void drawCircleBorder(DrawContext ctx, int x, int y, int r, int color) {
        for (int i = 0; i < BORDER_STEPS; i++) {
            int x1 = x + (int) Math.round(r * UNIT_CIRCLE_COS[i]);
            int y1 = y + (int) Math.round(r * UNIT_CIRCLE_SIN[i]);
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

