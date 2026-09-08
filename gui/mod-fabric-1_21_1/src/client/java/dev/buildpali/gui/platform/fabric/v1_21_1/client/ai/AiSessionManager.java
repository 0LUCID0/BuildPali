package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * AI 코파일럿 멀티턴 대화 세션 매니저 (AiSessionManager)
 * 사용자의 자유로운 프롬프트 입력을 위해 고정된 스타일 프리셋을 강제하지 않습니다.
 */
public final class AiSessionManager {

    private static final AiSessionManager INSTANCE = new AiSessionManager();
    private static final int MAX_HISTORY_TURNS = 10;

    public static class StylePreset {
        public final String id;
        public final String name;
        public final String promptAugmentation;

        public StylePreset(String id, String name, String promptAugmentation) {
            this.id = id;
            this.name = name;
            this.promptAugmentation = promptAugmentation;
        }
    }

    public static final List<StylePreset> PRESETS = List.of();

    private final List<AiChatMessage> messages = new ArrayList<>();
    private String selectedStyleId = "";
    private String lastGeneratedContext = null;

    private AiSessionManager() {
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.welcome").getString()));
    }

    public static AiSessionManager getInstance() {
        return INSTANCE;
    }

    public List<AiChatMessage> getMessages() {
        return messages;
    }

    public String getSelectedStyleId() {
        return selectedStyleId;
    }

    public void setSelectedStyleId(String styleId) {
        this.selectedStyleId = styleId != null ? styleId : "";
    }

    public void submitPrompt(String userPrompt) {
        if (userPrompt == null || userPrompt.isBlank()) return;

        messages.add(AiChatMessage.user(userPrompt, ""));

        // 연속 대화 컨텍스트 구성
        StringBuilder fullPrompt = new StringBuilder();

        // 이전 결과가 있으면 연속 수정 문맥 주입
        if (lastGeneratedContext != null && !lastGeneratedContext.isBlank()) {
            fullPrompt.append("(context: ").append(lastGeneratedContext).append(") ");
        }
        fullPrompt.append(userPrompt);

        // 명령 전송 (강제 스타일 없이 순수 프롬프트 전송)
        CommandBuilder.sendAiCommand("", fullPrompt.toString());

        // 어시스턴트 응답 기록
        messages.add(AiChatMessage.assistant("'" + userPrompt + "'"));
        lastGeneratedContext = userPrompt;

        // 히스토리 크기 제한
        while (messages.size() > MAX_HISTORY_TURNS * 2 + 1) {
            messages.remove(1);
        }

        EditorState.get().showToast(Text.translatable("gui.panel.ai.started", userPrompt).getString(), false);
    }

    public void clearHistory() {
        messages.clear();
        lastGeneratedContext = null;
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.cleared").getString()));
    }

    private StylePreset getPreset(String id) {
        for (StylePreset p : PRESETS) {
            if (p.id.equalsIgnoreCase(id)) return p;
        }
        return null;
    }

    private String getStyleName(String id) {
        return "";
    }
}
