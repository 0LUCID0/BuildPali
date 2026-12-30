package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import dev.buildpali.gui.common.ai.AiChatMessage;
import dev.buildpali.gui.common.ai.AiChatTurnReducer;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProject;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProjectManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiSession;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AI 코파일럿 멀티턴 대화 세션 매니저 (AiSessionManager).
 * 최신 현대 에이전트 프로젝트 아키텍처(AiProjectManager)의 활성 세션(AiSession)과 실시간 양방향 브릿지 역할을 수행합니다.
 */
public final class AiSessionManager {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai");

    private static final AiSessionManager INSTANCE = new AiSessionManager();
    private static final int MAX_HISTORY_TURNS = 20;

    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private String selectedStyleId = "";
    private boolean isProcessing = false;
    private volatile boolean structuredProtocolActive = false;

    private AiSessionManager() {
        // AiProjectManager 변경 시 세션 리스너 자동 전파
        AiProjectManager.getInstance().addListener(this::notifyChanged);
    }

    public static AiSessionManager getInstance() {
        return INSTANCE;
    }

    /**
     * Called (through {@code CoreEditorView}) when
     * an {@code AiChatEventPayload} arrives from the server.
     */
    public static void onStructuredEvent(String turnId,
                                         String kind,
                                         String text,
                                         List<String> commands,
                                         int current,
                                         int total,
                                         boolean pendingApproval,
                                         String jobId) {
        INSTANCE.handleStructuredEvent(turnId, kind, text, commands, current, total, pendingApproval, jobId);
    }

    public boolean isStructuredProtocolActive() {
        return structuredProtocolActive;
    }

    public synchronized void resetConnectionState() {
        structuredProtocolActive = false;
        isProcessing = false;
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

        // 2. Thinking 임시 메시지 추가 (실제 LLM 응답이 도착할 때까지 유지)
        String pendingTurnId = "pending_" + System.currentTimeMillis();
        session.addMessage(AiChatMessage.thinking(Text.translatable("gui.ai.chat.thinking").getString(), pendingTurnId));

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null || mc.getNetworkHandler() == null) {
            List<AiChatMessage> msgs = new ArrayList<>(session.getMessages());
            AiChatMessage errCard = AiChatMessage.assistantTurn(
                    pendingTurnId,
                    Text.translatable("gui.ai.chat.not_connected").getString(),
                    null, Collections.emptyList(), false, null, null,
                    null, 0, 0, true, false
            );
            if (!msgs.isEmpty() && msgs.get(msgs.size() - 1).isThinking) {
                msgs.set(msgs.size() - 1, errCard);
            } else {
                msgs.add(errCard);
            }
            session.setMessages(msgs);
            isProcessing = false;
            trimHistory(session);
            AiProjectManager.getInstance().saveToDisk();
            notifyChanged();
            return;
        }

        isProcessing = true;
        trimHistory(session);
        AiProjectManager.getInstance().saveToDisk();
        notifyChanged();

        // 3. 실제 명령어 전송 (서버 AiSession이 대화 맥락을 직접 유지)
        CommandBuilder.sendAiCommand(selectedStyleId, userPrompt);
        session.setLastGeneratedContext(userPrompt);
        EditorState.get().showToast(Text.translatable("gui.panel.ai.started", userPrompt).getString(), false);
    }

    public synchronized void handleStructuredEvent(String turnId,
                                                     String kind,
                                                     String text,
                                                     List<String> commands,
                                                     int current,
                                                     int total,
                                                     boolean pendingApproval,
                                                     String jobId) {
        structuredProtocolActive = true;
        AiSession session = getActiveSession();
        if (session == null) {
            session = AiProjectManager.getInstance().createSession("Thread");
        }
        AiChatTurnReducer.ReductionResult result = AiChatTurnReducer.applyStructuredEvent(
                session.getMessages(), turnId, kind, text, commands, current, total, pendingApproval, jobId
        );
        session.setMessages(result.messages());
        trimHistory(session);
        isProcessing = result.stillProcessing();
        if (!result.previewCommands().isEmpty()) {
            AiStructureGhostPreview.previewCommands(result.previewCommands(), null);
        }
        if (result.shouldPersist()) {
            AiProjectManager.getInstance().saveToDisk();
        }
        notifyChanged();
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
            AiStructureGhostPreview.previewCommands(commands, null);
        }
        isProcessing = false;
        AiProjectManager.getInstance().saveToDisk();
        notifyChanged();
    }

    public synchronized void appendServerResponse(String serverMessage) {
        if (structuredProtocolActive || serverMessage == null || serverMessage.isBlank()) return;
        AiSession session = getActiveSession();
        if (session == null) return;

        AiChatTurnReducer.ReductionResult result = AiChatTurnReducer.applyLegacyServerLine(
                session.getMessages(), serverMessage
        );
        if (result.messages().equals(session.getMessages())) {
            return;
        }
        session.setMessages(result.messages());
        trimHistory(session);
        isProcessing = result.stillProcessing();
        if (!result.previewCommands().isEmpty()) {
            AiStructureGhostPreview.previewCommands(result.previewCommands(), null);
        }
        if (result.shouldPersist()) {
            AiProjectManager.getInstance().saveToDisk();
        }
        notifyChanged();
    }

    private static void trimHistory(AiSession session) {
        List<AiChatMessage> msgs = new ArrayList<>(session.getMessages());
        while (msgs.size() > MAX_HISTORY_TURNS * 2 + 1) {
            msgs.remove(1);
        }
        session.setMessages(msgs);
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
