package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.ToggleWidget;
import dev.buildpali.gui.widgets.SliderWidget;
import dev.buildpali.gui.widgets.LabelWidget;

import dev.buildpali.gui.integration.CommandBuilder;
import net.minecraft.text.Text;

/**
 * Panel for settings and configuration.
 * Provides UI for:
 * - Performance options
 * - Preview settings
 * - Shortcut configuration
 * - Auto-save options
 */
public class SettingsPanel extends BasePanel {

    private ToggleWidget previewToggle;
    private ToggleWidget autoSaveToggle;
    private SliderWidget speedSlider;
    private ButtonWidget resetButton;
    private ButtonWidget saveButton;

    public SettingsPanel(int x, int y, int width, int height) {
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
                "설정",
                0xFFFFFF
        ));

        contentY += 30;

        // Preview toggle
        addWidget(new LabelWidget(
                contentX, contentY,
                "실시간 미리보기:",
                0xFFFFFF
        ));

        previewToggle = new ToggleWidget(
                contentX + controlWidth - 30, contentY + 2,
                30, 20,
                true
        );
        addWidget(previewToggle);

        contentY += 35;

        // Auto-save toggle
        addWidget(new LabelWidget(
                contentX, contentY,
                "자동 저장:",
                0xFFFFFF
        ));

        autoSaveToggle = new ToggleWidget(
                contentX + controlWidth - 30, contentY + 2,
                30, 20,
                true
        );
        addWidget(autoSaveToggle);

        contentY += 35;

        // Speed slider
        addWidget(new LabelWidget(
                contentX, contentY,
                "작업 속도 (TPS 적응):",
                0xFFFFFF
        ));

        speedSlider = new SliderWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                0.1, 2.0, 1.0
        );
        addWidget(speedSlider);

        contentY += 50;

        // Buttons
        int buttonWidth = (controlWidth - 15) / 2;

        resetButton = new ButtonWidget(
                contentX, contentY,
                buttonWidth, 25,
                Text.literal("기본값으로 초기화"),
                button -> onResetSettings()
        );
        addWidget(resetButton);

        saveButton = new ButtonWidget(
                contentX + buttonWidth + 15, contentY,
                buttonWidth, 25,
                Text.literal("설정 저장"),
                button -> onSaveSettings()
        );
        addWidget(saveButton);
    }

    private void onResetSettings() {
        previewToggle.setValue(true);
        autoSaveToggle.setValue(true);
        speedSlider.setValue(1.0);
        // /bp sys config reset — 서버 설정 초기화
        CommandBuilder.sendCommand("sys config reset");
    }

    private void onSaveSettings() {
        // /bp sys config set <key> <value> 형식으로 각 설정 저장
        int speed = (int)(speedSlider.getValue() * 100);
        CommandBuilder.sendCommand("sys config set preview " + previewToggle.getValue());
        CommandBuilder.sendCommand("sys config set autosave " + autoSaveToggle.getValue());
        CommandBuilder.sendCommand("sys config set speed " + speed);
    }
}

