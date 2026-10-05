package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * AI 코파일럿 멀티턴 대화 세션 매니저 (AiSessionManager)
 * 사용자의 자유로운 프롬프트 입력을 지원하며, 실시간 메시지 이벤트 콜백 및 thinking 상태를 관리합니다.
 */
public final class AiSessionManager {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final AiSessionManager INSTANCE = new AiSessionManager();
    private static final int MAX_HISTORY_TURNS = 20;

    private final List<AiChatMessage> messages = new ArrayList<>();
    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private String selectedStyleId = "";
    private String lastGeneratedContext = null;
    private boolean isProcessing = false;

    private AiSessionManager() {
        initWelcomeMessage();
    }

    private void initWelcomeMessage() {
        messages.clear();
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.welcome").getString()));
    }

    public static AiSessionManager getInstance() {
        return INSTANCE;
    }

    public synchronized List<AiChatMessage> getMessages() {
        return Collections.unmodifiableList(new ArrayList<>(messages));
    }

    public boolean isProcessing() {
        return isProcessing;
    }

    public String getSelectedStyleId() {
        return selectedStyleId;
    }

    public void setSelectedStyleId(String styleId) {
        this.selectedStyleId = styleId != null ? styleId : "";
        notifyChanged();
    }

    public void addChangeListener(Runnable listener) {
        if (listener != null && !changeListeners.contains(listener)) {
            changeListeners.add(listener);
        }
    }

    public void removeChangeListener(Runnable listener) {
        changeListeners.remove(listener);
    }

    private void notifyChanged() {
        for (Runnable r : changeListeners) {
            try {
                r.run();
            } catch (Exception failure) {
                LOG.debug("An AI session listener failed", failure);
            }
        }
    }

    public synchronized void submitPrompt(String userPrompt) {
        if (userPrompt == null || userPrompt.isBlank()) return;

        // 1. 사용자 메시지 등록
        messages.add(AiChatMessage.user(userPrompt, selectedStyleId));

        // 2. Thinking 임시 메시지 추가
        messages.add(AiChatMessage.thinking(Text.translatable("gui.ai.chat.thinking").getString()));
        isProcessing = true;
        notifyChanged();

        // 3. 연속 대화 컨텍스트 구성
        StringBuilder fullPrompt = new StringBuilder();
        if (lastGeneratedContext != null && !lastGeneratedContext.isBlank()) {
            fullPrompt.append("(context: ").append(lastGeneratedContext).append(") ");
        }
        fullPrompt.append(userPrompt);

        // 4. 실제 명령어 전송
        CommandBuilder.sendAiCommand(selectedStyleId, fullPrompt.toString());
        lastGeneratedContext = userPrompt;

        // 5. 완료 처리 및 응답 메시지 치환 (시뮬레이션/완료)
        completeProcessing(Text.translatable("gui.ai.section.request_fmt", userPrompt).getString(), Collections.emptyList());

        // 히스토리 크기 제한
        while (messages.size() > MAX_HISTORY_TURNS * 2 + 1) {
            messages.remove(1);
        }

        EditorState.get().showToast(Text.translatable("gui.panel.ai.started", userPrompt).getString(), false);
    }

    public synchronized void completeProcessing(String responseText, List<String> commands) {
        // 마지막 Thinking 메시지가 있으면 그것을 실제 Assistant 응답으로 치환
        int lastIdx = messages.size() - 1;
        if (lastIdx >= 0 && messages.get(lastIdx).isThinking) {
            messages.set(lastIdx, AiChatMessage.assistant(responseText, commands));
        } else {
            messages.add(AiChatMessage.assistant(responseText, commands));
        }
        isProcessing = false;
        notifyChanged();
    }

    public synchronized void appendServerResponse(String serverMessage) {
        if (serverMessage == null || serverMessage.isBlank()) return;
        messages.add(AiChatMessage.assistant(serverMessage));
        notifyChanged();
    }

    public synchronized void clearHistory() {
        messages.clear();
        lastGeneratedContext = null;
        isProcessing = false;
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.cleared").getString()));
        notifyChanged();
    }
}
