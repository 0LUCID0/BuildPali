package dev.buildpali.gui;

import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.List;

/**
 * Base class for all GUI panels in BuildPali.
 * Provides basic structure for rendering, input handling, and lifecycle management.
 */
public abstract class BasePanel {
    protected final int x, y, width, height;
    protected final List<GuiWidget> widgets = new ArrayList<>();
    protected boolean initialized = false;

    public BasePanel(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /**
     * Called when panel is initialized.
     * Subclasses should create widgets here.
     */
    public abstract void init();

    /**
     * Called when panel is closed/removed.
     */
    public void onClose() {
        widgets.clear();
        initialized = false;
    }

    /**
     * Render the panel and all its widgets.
     */
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        drawBackground(context);

        for (GuiWidget widget : widgets) {
            widget.render(context, mouseX, mouseY, delta);
        }
    }

    /**
     * Draw panel background — 인벤토리 스타일 깊이감 있는 배경.
     */
    protected void drawBackground(DrawContext context) {
        // 외부 드롭 그림자
        context.fill(x + 4, y + 4, x + width + 4, y + height + 4, 0x44000000);

        // 메인 패널 배경 (바닐라 인벤토리 회색: #C6C6C6)
        context.fill(x, y, x + width, y + height, 0xFFC6C6C6);

        // 내부 inset 효과 (왼쪽/위 어두운 선)
        context.fill(x + 1, y + 1, x + width - 1, y + 3, 0xFF555555); // top inset
        context.fill(x + 1, y + 1, x + 3, y + height - 1, 0xFF555555); // left inset

        // 내부 inset 효과 (오른쪽/아래 밝은 선)
        context.fill(x + 2, y + height - 2, x + width - 1, y + height - 1, 0xFFFFFFFF); // bottom highlight
        context.fill(x + width - 2, y + 2, x + width - 1, y + height - 1, 0xFFFFFFFF); // right highlight

        // 외부 테두리: 위/왼 어둡게, 아래/오른 밝게 (입체감)
        context.fill(x, y, x + width, y + 1, 0xFF373737);
        context.fill(x, y, x + 1, y + height, 0xFF373737);
        context.fill(x, y + height - 1, x + width, y + height, 0xFFFFFFFF);
        context.fill(x + width - 1, y, x + width, y + height, 0xFFFFFFFF);
    }

    /**
     * Handle mouse click.
     */
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        for (GuiWidget widget : widgets) {
            if (widget.mouseScrolled(mouseX, mouseY, horizontal, vertical)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Handle mouse click.
     */
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (GuiWidget widget : widgets) {
            if (widget.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Handle key press.
     */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (GuiWidget widget : widgets) {
            if (widget.keyPressed(keyCode, scanCode, modifiers)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Register a widget to this panel.
     */
    protected void addWidget(GuiWidget widget) {
        widgets.add(widget);
    }
}
