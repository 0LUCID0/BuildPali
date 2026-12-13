package dev.buildpali.gui.common.macro;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 *  GUI 액션 시퀀스 및 매크로 공통 저장소 (ActionSequenceStore)
 *
 * <p>CLI 텍스트 명령어의 단순 나열을 지양하고, 사용자가 읽기 쉽고 제어하기 쉬운
 * '시각적 액션 카드(Action Card)' 블록 단위로 건축 시퀀스를 보관하고 순차 재생합니다.</p>
 */
/*
 * Names, descriptions and card titles it makes itself are lang keys ("key|value" when a number goes in), shown
 * translated by the GUI (GuiText.label); what the player types is stored and shown as it is.
 */
public final class ActionSequenceStore {

    public enum ActionCategory {
        CLIPBOARD("CLIP", "gui.action_studio.category.clipboard", "#4A90E2"),
        TRANSFORM("XFM", "gui.action_studio.category.transform", "#F5A623"),
        BLOCK_EDIT("BLK", "gui.action_studio.category.block_edit", "#7ED321"),
        SELECTION("SEL", "gui.action_studio.category.selection", "#9013FE"),
        BRUSH("BRS", "gui.action_studio.category.brush", "#50E3C2"),
        CUSTOM("CMD", "gui.action_studio.category.custom", "#B8E986");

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

        private int stepCursor = 0;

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

        public int getStepCursor() {
            return actions.isEmpty() ? 0 : Math.floorMod(stepCursor, actions.size());
        }

        public void setStepCursor(int cursor) {
            this.stepCursor = actions.isEmpty() ? 0 : Math.floorMod(cursor, actions.size());
        }

        public int advanceStepCursor() {
            if (actions.isEmpty()) return 0;
            int current = getStepCursor();
            stepCursor = (current + 1) % actions.size();
            return current;
        }

        public void addAction(ActionCard card) { actions.add(card); }
        public void removeAction(int index) {
            if (index >= 0 && index < actions.size()) {
                actions.remove(index);
                stepCursor = actions.isEmpty() ? 0 : Math.min(stepCursor, actions.size() - 1);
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
    private static volatile boolean isReplaying = false;
    private static String activeSequenceId = null;

    static {
        initDefaultPresets();
    }

    public static synchronized void initDefaultPresets() {
        SEQUENCES.clear();
        ActionSequence userSeq = new ActionSequence("user_seq_1", "gui.action_studio.my_seq", "gui.action_studio.new_seq_desc");
        SEQUENCES.add(userSeq);
        activeSequenceId = userSeq.getId();
        isRecording = false;
        isReplaying = false;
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
        ActionSequence seq = new ActionSequence(UUID.randomUUID().toString(), name, "gui.action_studio.new_seq_desc");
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
        if (!isRecording || isReplaying) return;
        ActionSequence active = getActiveSequence();
        if (active == null) {
            active = createNewSequence("gui.action_studio.recorded_name|" + (SEQUENCES.size() + 1));
        }
        active.addAction(new ActionCard(UUID.randomUUID().toString(), category, title, detail, command, true));
    }

    /**
     * Records a raw {@code /bp} command sent while recording is active (ignoring internal status/list queries).
     */
    public static void recordBpCommand(String rawCommand) {
        if (!isRecording || isReplaying || rawCommand == null) return;
        String bare = rawCommand.trim();
        if (bare.startsWith("/")) bare = bare.substring(1).trim();
        if (bare.startsWith("bp ")) bare = bare.substring(3).trim();
        if (bare.isEmpty()) return;

        String lower = bare.toLowerCase(Locale.ROOT);
        if (lower.startsWith("job ") || lower.startsWith("system ") || lower.startsWith("history find")
                || lower.equals("selection info") || lower.equals("world biome list")) {
            return;
        }

        ActionCategory cat;
        if (lower.startsWith("clipboard ") || lower.startsWith("schematic ")) {
            cat = lower.contains("rotate") || lower.contains("flip") ? ActionCategory.TRANSFORM : ActionCategory.CLIPBOARD;
        } else if (lower.startsWith("selection ")) {
            cat = ActionCategory.SELECTION;
        } else if (lower.startsWith("tool brush ") || lower.startsWith("brush ")
                || lower.matches("generate (sphere|cuboid|cylinder|pyramid|cone|torus|dome|ellipsoid|circle)\\b.*")) {
            cat = ActionCategory.BRUSH;
        } else if (lower.startsWith("edit ") || lower.startsWith("generate ")) {
            cat = ActionCategory.BLOCK_EDIT;
        } else {
            cat = ActionCategory.CUSTOM;
        }

        String[] parts = bare.split("\\s+", 3);
        String title = parts.length >= 2 ? (parts[0] + " " + parts[1]) : parts[0];
        String detail = parts.length >= 3 ? parts[2] : bare;
        recordAction(cat, title, detail, "/bp " + bare);
    }

    /**
     * Exports a list of AI-generated build commands into a dedicated {@link ActionSequence}
     * and sets it as the active sequence in the Action Sequencer.
     */
    public static ActionSequence exportAiPlan(String planName, List<String> commands) {
        if (commands == null || commands.isEmpty()) return getActiveSequence();
        String titleName = (planName == null || planName.isBlank()) ? "AI Build Plan" : planName;
        ActionSequence seq = createNewSequence(titleName);
        for (String raw : commands) {
            if (raw == null || raw.isBlank()) continue;
            String bare = raw.trim();
            if (bare.startsWith("/")) bare = bare.substring(1).trim();
            if (bare.startsWith("bp ")) bare = bare.substring(3).trim();
            if (bare.isEmpty()) continue;

            String lower = bare.toLowerCase(Locale.ROOT);
            ActionCategory cat;
            if (lower.startsWith("clipboard ") || lower.startsWith("schematic ")) {
                cat = lower.contains("rotate") || lower.contains("flip") ? ActionCategory.TRANSFORM : ActionCategory.CLIPBOARD;
            } else if (lower.startsWith("selection ")) {
                cat = ActionCategory.SELECTION;
            } else if (lower.startsWith("tool brush ") || lower.startsWith("brush ")
                || lower.matches("generate (sphere|cuboid|cylinder|pyramid|cone|torus|dome|ellipsoid|circle)\\b.*")) {
                cat = ActionCategory.BRUSH;
            } else if (lower.startsWith("edit ") || lower.startsWith("generate ")) {
                cat = ActionCategory.BLOCK_EDIT;
            } else {
                cat = ActionCategory.CUSTOM;
            }

            String[] parts = bare.split("\\s+", 3);
            String cardTitle = parts.length >= 2 ? (parts[0] + " " + parts[1]) : parts[0];
            String cardDetail = parts.length >= 3 ? parts[2] : bare;
            String fullCmd = raw.trim().startsWith("/") ? raw.trim() : ("/" + raw.trim());
            seq.addAction(new ActionCard(UUID.randomUUID().toString(), cat, cardTitle, cardDetail, fullCmd, true));
        }
        return seq;
    }


    /**
     * Records a structured C2S editor operation ({@code set}, {@code replace}, {@code copy}, {@code rotate}, etc.)
     * as a replayable {@code /bp} action card when recording is active.
     */
    public static void recordEditorOp(String opId, String arg, int amount, String dir, String mask) {
        if (!isRecording || isReplaying || opId == null || opId.isEmpty()) return;
        String a = arg == null ? "" : arg.trim();
        String d = dir == null ? "" : dir.trim();
        String m = mask == null ? "" : mask.trim();

        switch (opId) {
            case "set" -> recordAction(ActionCategory.BLOCK_EDIT, "edit set", a, "/bp edit set " + a);
            case "replace" -> recordAction(ActionCategory.BLOCK_EDIT, "edit replace", m + " → " + a, "/bp edit replace " + m + " " + a);
            case "overlay" -> recordAction(ActionCategory.BLOCK_EDIT, "edit overlay", a, "/bp edit overlay " + a);
            case "naturalize" -> recordAction(ActionCategory.BLOCK_EDIT, "edit naturalize", "", "/bp edit naturalize");
            case "hollow" -> recordAction(ActionCategory.BLOCK_EDIT, "edit hollow", String.valueOf(amount), "/bp edit hollow " + amount);
            case "walls" -> recordAction(ActionCategory.BLOCK_EDIT, "edit walls", a, "/bp edit walls " + a);
            case "faces" -> recordAction(ActionCategory.BLOCK_EDIT, "edit faces", a, "/bp edit faces " + a);
            case "smooth" -> recordAction(ActionCategory.BLOCK_EDIT, "edit smooth", "×" + amount, "/bp edit smooth " + amount);
            case "deform" -> recordAction(ActionCategory.TRANSFORM, "edit deform", a, "/bp edit deform " + a);
            case "stack" -> recordAction(ActionCategory.TRANSFORM, "edit stack", amount + (d.isEmpty() ? "" : " " + d),
                    "/bp edit stack " + amount + (d.isEmpty() ? "" : " " + d));
            case "move" -> recordAction(ActionCategory.TRANSFORM, "edit move", amount + (d.isEmpty() ? "" : " " + d),
                    "/bp edit move " + amount + (d.isEmpty() ? "" : " " + d));
            case "copy" -> recordAction(ActionCategory.CLIPBOARD, "gui.action_studio.card.copy", "", "/bp clipboard copy");
            case "cut" -> recordAction(ActionCategory.CLIPBOARD, "clipboard cut", "", "/bp clipboard cut");
            case "paste" -> recordAction(ActionCategory.CLIPBOARD, "clipboard paste", "", "/bp clipboard paste");
            case "rotate" -> recordAction(ActionCategory.TRANSFORM, "gui.action_studio.card.rotate90", amount + "°", "/bp clipboard rotate " + amount);
            case "flip" -> recordAction(ActionCategory.TRANSFORM, "clipboard flip", d, "/bp clipboard flip" + (d.isEmpty() ? "" : " " + d));
            case "expand" -> recordAction(ActionCategory.SELECTION, "selection expand", amount + (d.isEmpty() ? "" : " " + d),
                    "/bp selection expand " + amount + (d.isEmpty() ? "" : " " + d));
            case "contract" -> recordAction(ActionCategory.SELECTION, "selection contract", amount + (d.isEmpty() ? "" : " " + d),
                    "/bp selection contract " + amount + (d.isEmpty() ? "" : " " + d));
            case "sel_clear" -> recordAction(ActionCategory.SELECTION, "selection clear", "", "/bp selection clear");
            case "sel_shift" -> recordAction(ActionCategory.SELECTION, "selection shift", amount + (d.isEmpty() ? "" : " " + d),
                    "/bp selection shift " + amount + (d.isEmpty() ? "" : " " + d));
            default -> {}
        }
    }

    public static boolean executeStep(ActionSequence seq, int stepIndex, Consumer<String> commandDispatcher) {
        if (seq == null || commandDispatcher == null || stepIndex < 0 || stepIndex >= seq.getActions().size()) return false;
        ActionCard card = seq.getActions().get(stepIndex);
        if (!card.isEnabled()) return false;
        boolean prev = isReplaying;
        isReplaying = true;
        try {
            commandDispatcher.accept(card.getCommand());
        } finally {
            isReplaying = prev;
        }
        return true;
    }

    public static int executeAll(ActionSequence seq, Consumer<String> commandDispatcher) {
        if (seq == null || commandDispatcher == null) return 0;
        int count = 0;
        boolean prev = isReplaying;
        isReplaying = true;
        try {
            for (ActionCard card : seq.getActions()) {
                if (card.isEnabled()) {
                    commandDispatcher.accept(card.getCommand());
                    count++;
                }
            }
        } finally {
            isReplaying = prev;
        }
        return count;
    }

    private ActionSequenceStore() {}
}
