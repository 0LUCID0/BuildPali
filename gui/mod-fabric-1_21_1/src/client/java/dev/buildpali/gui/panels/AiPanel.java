package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.TextInputWidget;
import dev.buildpali.gui.widgets.DropdownWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.TextAreaWidget;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.text.Text;

/**
 * Panel for AI Assistant features.
 * Provides UI for:
 * - Prompt input
 * - Building style selection
 * - AI response generation
 * - Sample data collection
 */
public class AiPanel extends BasePanel {

    private DropdownWidget styleDropdown;
    private TextAreaWidget promptInput;
    private ButtonWidget executeButton;
    private ButtonWidget historyButton;
    private ButtonWidget collectSampleButton;
    private LabelWidget responseLabel;

    public AiPanel(int x, int y, int width, int height) {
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
                "AI 어시스턴트",
                0xFFFFFF
        ));

        contentY += 30;

        // Building style selector
        addWidget(new LabelWidget(
                contentX, contentY,
                "건축 스타일:",
                0xFFFFFF
        ));

        styleDropdown = new DropdownWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                "스타일 선택",
                new String[] {
                    "현대식 (Modern)",
                    "중세식 (Medieval)",
                    "동양식 (Asian)",
                    "판타지 (Fantasy)",
                    "미니멀 (Minimalist)",
                    "산업식 (Industrial)",
                    "자연친화 (Organic)"
                }
        );
        addWidget(styleDropdown);

        contentY += 50;

        // Prompt input
        addWidget(new LabelWidget(
                contentX, contentY,
                "건축 명령 (프롬프트):",
                0xFFFFFF
        ));

        promptInput = new TextAreaWidget(
                contentX, contentY + 15,
                controlWidth, 60,
                Text.literal("예: 집의 벽을 추가하고 지붕을 만들어줘")
        );
        addWidget(promptInput);

        contentY += 85;

        // Execute button
        executeButton = new ButtonWidget(
                contentX, contentY,
                controlWidth, 25,
                Text.literal("AI 실행"),
                button -> onExecuteAi()
        );
        addWidget(executeButton);

        contentY += 35;

        // Collect sample button
        collectSampleButton = new ButtonWidget(
                contentX, contentY,
                controlWidth / 2 - 7, 25,
                Text.literal("샘플 수집"),
                button -> onCollectSample()
        );
        addWidget(collectSampleButton);

        // History button
        historyButton = new ButtonWidget(
                contentX + controlWidth / 2 + 7, contentY,
                controlWidth / 2 - 7, 25,
                Text.literal("실행 내역"),
                button -> onShowHistory()
        );
        addWidget(historyButton);

        contentY += 35;

        // Response display
        responseLabel = new LabelWidget(
                contentX, contentY,
                "AI 응답을 기다 중...",
                0xFFFFFF
        );
        addWidget(responseLabel);
    }

    private void onExecuteAi() {
        String prompt = promptInput.getText();
        String style = styleDropdown.getSelectedValue();
        CommandBuilder.sendAiCommand(style, prompt);
        responseLabel.setText("AI가 명령을 처리 중입니다...");
    }

    private void onCollectSample() {
        System.out.println("Collecting sample data from current selection...");
    }

    private void onShowHistory() {
        System.out.println("Showing AI execution history...");
    }
}



