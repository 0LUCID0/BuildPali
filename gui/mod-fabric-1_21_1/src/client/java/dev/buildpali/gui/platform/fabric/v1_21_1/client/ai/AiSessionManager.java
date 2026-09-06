package dev.buildpali.gui.platform.fabric.v1_21_1.client.ai;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 🧠 AI 코파일럿 멀티턴 대화 세션 및 6대 건축 스타일 템플릿 매니저 (AiSessionManager)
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

    public static final List<StylePreset> PRESETS = List.of(
        new StylePreset("medieval", "🏰 중세 성채", "중세 고딕 양식의 석재와 목재, 뾰족한 아치 지붕 스타일로"),
        new StylePreset("oriental", "⛩️ 동양 가옥", "동양 전통 한옥/기와 양식의 처마 곡선과 붉은 기둥 스타일로"),
        new StylePreset("cyberpunk", "🏙️ 사이버펑크", "사이버펑크 네온 조명과 어두운 콘크리트, 미래지향적 블록 배합으로"),
        new StylePreset("fantasy", "🌿 요정 나무집", "판타지 엘프 요정의 거대한 신비로운 나무와 덩굴, 발광 블록 스타일로"),
        new StylePreset("greek", "🏛️ 그리스 신전", "고대 그리스 로마 양식의 매끄러운 석영 기둥과 대리석 바닥 스타일로"),
        new StylePreset("modern", "🏡 모던 하우스", "모던 미니멀리즘 건축 양식의 넓은 통유리와 콘크리트 테라스 스타일로")
    );

    private final List<AiChatMessage> messages = new ArrayList<>();
    private String selectedStyleId = "medieval";
    private String lastGeneratedContext = null;

    private AiSessionManager() {
        messages.add(AiChatMessage.system("BuildPali AI 코파일럿이 준비되었습니다. 건축 프롬프트를 입력하세요."));
    }

    public static AiSessionManager getInstance() {
        return INSTANCE;
    }

    public List<AiChatMessage> getMessages() {
        return Collections.unmodifiableList(new ArrayList<>(messages));
    }

    public String getSelectedStyleId() {
        return selectedStyleId;
    }

    public void setSelectedStyleId(String styleId) {
        this.selectedStyleId = styleId;
    }

    public void submitPrompt(String userPrompt) {
        if (userPrompt == null || userPrompt.isBlank()) return;

        String styleName = getStyleName(selectedStyleId);
        messages.add(AiChatMessage.user(userPrompt, styleName));

        // 연속 대화 컨텍스트 구성
        StringBuilder fullPrompt = new StringBuilder();
        StylePreset preset = getPreset(selectedStyleId);
        if (preset != null) {
            fullPrompt.append("[").append(preset.promptAugmentation).append("] ");
        }

        // 이전 결과가 있으면 연속 수정 문맥 주입
        if (lastGeneratedContext != null && !lastGeneratedContext.isBlank()) {
            fullPrompt.append("(이전 작업 문맥: ").append(lastGeneratedContext).append(") ");
        }
        fullPrompt.append(userPrompt);

        // 명령 전송
        CommandBuilder.sendAiCommand(selectedStyleId, fullPrompt.toString());

        // 어시스턴트 응답 기록
        messages.add(AiChatMessage.assistant("'" + userPrompt + "' 명령을 생성 중입니다..."));
        lastGeneratedContext = userPrompt;

        // 히스토리 크기 제한
        while (messages.size() > MAX_HISTORY_TURNS * 2 + 1) {
            messages.remove(1); // 시스템 메시지(0번) 제외하고 오래된 메시지 삭제
        }

        EditorState.get().showToast("🤖 AI 건축 생성 시작: " + userPrompt, false);
    }

    public void clearHistory() {
        messages.clear();
        lastGeneratedContext = null;
        messages.add(AiChatMessage.system("대화 세션 히스토리가 초기화되었습니다."));
    }

    private StylePreset getPreset(String id) {
        for (StylePreset p : PRESETS) {
            if (p.id.equalsIgnoreCase(id)) return p;
        }
        return null;
    }

    private String getStyleName(String id) {
        StylePreset p = getPreset(id);
        return p != null ? p.name : "일반";
    }
}
