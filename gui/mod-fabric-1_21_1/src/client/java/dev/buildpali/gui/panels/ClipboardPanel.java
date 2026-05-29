package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.SliderWidget;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.text.Text;

/**
 * Panel for clipboard operations.
 * Provides UI for:
 * - Copy/Paste operations
 * - Rotation/Flip controls
 * - Movement controls
 */
public class ClipboardPanel extends BasePanel {

    private ButtonWidget copyButton;
    private ButtonWidget pasteButton;
    private ButtonWidget rotateButton;
    private ButtonWidget flipButton;
    private SliderWidget offsetSlider;

    public ClipboardPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int contentX = x + 15;
        int contentY = y + 15;
        int controlWidth = width - 30;

        // Title
        addWidget(new LabelWidget(
                contentX, contentY,
                "클립보드 관리",
                0xFFFFFF
        ));

        contentY += 30;

        // Copy button
        copyButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("복사 (Ctrl+C)"),
                button -> onCopy()
        );
        addWidget(copyButton);

        contentY += 35;

        // Paste button
        pasteButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("붙여넣기 (Ctrl+V)"),
                button -> onPaste()
        );
        addWidget(pasteButton);

        contentY += 35;

        // Rotate button
        rotateButton = new ButtonWidget(
                contentX, contentY,
                controlWidth / 2 - 7, 25,
                Text.literal("회전 (90°)"),
                button -> onRotate()
        );
        addWidget(rotateButton);

        // Flip button
        flipButton = new ButtonWidget(
                contentX + controlWidth / 2 + 7, contentY,
                controlWidth / 2 - 7, 25,
                Text.literal("뒤집기"),
                button -> onFlip()
        );
        addWidget(flipButton);

        contentY += 35;

        // Offset control
        addWidget(new LabelWidget(
                contentX, contentY,
                "이동 간격 (칸):",
                0xFFFFFF
        ));

        offsetSlider = new SliderWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                0.0, 64.0, 0.0
        );
        addWidget(offsetSlider);
    }

    private void onCopy() {
        CommandBuilder.sendCopyCommand();
    }

    private void onPaste() {
        CommandBuilder.sendPasteCommand();
    }

    private void onRotate() {
        CommandBuilder.sendRotateCommand(90);
    }

    private void onFlip() {
        CommandBuilder.sendFlipCommand("north");
    }
}



