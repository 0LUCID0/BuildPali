package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.ScrollableListWidget;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.text.Text;

/**
 * Panel for history management.
 * Provides UI for:
 * - Undo/Redo operations
 * - History visualization
 * - Action history list
 */
public class HistoryPanel extends BasePanel {

    private ButtonWidget undoButton;
    private ButtonWidget redoButton;
    private ButtonWidget clearHistoryButton;
    private ScrollableListWidget historyList;

    public HistoryPanel(int x, int y, int width, int height) {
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
                "작업 히스토리",
                0xFFFFFF
        ));

        contentY += 30;

        // Undo button
        undoButton = new ButtonWidget(
                contentX, contentY,
                controlWidth / 2 - 7, 25,
                Text.literal("실행 취소 (Ctrl+Z)"),
                button -> onUndo()
        );
        addWidget(undoButton);

        // Redo button
        redoButton = new ButtonWidget(
                contentX + controlWidth / 2 + 7, contentY,
                controlWidth / 2 - 7, 25,
                Text.literal("다시 실행 (Ctrl+Y)"),
                button -> onRedo()
        );
        addWidget(redoButton);

        contentY += 35;

        // Clear history button
        clearHistoryButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("히스토리 초기화"),
                button -> onClearHistory()
        );
        addWidget(clearHistoryButton);

        contentY += 35;

        // History list
        historyList = new ScrollableListWidget(
                contentX, contentY,
                controlWidth, height - contentY - x - 15
        );
        addWidget(historyList);

        // Add some placeholder items
        historyList.addItem("도형 생성: 구 (radius=10)");
        historyList.addItem("선택 영역 확대: 5칸");
        historyList.addItem("복사 작업: 50개 블록");
        historyList.addItem("붙여넣기");
        historyList.addItem("회전: 90도");
    }

    private void onUndo() {
        CommandBuilder.sendUndoCommand();
    }

    private void onRedo() {
        CommandBuilder.sendRedoCommand();
    }

    private void onClearHistory() {
        // /bp history clear — 서버 히스토리 초기화
        CommandBuilder.sendCommand("history clear");
        historyList.clear();
    }
}



