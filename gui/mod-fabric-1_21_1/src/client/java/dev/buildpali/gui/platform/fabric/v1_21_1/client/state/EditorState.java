package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;

/**
 * 에디터 확장 기능 상태 싱글톤.
 *
 * <p>단일 책임 원칙(SRP)에 따라 세부 상태는 상위 서브클래스로 분리되어 관리됩니다:
 * <ul>
 *   <li>{@link EditorSettingsState}: 카메라, 빌딩, 지형, 3D 모델, AI, GPU 등 모달 환경설정</li>
 *   <li>{@link EditorSelectionState}: 선택 영역 좌표(Pos1/Pos2), 다중 선택, VoxelObject 바인딩</li>
 *   <li>{@link EditorToolState}: 브러시, 고스트 프리뷰, 메시 변형, 바이옴, 트리, 클립보드 도구</li>
 *   <li>{@link EditorState}: 작업 큐(Job Queue) 및 실행 히스토리 관리, 싱글톤 진입점</li>
 * </ul>
 * </p>
 */
public final class EditorState extends EditorToolState {

    private static final EditorState INSTANCE = new EditorState();
    private EditorState() {
        // into this instance: get() is still null while INSTANCE is being built
        EditorConfigPersistenceManager.ensureLoaded(this);
    }
    public static EditorState get() { return INSTANCE; }

    @Override
    public void setActiveVoxelObject(VoxelObject obj) {
        super.setActiveVoxelObject(obj);
        if (obj != null) {
            showToast(GuiText.tr("gui.state.voxel_active", obj.name(), obj.blockCount()).getString(), false);
        }
    }

    @Override
    public void clearSelection() {
        super.clearSelection();
        this.builderTool = "";
        SelectionGrabHandler.resetAllState();
        GhostPreviewRenderer.invalidateCache();
        // the blocks being dragged go with it; the clipboard stays, and so does what its paste preview shows
        ClipboardGhostStore.setBlocks(Map.of(), false);
    }

    // ── 작업 큐 (Job Queue) HUD ───────────────────────────
    private final ArrayDeque<String> jobQueue = new ArrayDeque<>();
    public String activeJob = "";
    public long   activeJobStartMs = 0;

    public void pushJob(String jobName) {
        jobQueue.addLast(jobName);
        if (activeJob.isEmpty()) advanceJob();
    }

    public void completeJob() {
        advanceJob();
    }

    private void advanceJob() {
        if (!jobQueue.isEmpty()) {
            activeJob        = jobQueue.pollFirst();
            activeJobStartMs = System.currentTimeMillis();
        } else {
            activeJob = "";
        }
    }

    public boolean hasActiveJob() { return !activeJob.isEmpty(); }

    public List<String> getPendingJobs() {
        return new ArrayList<>(jobQueue);
    }

    // ── 실행 히스토리 (서버 응답 기반) ───────────────────
    public record HistoryEntry(String description, int blockCount, long timeMs) {}

    private final ArrayDeque<HistoryEntry> executedHistory = new ArrayDeque<>();
    private static final int MAX_HISTORY = 50;

    /** 서버 응답으로 히스토리에 추가 */
    public void addHistory(String description, int blockCount) {
        executedHistory.addFirst(new HistoryEntry(description, blockCount, System.currentTimeMillis()));
        while (executedHistory.size() > MAX_HISTORY) executedHistory.removeLast();
    }

    public List<HistoryEntry> getHistory() {
        return new ArrayList<>(executedHistory);
    }

    public boolean hasHistory() { return !executedHistory.isEmpty(); }

    public void clearHistory() { executedHistory.clear(); }
}
