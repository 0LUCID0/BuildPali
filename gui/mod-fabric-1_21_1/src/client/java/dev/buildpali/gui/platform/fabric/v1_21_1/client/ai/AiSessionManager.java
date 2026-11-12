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
        if (commands != null && !commands.isEmpty()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview.previewCommands(commands, null);
        }
        isProcessing = false;
        notifyChanged();
    }

    public synchronized void appendServerResponse(String serverMessage) {
        if (serverMessage == null || serverMessage.isBlank()) return;
        String clean = serverMessage.replaceFirst("^(?:§[0-9a-fklmnorA-FK-NOR])*\\[AI]\\s*", "").trim();
        String extractedCmd = extractCommandCandidate(clean);
        if (extractedCmd != null && !messages.isEmpty()) {
            int lastIdx = messages.size() - 1;
            AiChatMessage prev = messages.get(lastIdx);
            if (prev.role == AiChatMessage.Role.ASSISTANT && !prev.isThinking) {
                List<String> merged = new ArrayList<>(prev.commands);
                merged.add(extractedCmd);
                messages.set(lastIdx, AiChatMessage.assistant(prev.content, merged));
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview.previewCommands(merged, null);
                notifyChanged();
                return;
            }
        }
        List<String> cmds = extractedCmd != null ? Collections.singletonList(extractedCmd) : Collections.emptyList();
        messages.add(AiChatMessage.assistant(serverMessage, cmds));
        if (!cmds.isEmpty()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview.previewCommands(cmds, null);
        }
        notifyChanged();
    }

    private static String extractCommandCandidate(String line) {
        if (line == null || line.isBlank()) return null;
        String t = line.trim();
        if (t.startsWith("Next command:") || t.startsWith("다음 명령:")) {
            int colon = t.indexOf(':');
            if (colon >= 0) t = t.substring(colon + 1).trim();
        }
        String lower = t.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("@offset ") || lower.startsWith("/bp ") || lower.startsWith("bp shape ")
                || lower.startsWith("bp edit ") || lower.startsWith("bp gen ") || lower.startsWith("/setblock ")
                || lower.startsWith("/fill ") || lower.startsWith("setblock ") || lower.startsWith("fill ")) {
            return t.startsWith("/") ? t.substring(1).trim() : t;
        }
        return null;
    }

    public synchronized void clearHistory() {
        messages.clear();
        lastGeneratedContext = null;
        isProcessing = false;
        messages.add(AiChatMessage.system(Text.translatable("gui.panel.ai.cleared").getString()));
        notifyChanged();
    }
}
