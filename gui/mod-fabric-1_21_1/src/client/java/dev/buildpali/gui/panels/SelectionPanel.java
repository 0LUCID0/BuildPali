package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.text.Text;

/**
 * Panel for selection tools.
 * Provides UI for:
 * - Wand tool selection
 * - Area expand/contract
 * - Selection visualization
 */
public class SelectionPanel extends BasePanel {

    private ButtonWidget wandToolButton;
    private ButtonWidget expandButton;
    private ButtonWidget contractButton;
    private ButtonWidget clearSelectionButton;

    public SelectionPanel(int x, int y, int width, int height) {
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
                "선택 도구",
                0xFFFFFF
        ));

        contentY += 30;

        // Wand tool button
        wandToolButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("마법의 지팡이 (Wand) - 좌클릭 2회"),
                button -> onWandTool()
        );
        addWidget(wandToolButton);

        contentY += 35;

        // Expand button
        expandButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("선택 영역 확대 (+)"),
                button -> onExpandSelection()
        );
        addWidget(expandButton);

        contentY += 35;

        // Contract button
        contractButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("선택 영역 축소 (-)"),
                button -> onContractSelection()
        );
        addWidget(contractButton);

        contentY += 35;

        // Clear selection
        clearSelectionButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("선택 초기화"),
                button -> onClearSelection()
        );
        addWidget(clearSelectionButton);
    }

    private void onWandTool() {
        CommandBuilder.sendWandCommand();
    }

    private void onExpandSelection() {
        CommandBuilder.sendExpandCommand(5);
    }

    private void onContractSelection() {
        CommandBuilder.sendContractCommand(5);
    }

    private void onClearSelection() {
        CommandBuilder.sendClearSelectionCommand();
    }
}



