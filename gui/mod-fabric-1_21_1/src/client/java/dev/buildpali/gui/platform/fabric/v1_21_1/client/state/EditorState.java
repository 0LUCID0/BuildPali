package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ClickInteractionHandler;
import net.minecraft.util.math.BlockPos;

/**
 * 에디터 확장 기능 상태 싱글톤.
 *
 * <p>RegionInfo HUD, 미러 모드, 스포이드, 기즈모, 브러시,
 * 작업 큐, 히스토리 등 BuildPali 에디터의 공유 상태를 관리한다.</p>
 */
public final class EditorState {

    private static final EditorState INSTANCE = new EditorState();
    private EditorState() {}
    public static EditorState get() { return INSTANCE; }

    // ── 선택 영역 HUD ───────────────────────────────────
    public boolean showSelectionHud = true;
    public boolean showGizmo = true; // 3D selection gizmo overlay
    /** 화면 좌하단 히스토리 타임라인 오버레이 표시 여부 (Phase C-3). */
    public boolean showHistoryTimeline = true;
    public String  selectionSize    = "";
    public String  pos1             = "";
    public String  pos2             = "";
    public boolean hasSelection     = false;

    /** 3D 박스 렌더링용 블록 좌표 */
    public BlockPos selectionPos1   = null;
    public BlockPos selectionPos2   = null;

    // ── VoxelObject 객체화 ────────────────────────────────
    public dev.buildpali.api.object.VoxelObject activeVoxelObject = null;

    public void setActiveVoxelObject(dev.buildpali.api.object.VoxelObject obj) {
        this.activeVoxelObject = obj;
        if (obj != null) {
            showToast("§fVoxelObject 활성: §b" + obj.name() + " §7(" + obj.blockCount() + "블록)", false);
        }
    }

    public void clearActiveVoxelObject() {
        this.activeVoxelObject = null;
    }

    public void updateSelection(String size, String p1, String p2) {
        this.selectionSize = size != null ? size : "";
        this.pos1          = p1   != null ? p1   : "";
        this.pos2          = p2   != null ? p2   : "";
        this.hasSelection  = !selectionSize.isEmpty();
        // pos1/pos2 문자열에서 BlockPos 파싱 (예: "100, 64, 200")
        this.selectionPos1 = parseBlockPos(p1);
        this.selectionPos2 = parseBlockPos(p2);
    }

    public void updatePos1(BlockPos pos) {
        this.selectionPos1 = pos;
        this.pos1          = pos != null ? pos.getX() + ", " + pos.getY() + ", " + pos.getZ() : "";
    }

    public void updatePos2(BlockPos pos) {
        this.selectionPos2 = pos;
        this.pos2          = pos != null ? pos.getX() + ", " + pos.getY() + ", " + pos.getZ() : "";
        if (selectionPos1 != null && selectionPos2 != null) {
            int dx = Math.abs(selectionPos2.getX() - selectionPos1.getX()) + 1;
            int dy = Math.abs(selectionPos2.getY() - selectionPos1.getY()) + 1;
            int dz = Math.abs(selectionPos2.getZ() - selectionPos1.getZ()) + 1;
            this.selectionSize = dx + " × " + dy + " × " + dz + " (" + (dx*dy*dz) + "블록)";
            this.hasSelection = true;
        }
    }

    public void clearSelection() {
        selectionSize = ""; pos1 = ""; pos2 = "";
        selectionPos1 = null; selectionPos2 = null;
        hasSelection = false;
    }

    private static BlockPos parseBlockPos(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            String[] parts = s.trim().split("[,\\s]+");
            if (parts.length >= 3) {
                return new BlockPos(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()));
            }
        } catch (NumberFormatException ignored) {}
        return null;
    }

    // ── 미러 모드 ───────────────────────────────────────
    public boolean mirrorX = false;
    public boolean mirrorY = false;
    public boolean mirrorZ = false;
    public boolean previewEnabled = true;
    public boolean autoSave = true;
    public int speedTenths = 10;
    public GizmoRenderStyle gizmoRenderStyle = GizmoRenderStyle.ARROW;
    public OverlapResolutionPolicy overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

    public enum GizmoRenderStyle {
        ARROW,
        VOXEL
    }

    public enum OverlapResolutionPolicy {
        ASK,
        ALWAYS_ALLOW,
        ALWAYS_CANCEL
    }
    public boolean anyMirror() { return mirrorX || mirrorY || mirrorZ; }
    public String mirrorSummary() {
        StringBuilder sb = new StringBuilder();
        if (mirrorX) sb.append("X ");
        if (mirrorY) sb.append("Y ");
        if (mirrorZ) sb.append("Z ");
        return sb.toString().trim();
    }
    public void toggleMirrorX() { mirrorX = !mirrorX; }
    public void toggleMirrorY() { mirrorY = !mirrorY; }
    public void toggleMirrorZ() { mirrorZ = !mirrorZ; }

    // ── 스포이드 ────────────────────────────────────────
    public boolean eyedropperActive = false;
    public String  eyedropBlock     = "";
    public int     eyedropTargetSlot = 0;

    // ── 기즈모 ──────────────────────────────────────────
    // showGizmo declared at top of class

    // ── 지형 & 노이즈 (Terrain & Noise) ───────────────────
    public double hydraulicErosionIntensity = 0.65; // 0.0 ~ 1.0 (65%)
    public int    seaLevelY                 = 63;   // Y=63 (Minecraft Datum Sea Level)

    // ── 라디얼 메뉴 ─────────────────────────────────────
    public boolean radialOpen = false;

    // ── 토스트 알림 ─────────────────────────────────────
    public String  toastMessage   = "";
    public long    toastExpireMs  = 0;
    public boolean toastIsError   = false;

    public void showToast(String msg, boolean error) {
        toastMessage  = msg;
        toastExpireMs = System.currentTimeMillis() + 2500;
        toastIsError  = error;
    }

    public boolean toastActive() {
        return !toastMessage.isEmpty() && System.currentTimeMillis() < toastExpireMs;
    }

    // ── 도형 프리뷰 (주황 바운딩 박스) ───────────────────
    /** 도형 프리뷰 활성 여부 */
    public boolean shapePreviewActive    = false;
    public int     shapePreviewRadius    = 5;
    /** 높이 파라미터 (cylinder, cone, ellipsoid 등) */
    public double  shapePreviewHeight    = 10.0;
    public String  shapePreviewType      = "sphere";
    public String  shapePreviewMaterial  = "stone";

    /**
     * AXIOM 스타일 도구 활성화.
     * 파라미터를 저장하고 고스트 프리뷰를 켠다.
     * 플레이어가 3D 월드에서 좌클릭하면 해당 위치에 배치된다.
     */
    public void activateShapeTool(String type, String material, double radius, double height) {
        this.shapePreviewType     = type;
        this.shapePreviewMaterial = material;
        this.shapePreviewRadius   = Math.max(1, (int) radius);
        this.shapePreviewHeight   = height;
        this.shapePreviewActive   = true;
        this.activeTool           = "shape";
        showToast("§f도형 도구 활성 — §a월드 좌클릭으로 배치", false);
    }

    /** 도형 도구 비활성화 */
    public void deactivateShapeTool() {
        this.shapePreviewActive = false;
        if ("shape".equals(this.activeTool)) this.activeTool = "";
        showToast("§7도형 도구 비활성화", false);
    }

    // ── Selection Pos 지정 도구 (AXIOM 스타일) ─────────────
    /**
     * 선택 영역 Pos1/Pos2 크로스헤어 지정 도구 활성 여부.
     * true 이면 {@link GhostBlockRenderer} 가 크로스헤어 위치에 단일 고스트 큐브를
     * 그려 배치될 위치를 시각화하고, {@link ClickInteractionHandler} 가 좌클릭을
     * 소비하여 {@code sel hpos1} 또는 {@code sel hpos2} 명령을 실행한 뒤 도구를
     * 자동 비활성화한다. 기존 즉시-실행 버튼(§7HPos1/HPos2§r) 과 병존한다.
     */
    public boolean selectionPosToolActive = false;
    /** 지정 대상: 1 또는 2 */
    public int selectionPosToolIndex = 1;

    /**
     * AXIOM 스타일 선택 pos 지정 도구 활성화.
     * @param posIndex 1(Pos1) 또는 2(Pos2)
     */
    public void activateSelectionPosTool(int posIndex) {
        this.selectionPosToolActive = true;
        this.selectionPosToolIndex  = (posIndex == 2) ? 2 : 1;
        this.activeTool             = "sel_pos" + this.selectionPosToolIndex;
        showToast("§f선택 Pos" + this.selectionPosToolIndex
            + " 지정 활성 — §a월드 좌클릭으로 확정 §7(ESC 취소)", false);
    }

    /** 선택 pos 지정 도구 비활성화. */
    public void deactivateSelectionPosTool() {
        this.selectionPosToolActive = false;
        if (this.activeTool != null && this.activeTool.startsWith("sel_pos")) {
            this.activeTool = "";
        }
    }

    // ── Terrain Mesh Deform AXIOM 도구 ────────────────────
    /**
     * 활성 시 크로스헤어 위치에 반경 원({@link BrushCircleRenderer})이 그려지고
     * 좌클릭({@link ClickInteractionHandler}) 시 {@code gen deform} 명령이
     * 실행된다. 명령 실행 후 도구는 활성 유지되어 연속 사용 가능,
     * ESC 또는 재클릭으로 비활성.
     */
    public boolean meshDeformToolActive = false;
    public String  meshDeformOp        = "raise";     // raise / lower / smooth / spike / flatten
    public int     meshDeformRadius    = 5;
    public double  meshDeformStrength  = 3.0;
    public String  meshDeformFalloff   = "cosine";    // cosine / gaussian / linear / sharp
    public String  meshDeformMaterial  = "stone";

    /** Mesh deform 도구 활성화 — brush 프리뷰 인프라 재사용 위해 brushActive/Radius/Type 도 세팅. */
    public void activateMeshDeformTool(String op, int radius, double strength,
                                       String falloff, String material) {
        this.meshDeformOp       = op == null ? "raise" : op;
        this.meshDeformRadius   = Math.max(1, radius);
        this.meshDeformStrength = strength;
        this.meshDeformFalloff  = falloff == null ? "cosine" : falloff;
        this.meshDeformMaterial = material == null ? "stone" : material;
        this.meshDeformToolActive = true;
        // Brush 프리뷰 원 재사용 (BrushCircleRenderer 는 brushActive/brushType/brushRadius 기반)
        this.brushActive = true;
        this.brushRadius = this.meshDeformRadius;
        this.brushType   = this.meshDeformOp; // op 이름으로 색상 구분 (BrushCircleRenderer#brushColor)
        this.activeTool  = "mesh_deform";
        showToast("§f🗿 Mesh Deform §a" + this.meshDeformOp
            + " r=" + this.meshDeformRadius + " §7— 월드 좌클릭으로 적용 §8(ESC 취소)", false);
    }

    /** Mesh deform 도구 비활성화. */
    public void deactivateMeshDeformTool() {
        this.meshDeformToolActive = false;
        if ("mesh_deform".equals(this.activeTool)) this.activeTool = "";
        this.brushActive = false;
    }

    // ── Biome 페인트 AXIOM 도구 ────────────────────────────
    /**
     * 활성 시 크로스헤어에 노란색 반경 원({@link BrushCircleRenderer})이 그려지고
     * 좌클릭({@link ClickInteractionHandler})마다 {@code biome set/fill} 명령이
     * 실행된다. 도구는 활성 유지 → 연속 페인팅 가능.
     */
    public boolean biomeToolActive = false;
    public String  biomeToolId     = "minecraft:plains";
    /** false = Set(포인트), true = Fill(선택 영역). */
    public boolean biomeToolFill   = false;

    public void activateBiomeTool(String biomeId, boolean fillMode) {
        this.biomeToolId       = biomeId == null ? "minecraft:plains" : biomeId;
        this.biomeToolFill     = fillMode;
        this.biomeToolActive   = true;
        this.brushActive       = true;
        this.brushRadius       = 4;       // 시각 힌트용 (실제 페인팅은 서버측 명령이 결정)
        this.brushType         = "biome";  // BrushCircleRenderer#brushColor 미정의 → 기본 흰색
        this.activeTool        = "biome_paint";
        showToast("§f🌍 Biome §a" + this.biomeToolId.replace("minecraft:", "")
            + (fillMode ? " §7[Fill]" : " §7[Set]")
            + " §8— 월드 좌클릭 (ESC 취소)", false);
    }

    public void deactivateBiomeTool() {
        this.biomeToolActive = false;
        if ("biome_paint".equals(this.activeTool)) this.activeTool = "";
        this.brushActive = false;
    }

    // ── Generate 트리 배치 AXIOM 도구 ─────────────────────
    /**
     * 활성 시 {@link GhostBlockRenderer} 가 크로스헤어 대상 블록 위에 트리 실루엣을
     * 반투명 큐브로 렌더하고, 월드 좌클릭({@link ClickInteractionHandler}) 시
     * {@code gen tree <type>} 명령이 실행된다 (CommandBuilder 가 크로스헤어 좌표 자동 첨부).
     * 도구는 활성 유지 → 연속 심기.
     */
    public boolean treePlantToolActive = false;
    /** oak / birch / spruce / jungle / acacia / dark_oak / bamboo / mushroom */
    public String  treePlantType       = "oak";
    /**
     * 재추첨(salt) 값. 0 = 위치+타입 기반 결정적 (같은 위치 = 같은 나무).
     * 0 이 아니면 salt 로 mix 하여 같은 위치에서도 다른 나무 생성.
     * <p>클라 프리뷰와 서버 배치가 <b>이 값을 공유</b>해야 결과가 일치한다.
     * {@link #rerollTreeSalt()} 로 갱신, 서버로는 {@code gen tree} 명령의 마지막 인자로 전송.
     */
    public long    treePlantSalt       = 0L;

    public void activateTreePlantTool(String type) {
        this.treePlantType       = type == null ? "oak" : type;
        this.treePlantToolActive = true;
        this.activeTool          = "tree_plant";
        showToast("§f🌲 Tree §a" + this.treePlantType
            + " §7— 월드 좌클릭으로 심기 §8(ESC 취소)", false);
    }

    public void deactivateTreePlantTool() {
        this.treePlantToolActive = false;
        if ("tree_plant".equals(this.activeTool)) this.activeTool = "";
    }

    /**
     * 트리 salt 재추첨. 프리뷰 즉시 갱신 → 사용자가 마음에 드는 모양이 나올 때까지
     * 반복 가능. 좌클릭 시 이 salt 를 서버로 전송하여 프리뷰-실제 결과 일치 보장.
     */
    public void rerollTreeSalt() {
        // 시간+포지션 기반 랜덤. 정확히 0 이 나오면 (아주 드물지만) 1 로 치환.
        long s = System.nanoTime() ^ new java.util.Random().nextLong();
        this.treePlantSalt = (s == 0L) ? 1L : s;
        showToast("§f🎲 §a트리 재추첨 §7(새 형태로 프리뷰 갱신됨)", false);
    }

    // ── 브러시 상태 (BrushCircleRenderer 연동) ────────────
    /** 브러시 활성 여부 */
    public boolean brushActive   = false;
    /** 현재 브러시 반경 */
    public int     brushRadius   = 5;
    /** 현재 브러시 타입 */
    public String  brushType     = "sphere";

    // ── 활성 도구 ─────────────────────────────────────────
    /** 현재 활성 도구 이름 (wand, brush, shape, select 등) */
    public String  activeTool    = "";
    /** 좌측 단일 워크스페이스 replace 인자 */
    public String leftReplaceFrom = "";
    public String leftReplaceTo = "";
    /** 좌측 단일 워크스페이스 pattern 인자 */
    public String leftPatternExpr = "";

    /** 현재 활성된 뷰포트 도구를 해제한다 (ESC). */
    public void deactivateActiveTool() {
        if (selectionPosToolActive) deactivateSelectionPosTool();
        if (meshDeformToolActive) deactivateMeshDeformTool();
        if (biomeToolActive) deactivateBiomeTool();
        if (treePlantToolActive) deactivateTreePlantTool();
        if (shapePreviewActive || "shape".equals(activeTool)) deactivateShapeTool();
        if ("left_brush".equals(activeTool)) {
            brushActive = false;
            activeTool = "";
            return;
        }
        if ("left_replace".equals(activeTool) || "left_pattern".equals(activeTool)) {
            activeTool = "";
            return;
        }
        if (activeTool != null && !activeTool.isBlank()) {
            activeTool = "";
        }
    }

    // ── Fast 모드 ────────────────────────────────────────
    /** true = 블록 업데이트/조명 억제 중 */
    public boolean fastMode = false;

    // ── 블록 제한 ────────────────────────────────────────
    /** -1 = 무제한 */
    public int blockLimit = -1;

    // ── 선택 모드 ────────────────────────────────────────
    /** cuboid / sphere / cylinder / ellipsoid */
    public String selectionMode = "cuboid";

    // ── 스키매틱 검증 ─────────────────────────────────────
    public boolean verifyActive   = false;
    public String  verifyFileName = "";

    // ── 클릭 교체 모드 ────────────────────────────────────
    /** true = 좌클릭으로 블록 직접 교체, 우클릭으로 스포이드 */
    public boolean clickReplaceActive = false;
    /** 클릭 교체에 사용할 재료 (기본: 선택된 패턴 또는 eyedropBlock) */
    public String  clickReplaceMaterial = "stone";

    // ── 브러시 재료 (ToolHotbarBinding/ClickInteractionHandler 공유) ──────
    /** 현재 선택된 브러시/교체 재료 블록 ID (short form, e.g. "stone") */
    public String  brushBlock = "stone";

    // ── 클립보드 붙여넣기 프리뷰 (초록 바운딩 박스) ──────
    /** 클립보드에 내용이 있으면 true */
    public boolean clipboardPreviewActive = false;
    /** 클립보드 크기 */
    public int clipboardW = 0, clipboardH = 0, clipboardD = 0;

    public void setClipboard(int w, int h, int d) {
        clipboardW = w; clipboardH = h; clipboardD = d;
        clipboardPreviewActive = (w > 0 && h > 0 && d > 0);
    }

    public void clearClipboard() {
        clipboardPreviewActive = false;
        clipboardW = clipboardH = clipboardD = 0;
    }

    // ── 작업 큐 (Job Queue) HUD ───────────────────────────
    private final java.util.ArrayDeque<String> jobQueue = new java.util.ArrayDeque<>();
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
            activeJob       = jobQueue.pollFirst();
            activeJobStartMs = System.currentTimeMillis();
        } else {
            activeJob = "";
        }
    }

    public boolean hasActiveJob() { return !activeJob.isEmpty(); }

    public java.util.List<String> getPendingJobs() {
        return new java.util.ArrayList<>(jobQueue);
    }

    // ── 실행 히스토리 (서버 응답 기반) ───────────────────

    public record HistoryEntry(String description, int blockCount, long timeMs) {}

    // ── Multi-Selection (복수 선택 영역) ─────────────────

    /**
     * 추가 선택 영역 레코드.
     * 기본 선택 외에 최대 8개까지 추가 가능.
     */
    public record SelectionRegion(BlockPos pos1, BlockPos pos2, String name, int colorArgb) {
        public static SelectionRegion of(BlockPos p1, BlockPos p2, int index) {
            int[] COLORS = {
                0xFF9C27B0, // 보라
                0xFFFF9800, // 주황
                0xFF00BCD4, // 청록
                0xFFE91E63, // 분홍
                0xFF8BC34A, // 연두
                0xFFFF5722, // 빨주
                0xFF607D8B, // 청회
                0xFFFFEB3B, // 노랑
            };
            return new SelectionRegion(p1, p2,
                "선택 " + (index + 2),
                COLORS[index % COLORS.length]);
        }
    }

    /** 추가 선택 영역 목록 (기본 선택 외) */
    private final java.util.List<SelectionRegion> extraSelections = new java.util.ArrayList<>();

    public void addExtraSelection(BlockPos p1, BlockPos p2) {
        extraSelections.add(SelectionRegion.of(p1, p2, extraSelections.size()));
    }

    public java.util.List<SelectionRegion> getExtraSelections() {
        return java.util.Collections.unmodifiableList(extraSelections);
    }

    public int getExtraSelectionCount() { return extraSelections.size(); }

    public void removeExtraSelection(int index) {
        if (index >= 0 && index < extraSelections.size())
            extraSelections.remove(index);
    }

    public void clearExtraSelections() { extraSelections.clear(); }

    private final java.util.ArrayDeque<HistoryEntry> executedHistory = new java.util.ArrayDeque<>();
    private static final int MAX_HISTORY = 50;

    /** 서버 응답으로 히스토리에 추가 */
    public void addHistory(String description, int blockCount) {
        executedHistory.addFirst(new HistoryEntry(description, blockCount, System.currentTimeMillis()));
        while (executedHistory.size() > MAX_HISTORY) executedHistory.removeLast();
    }

    public java.util.List<HistoryEntry> getHistory() {
        return new java.util.ArrayList<>(executedHistory);
    }

    public boolean hasHistory() { return !executedHistory.isEmpty(); }

    public void clearHistory() { executedHistory.clear(); }

    // ── 카메라 & 블록 배치 모드 ─────────────────────────────
    public enum CameraControlMode { SCROLL_SPEED, ORBIT, STANDARD }
    public enum BlockPlaceMode { STANDARD, DISTANCE_LOCKED, DRAG_LINE }

    public CameraControlMode activeCameraMode = CameraControlMode.STANDARD;
    public BlockPlaceMode activePlaceMode = BlockPlaceMode.STANDARD;
    public boolean isControlConfigured = false;
    public double flightSpeed = 1.0;
    public double fixedPlaceDistance = 5.0;

    // ── ⚙️ 모달 설정창 전역 상태 (Global Settings State) ──
    // Camera
    public boolean noclipActive = true;
    public int selectedCamMode = 0;
    public int selectedPivotAlgo = 0;
    public int selectedLens = 1;

    // Building
    public int selectedBuildMode = 0;
    public int selectedGridSnap = 0;
    public int selectedPattern = 0;
    public boolean ghostPreview = true;

    // Terrain
    public int selectedNoiseAlgo = 0;
    public boolean isFixedSeed = false;
    public String fixedSeedValue = "12345";

    // 3D Models & Schematics
    public int selectedSchemFormat = 0;
    public boolean includeAir = true;
    public boolean includeEntities = true;
    public int selectedVoxelAlgo = 0;
    public boolean asyncIo = true;

    // AI Agent
    public int selectedAiModel = 0;
    public int selectedAgentRole = 0;
    public String aiApiKey = "sk-...";
    public String localLlmUrl = "http://localhost:11434";
    public String localLlmModel = "qwen2.5-coder:7b";
    public boolean requirePreviewApproval = true;
    public boolean autoSnapshotUndo = true;
    public boolean autoScanBiome = true;

    // Performance & System
    public int selectedGpuAccel = 0;
    public int selectedFpsLimit = 0;
    public int selectedThreads = 0;
    public boolean occlusionCulling = true;
    public int memoryLockMb = 1024;
    public boolean autoGcCleanup = true;
    public boolean verboseLogging = false;

    /** 모든 모달 설정 카테고리 상태를 표준 디폴트로 초기화 */
    public void resetDefaults() {
        flightSpeed = 1.0;
        fixedPlaceDistance = 10.0;
        hydraulicErosionIntensity = 0.65;
        seaLevelY = 63;

        noclipActive = true;
        selectedCamMode = 0;
        selectedPivotAlgo = 0;
        selectedLens = 1;

        selectedBuildMode = 0;
        selectedGridSnap = 0;
        selectedPattern = 0;
        ghostPreview = true;
        gizmoRenderStyle = GizmoRenderStyle.ARROW;
        overlapResolutionPolicy = OverlapResolutionPolicy.ASK;

        selectedNoiseAlgo = 0;
        isFixedSeed = false;
        fixedSeedValue = "12345";

        selectedSchemFormat = 0;
        includeAir = true;
        includeEntities = true;
        selectedVoxelAlgo = 0;
        asyncIo = true;

        selectedAiModel = 0;
        selectedAgentRole = 0;
        aiApiKey = "sk-...";
        localLlmUrl = "http://localhost:11434";
        localLlmModel = "qwen2.5-coder:7b";
        requirePreviewApproval = true;
        autoSnapshotUndo = true;
        autoScanBiome = true;

        selectedGpuAccel = 0;
        selectedFpsLimit = 0;
        selectedThreads = 0;
        occlusionCulling = true;
        memoryLockMb = 1024;
        autoGcCleanup = true;
        verboseLogging = false;
    }
}
