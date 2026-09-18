package dev.buildpali.gui.common.macro;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 🎬 GUI 액션 시퀀스 및 매크로 공통 저장소 (ActionSequenceStore)
 *
 * <p>CLI 텍스트 명령어의 단순 나열을 지양하고, 사용자가 읽기 쉽고 제어하기 쉬운
 * '시각적 액션 카드(Action Card)' 블록 단위로 건축 시퀀스를 보관하고 순차 재생합니다.</p>
 */
public final class ActionSequenceStore {

    public enum ActionCategory {
        CLIPBOARD("✂️", "클립보드", "#4A90E2"),
        TRANSFORM("🔄", "기하 변형", "#F5A623"),
        BLOCK_EDIT("🧱", "블록 편집", "#7ED321"),
        SELECTION("📦", "선택 영역", "#9013FE"),
        BRUSH("🖌️", "브러시", "#50E3C2"),
        CUSTOM("⚡", "사용자 정의", "#B8E986");

        public final String icon;
        public final String label;
        public final String colorHex;

        ActionCategory(String icon, String label, String colorHex) {
            this.icon = icon;
            this.label = label;
            this.colorHex = colorHex;
        }
    }

    public static class ActionCard {
        private final String id;
        private ActionCategory category;
        private String title;
        private String detail;
        private String command;
        private boolean enabled;

        public ActionCard(String id, ActionCategory category, String title, String detail, String command, boolean enabled) {
            this.id = id;
            this.category = category;
            this.title = title;
            this.detail = detail;
            this.command = command;
            this.enabled = enabled;
        }

        public String getId() { return id; }
        public ActionCategory getCategory() { return category; }
        public void setCategory(ActionCategory category) { this.category = category; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDetail() { return detail; }
        public void setDetail(String detail) { this.detail = detail; }
        public String getCommand() { return command; }
        public void setCommand(String command) { this.command = command; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class ActionSequence {
        private final String id;
        private String name;
        private String description;
        private final List<ActionCard> actions = new ArrayList<>();

        public ActionSequence(String id, String name, String description) {
            this.id = id;
            this.name = name;
            this.description = description;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public List<ActionCard> getActions() { return actions; }

        public void addAction(ActionCard card) { actions.add(card); }
        public void removeAction(int index) {
            if (index >= 0 && index < actions.size()) {
                actions.remove(index);
            }
        }

        public void moveUp(int index) {
            if (index > 0 && index < actions.size()) {
                Collections.swap(actions, index, index - 1);
            }
        }

        public void moveDown(int index) {
            if (index >= 0 && index < actions.size() - 1) {
                Collections.swap(actions, index, index + 1);
            }
        }
    }

    private static final List<ActionSequence> SEQUENCES = new CopyOnWriteArrayList<>();
    private static boolean isRecording = false;
    private static String activeSequenceId = null;

    static {
        initDefaultPresets();
    }

    public static synchronized void initDefaultPresets() {
        SEQUENCES.clear();

        // 프리셋 1: 4방향 회전 대칭 복사
        ActionSequence rot4 = new ActionSequence("preset_rot4", "성벽/타워 4방향 대칭 복제", "선택된 건축물을 90도씩 3번 회전하며 대칭으로 배치합니다.");
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.CLIPBOARD, "클립보드 복사", "현재 선택 영역을 기준점으로 복사", "/bp clip copy", true));
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.TRANSFORM, "Y축 90° 회전", "클립보드 90도 회전", "/bp clip rotate 90", true));
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.CLIPBOARD, "공기 제외 붙여넣기", "회전된 구조물 붙여넣기 (1/3)", "/bp clip paste -a", true));
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.TRANSFORM, "Y축 90° 회전", "클립보드 90도 추가 회전", "/bp clip rotate 90", true));
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.CLIPBOARD, "공기 제외 붙여넣기", "회전된 구조물 붙여넣기 (2/3)", "/bp clip paste -a", true));
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.TRANSFORM, "Y축 90° 회전", "클립보드 90도 최종 회전", "/bp clip rotate 90", true));
        rot4.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.CLIPBOARD, "공기 제외 붙여넣기", "회전된 구조물 붙여넣기 (3/3)", "/bp clip paste -a", true));
        SEQUENCES.add(rot4);

        // 프리셋 2: 벽면 자연 노후화 (Wall Weathering)
        ActionSequence weather = new ActionSequence("preset_weather", "석재 성벽 자연 노후화", "매끄러운 돌 벽돌을 이끼 및 금간 돌 벽돌로 자연스럽게 치환합니다.");
        weather.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.BLOCK_EDIT, "이끼 낀 석재 벽돌 치환", "하단부 25% 비율로 이끼 추가", "/bp edit replace stone_bricks 25%mossy_stone_bricks,75%stone_bricks", true));
        weather.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.BLOCK_EDIT, "금간 석재 벽돌 치환", "중앙부 15% 비율로 균열 효과", "/bp edit replace stone_bricks 15%cracked_stone_bricks,85%stone_bricks", true));
        weather.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.BLOCK_EDIT, "외곽선 음영 추가", "노출 표면에 거친 안산암 포인트", "/bp edit replace stone 30%andesite,70%stone", true));
        SEQUENCES.add(weather);

        // 프리셋 3: 도로 세그먼트 생성 & 가로등 스트라이드
        ActionSequence road = new ActionSequence("preset_road", "포장 도로 & 가로등 스트라이드", "회색 콘크리트 도로를 채우고 선택 영역을 전방으로 이동합니다.");
        road.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.BLOCK_EDIT, "도로 포장 채우기", "회색 콘크리트 및 안산암 혼합 채우기", "/bp edit set 70%gray_concrete,30%polished_andesite", true));
        road.addAction(new ActionCard(UUID.randomUUID().toString(), ActionCategory.SELECTION, "선택 영역 전방 10블록 이동", "다음 도로 구획으로 전진", "/bp sel shift 10 north", true));
        SEQUENCES.add(road);

        activeSequenceId = rot4.getId();
        isRecording = false;
    }

    public static List<ActionSequence> getSequences() {
        return SEQUENCES;
    }

    public static ActionSequence getActiveSequence() {
        for (ActionSequence seq : SEQUENCES) {
            if (seq.getId().equals(activeSequenceId)) return seq;
        }
        return SEQUENCES.isEmpty() ? null : SEQUENCES.get(0);
    }

    public static void setActiveSequenceId(String id) {
        activeSequenceId = id;
    }

    public static ActionSequence createNewSequence(String name) {
        ActionSequence seq = new ActionSequence(UUID.randomUUID().toString(), name, "새로 생성된 사용자 정의 액션 시퀀스");
        SEQUENCES.add(seq);
        activeSequenceId = seq.getId();
        return seq;
    }

    public static void deleteSequence(String id) {
        SEQUENCES.removeIf(seq -> seq.getId().equals(id));
        if (activeSequenceId != null && activeSequenceId.equals(id)) {
            activeSequenceId = SEQUENCES.isEmpty() ? null : SEQUENCES.get(0).getId();
        }
    }

    public static boolean isRecording() {
        return isRecording;
    }

    public static void setRecording(boolean recording) {
        isRecording = recording;
    }

    public static void recordAction(ActionCategory category, String title, String detail, String command) {
        if (!isRecording) return;
        ActionSequence active = getActiveSequence();
        if (active == null) {
            active = createNewSequence("녹화된 시퀀스 #" + (SEQUENCES.size() + 1));
        }
        active.addAction(new ActionCard(UUID.randomUUID().toString(), category, title, detail, command, true));
    }

    public static boolean executeStep(ActionSequence seq, int stepIndex, Consumer<String> commandDispatcher) {
        if (seq == null || commandDispatcher == null || stepIndex < 0 || stepIndex >= seq.getActions().size()) return false;
        ActionCard card = seq.getActions().get(stepIndex);
        if (!card.isEnabled()) return false;
        commandDispatcher.accept(card.getCommand());
        return true;
    }

    public static int executeAll(ActionSequence seq, Consumer<String> commandDispatcher) {
        if (seq == null || commandDispatcher == null) return 0;
        int count = 0;
        for (ActionCard card : seq.getActions()) {
            if (card.isEnabled()) {
                commandDispatcher.accept(card.getCommand());
                count++;
            }
        }
        return count;
    }

    private ActionSequenceStore() {}
}
