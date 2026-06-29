package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.*;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.text.Text;

/**
 * AI Panel — /bp ai agent <prompt>, /bp ai chat <message>,
 *            /bp ai history, /bp ai status, /bp ai approve, /bp ai reject
 */
public class AiPanel extends BasePanel {

    private DropdownWidget styleDropdown;
    private TextAreaWidget promptInput;
    private LabelWidget responseLabel;

    public AiPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15;
        int cy = y + 15;
        int cw = width - 30;
        int half = (cw - 8) / 2;

        addWidget(new LabelWidget(cx, cy, "§lAI 어시스턴트", 0xFFFFFF));
        cy += 20;

        // 빌딩 스타일
        addWidget(new LabelWidget(cx, cy, "건축 스타일:", 0xFFFFFF));
        cy += 14;
        styleDropdown = new DropdownWidget(cx, cy, cw, 20, "현대식",
            new String[]{"현대식","중세식","동양식","판타지","미니멀","산업식","자연친화"});
        addWidget(styleDropdown);
        cy += 30;

        // 프롬프트
        addWidget(new LabelWidget(cx, cy, "건축 프롬프트:", 0xFFFFFF));
        cy += 14;
        promptInput = new TextAreaWidget(cx, cy, cw, 60,
            Text.literal("예: 지하 2층 성문 포함 중세 성곽"));
        addWidget(promptInput);
        cy += 70;

        // Agent 실행 버튼
        addWidget(new ButtonWidget(cx, cy, cw, 22,
            Text.literal("🤖 AI 에이전트 실행 (agent)"),
            b -> onExecuteAgent()));
        cy += 28;

        // Chat / 상태 / 승인 / 거부
        addWidget(new ButtonWidget(cx, cy, half, 20,
            Text.literal("💬 Chat"),
            b -> onChat()));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20,
            Text.literal("📊 상태 확인"),
            b -> CommandBuilder.sendCommand("ai status")));
        cy += 28;

        addWidget(new ButtonWidget(cx, cy, half, 20,
            Text.literal("✅ 승인 (approve)"),
            b -> CommandBuilder.sendCommand("ai approve")));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20,
            Text.literal("❌ 거부 (reject)"),
            b -> CommandBuilder.sendCommand("ai reject")));
        cy += 28;

        // 히스토리
        addWidget(new LabelWidget(cx, cy, "AI 히스토리:", 0xFFFFFF));
        cy += 14;
        int w3 = (cw - 8) / 3;
        addWidget(new ButtonWidget(cx, cy, w3, 20,
            Text.literal("목록"),
            b -> CommandBuilder.sendCommand("ai history list")));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20,
            Text.literal("↩ 취소"),
            b -> CommandBuilder.sendCommand("ai history undo")));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20,
            Text.literal("↪ 재실행"),
            b -> CommandBuilder.sendCommand("ai history redo")));
        cy += 28;

        // 세션 리셋
        addWidget(new ButtonWidget(cx, cy, half, 20,
            Text.literal("🔄 세션 초기화"),
            b -> CommandBuilder.sendCommand("ai reset")));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20,
            Text.literal("🔃 설정 재로드"),
            b -> CommandBuilder.sendCommand("ai reload")));
        cy += 35;

        // 응답 레이블
        responseLabel = new LabelWidget(cx, cy, "§7AI 응답 대기 중...", 0xFFFFFF);
        addWidget(responseLabel);
    }

    private void onExecuteAgent() {
        String prompt = promptInput.getText();
        String style = styleDropdown.getSelectedValue();
        if (prompt.isBlank()) {
            responseLabel.setText("§c프롬프트를 입력하세요.");
            return;
        }
        CommandBuilder.sendAiCommand(style, prompt);
        responseLabel.setText("§7AI 에이전트 처리 중...");
    }

    private void onChat() {
        String msg = promptInput.getText();
        if (msg.isBlank()) return;
        CommandBuilder.sendCommand("ai chat " + msg);
        responseLabel.setText("§7채팅 요청 전송됨...");
    }
}
