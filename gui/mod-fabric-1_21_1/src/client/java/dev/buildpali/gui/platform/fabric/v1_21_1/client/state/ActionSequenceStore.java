package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionCard;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionCategory;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionSequence;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

import java.util.List;

/**
 * 🎬 GUI 액션 시퀀스 및 매크로 저장소 (Fabric 위임 어댑터)
 *
 * <p>공통 모듈 {@link dev.buildpali.gui.common.macro.ActionSequenceStore}로 위임합니다.</p>
 */
public final class ActionSequenceStore {

    public static List<ActionSequence> getSequences() {
        return dev.buildpali.gui.common.macro.ActionSequenceStore.getSequences();
    }

    public static ActionSequence getActiveSequence() {
        return dev.buildpali.gui.common.macro.ActionSequenceStore.getActiveSequence();
    }

    public static void setActiveSequenceId(String id) {
        dev.buildpali.gui.common.macro.ActionSequenceStore.setActiveSequenceId(id);
    }

    public static ActionSequence createNewSequence(String name) {
        return dev.buildpali.gui.common.macro.ActionSequenceStore.createNewSequence(name);
    }

    public static void deleteSequence(String id) {
        dev.buildpali.gui.common.macro.ActionSequenceStore.deleteSequence(id);
    }

    public static boolean isRecording() {
        return dev.buildpali.gui.common.macro.ActionSequenceStore.isRecording();
    }

    public static void setRecording(boolean recording) {
        dev.buildpali.gui.common.macro.ActionSequenceStore.setRecording(recording);
    }

    public static void recordAction(ActionCategory category, String title, String detail, String command) {
        dev.buildpali.gui.common.macro.ActionSequenceStore.recordAction(category, title, detail, command);
    }

    public static boolean executeStep(ActionSequence seq, int stepIndex, BuildPaliOwoMainScreen screen) {
        if (screen == null) return false;
        return dev.buildpali.gui.common.macro.ActionSequenceStore.executeStep(seq, stepIndex, screen::sendPaletteCommand);
    }

    public static int executeAll(ActionSequence seq, BuildPaliOwoMainScreen screen) {
        if (screen == null) return 0;
        return dev.buildpali.gui.common.macro.ActionSequenceStore.executeAll(seq, screen::sendPaletteCommand);
    }

    private ActionSequenceStore() {}
}
