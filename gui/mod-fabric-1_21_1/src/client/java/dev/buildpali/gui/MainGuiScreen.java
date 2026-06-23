package dev.buildpali.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;
import dev.buildpali.gui.panels.*;

/**
 * Main tabbed GUI screen for BuildPali.
 * Provides tabs for different module functionalities:
 * - Shapes
 * - Selection
 * - Clipboard
 * - History
 * - Settings
 * - AI Assistant
 */
public class MainGuiScreen extends Screen {

    private static final int TAB_HEIGHT = 25;
    private static final int PADDING = 10;
    private static final int TAB_WIDTH = 100;

    private enum Tab {
        SHAPE("도형 생성", 0),
        SELECTION("선택 도구", 1),
        CLIPBOARD("클립보드", 2),
        HISTORY("히스토리", 3),
        TERRAIN("지형 편집", 4),
        IO("3D I/O", 5),
        AI("AI 어시스턴트", 6),
        SETTINGS("설정", 7),
        OPERATIONS("작업(Ops)", 8),
        BRUSH("브러시", 9),
        GENERATE("생성", 10),
        MASK("마스크", 11),
        PATTERN("패턴", 12),
        BIOME("바이옴", 13),
        REGION_INFO("영역 정보", 14);

        final String label;
        final int index;

        Tab(String label, int index) {
            this.label = label;
            this.index = index;
        }
    }

    private Tab currentTab = Tab.SHAPE;
    private BasePanel currentPanel;

    public MainGuiScreen(Text title) {
        super(title);
    }

    @Override
    protected void init() {
        super.init();

        // Create tab buttons
        int tabX = PADDING;
        for (Tab tab : Tab.values()) {
            final Tab tabToOpen = tab;
            this.addDrawableChild(ButtonWidget.builder(
                    Text.literal(tab.label),
                    button -> {
                        currentTab = tabToOpen;
                        switchTab();
                    }
            )
            .dimensions(tabX, PADDING, TAB_WIDTH, TAB_HEIGHT)
            .build());
            tabX += TAB_WIDTH + PADDING;
        }

        // Initialize the panel content area (below tabs)
        switchTab();
    }

    private void switchTab() {
        // Close previous panel
        if (currentPanel != null) {
            currentPanel.onClose();
        }

        // Create new panel based on current tab
        int panelX = PADDING;
        int panelY = PADDING + TAB_HEIGHT + PADDING;
        int panelWidth = this.width - (2 * PADDING);
        int panelHeight = this.height - panelY - PADDING;

        currentPanel = createPanel(currentTab, panelX, panelY, panelWidth, panelHeight);
        currentPanel.init();
    }

    private BasePanel createPanel(Tab tab, int x, int y, int width, int height) {
        return switch (tab) {
            case SHAPE       -> new ShapePanel(x, y, width, height);
            case SELECTION   -> new SelectionPanel(x, y, width, height);
            case CLIPBOARD   -> new ClipboardPanel(x, y, width, height);
            case HISTORY     -> new HistoryPanel(x, y, width, height);
            case TERRAIN     -> new TerrainPanel(x, y, width, height);
            case IO          -> new IoPanel(x, y, width, height);
            case AI          -> new AiPanel(x, y, width, height);
            case SETTINGS    -> new SettingsPanel(x, y, width, height);
            case OPERATIONS  -> new dev.buildpali.gui.panels.OperationsPanel(x, y, width, height);
            case BRUSH       -> new dev.buildpali.gui.panels.BrushPanel(x, y, width, height);
            case GENERATE    -> new dev.buildpali.gui.panels.GeneratePanel(x, y, width, height);
            case MASK        -> new dev.buildpali.gui.panels.MaskPanel(x, y, width, height);
            case PATTERN     -> new dev.buildpali.gui.panels.PatternPanel(x, y, width, height);
            case BIOME       -> new dev.buildpali.gui.panels.BiomePanel(x, y, width, height);
            case REGION_INFO -> new dev.buildpali.gui.panels.RegionInfoPanel(x, y, width, height);
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 전체 화면 반투명 다크닝 (게임 화면이 뒤에 보임)
        context.fill(0, 0, this.width, this.height, 0x80000000);

        // 중앙 메인 패널 드롭 그림자
        int px = PADDING - 2, py = PADDING - 2;
        int pw = this.width - (px * 2), ph = this.height - (py * 2);
        context.fill(px + 5, py + 5, px + pw + 5, py + ph + 5, 0x55000000);

        // 메인 배경 패널 (바닐라 인벤토리 그레이)
        context.fill(px, py, px + pw, py + ph, 0xFFC6C6C6);
        // inset 테두리 (깊이감)
        context.fill(px, py, px + pw, py + 1, 0xFF373737);
        context.fill(px, py, px + 1, py + ph, 0xFF373737);
        context.fill(px, py + ph - 1, px + pw, py + ph, 0xFFFFFFFF);
        context.fill(px + pw - 1, py, px + pw, py + ph, 0xFFFFFFFF);

        super.render(context, mouseX, mouseY, delta);

        if (currentPanel != null) currentPanel.render(context, mouseX, mouseY, delta);

        // 타이틀 텍스트 (그림자 포함)
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 6, 0x404040);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (currentPanel != null) {
            return currentPanel.mouseScrolled(mouseX, mouseY, horizontal, vertical);
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // First check if panel handles it
        if (currentPanel != null) {
            if (currentPanel.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }

        // Then check standard buttons
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (currentPanel != null) {
            if (currentPanel.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        // Forward character input to widgets
        if (currentPanel != null) {
            for (GuiWidget widget : currentPanel.widgets) {
                if (widget instanceof dev.buildpali.gui.widgets.TextInputWidget) {
                    ((dev.buildpali.gui.widgets.TextInputWidget) widget).typeCharacter(codePoint);
                    return true;
                } else if (widget instanceof dev.buildpali.gui.widgets.TextAreaWidget) {
                    ((dev.buildpali.gui.widgets.TextAreaWidget) widget).typeCharacter(codePoint);
                    return true;
                }
            }
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void close() {
        if (currentPanel != null) {
            currentPanel.onClose();
        }
        super.close();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }
}
