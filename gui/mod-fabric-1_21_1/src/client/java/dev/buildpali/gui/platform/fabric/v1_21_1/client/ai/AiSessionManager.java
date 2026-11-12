package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProject;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProjectManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiSession;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * AI 코파일럿 멀티턴 대화 세션 매니저 (AiSessionManager).
 * 최신 현대 에이전트 프로젝트 아키텍처(AiProjectManager)의 활성 세션(AiSession)과 실시간 양방향 브릿지 역할을 수행합니다.
 */
public final class AiSessionManager {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final AiSessionManager INSTANCE = new AiSessionManager();
    private static final int MAX_HISTORY_TURNS = 20;

    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private String selectedStyleId = "";
    private boolean isProcessing = false;

    private AiSessionManager() {
        // AiProjectManager 변경 시 세션 리스너 자동 전파
        AiProjectManager.getInstance().addListener(this::notifyChanged);
    }

    public static AiSessionManager getInstance() {
        return INSTANCE;
    }

    private AiSession getActiveSession() {
        return AiProjectManager.getInstance().getActiveSession();
    }

    public synchronized List<AiChatMessage> getMessages() {
        AiSession session = getActiveSession();
        if (session != null) {
            return session.getMessages();
        }
        return Collections.emptyList();
    }

    public boolean isProcessing() {
        return isProcessing;
    }

    public String getSelectedStyleId() {
        return selectedStyleId;
    }

    public void setSelectedStyleId(String styleId) {
        this.selectedStyleId = styleId != null ? styleId : "";
        AiProject project = AiProjectManager.getInstance().getActiveProject();
        if (project != null && project.getContext() != null) {
            project.getContext().setPreferredStyle(this.selectedStyleId);
        }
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

        AiSession session = getActiveSession();
        if (session == null) {
            session = AiProjectManager.getInstance().createSession("Thread");
        }

        // 첫 프롬프트 전송 시 세션 제목 자동 업데이트
        if (session.getMessageCount() <= 1) {
            String shortTitle = userPrompt.length() > 20 ? userPrompt.substring(0, 20).trim() + "…" : userPrompt.trim();
            session.setTitle(shortTitle);
        }

        // 1. 사용자 메시지 등록
        session.addMessage(AiChatMessage.user(userPrompt, selectedStyleId));

        // 2. Thinking 임시 메시지 추가
        session.addMessage(AiChatMessage.thinking(Text.translatable("gui.ai.chat.thinking").getString()));
        isProcessing = true;
        notifyChanged();

        // 3. 연속 대화 컨텍스트 구성
        StringBuilder fullPrompt = new StringBuilder();
        String lastContext = session.getLastGeneratedContext();
        if (lastContext != null && !lastContext.isBlank()) {
            fullPrompt.append("(context: ").append(lastContext).append(") ");
        }
        fullPrompt.append(userPrompt);

        // 4. 실제 명령어 전송
        CommandBuilder.sendAiCommand(selectedStyleId, fullPrompt.toString());
        session.setLastGeneratedContext(userPrompt);

        // 5. 완료 처리 및 응답 메시지 치환
        completeProcessing(Text.translatable("gui.ai.section.request_fmt", userPrompt).getString(), Collections.emptyList());

        // 히스토리 크기 제한
        List<AiChatMessage> msgs = new ArrayList<>(session.getMessages());
        while (msgs.size() > MAX_HISTORY_TURNS * 2 + 1) {
            msgs.remove(1);
        }
        session.setMessages(msgs);

        AiProjectManager.getInstance().saveToDisk();
        EditorState.get().showToast(Text.translatable("gui.panel.ai.started", userPrompt).getString(), false);
    }

    public synchronized void completeProcessing(String responseText, List<String> commands) {
        AiSession session = getActiveSession();
        if (session == null) return;

        List<AiChatMessage> msgs = new ArrayList<>(session.getMessages());
        int lastIdx = msgs.size() - 1;
        if (lastIdx >= 0 && msgs.get(lastIdx).isThinking) {
            msgs.set(lastIdx, AiChatMessage.assistant(responseText, commands));
        } else {
            msgs.add(AiChatMessage.assistant(responseText, commands));
        }
        session.setMessages(msgs);

        if (commands != null && !commands.isEmpty()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview.previewCommands(commands, null);
        }
        isProcessing = false;
        AiProjectManager.getInstance().saveToDisk();
        notifyChanged();
    }

    public synchronized void appendServerResponse(String serverMessage) {
        if (serverMessage == null || serverMessage.isBlank()) return;
        AiSession session = getActiveSession();
        if (session == null) return;

        String clean = serverMessage.replaceFirst("^(?:§[0-9a-fklmnorA-FK-NOR])*\\[AI]\\s*", "").trim();
        String extractedCmd = extractCommandCandidate(clean);
        List<AiChatMessage> msgs = new ArrayList<>(session.getMessages());
        if (extractedCmd != null && !msgs.isEmpty()) {
            int lastIdx = msgs.size() - 1;
            AiChatMessage prev = msgs.get(lastIdx);
            if (prev.role == AiChatMessage.Role.ASSISTANT && !prev.isThinking) {
                List<String> merged = new ArrayList<>(prev.commands);
                merged.add(extractedCmd);
                msgs.set(lastIdx, AiChatMessage.assistant(prev.content, merged));
                session.setMessages(msgs);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview.previewCommands(merged, null);
                AiProjectManager.getInstance().saveToDisk();
                notifyChanged();
                return;
            }
        }
        List<String> cmds = extractedCmd != null ? Collections.singletonList(extractedCmd) : Collections.emptyList();
        session.addMessage(AiChatMessage.assistant(serverMessage, cmds));
        if (!cmds.isEmpty()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview.previewCommands(cmds, null);
        }
        AiProjectManager.getInstance().saveToDisk();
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
        AiSession session = getActiveSession();
        if (session != null) {
            session.clearMessages();
            isProcessing = false;
            AiProjectManager.getInstance().saveToDisk();
            notifyChanged();
        }
    }
}
