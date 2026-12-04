package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import dev.buildpali.api.object.VoxelObject;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import java.util.regex.Pattern;

/**
 * 에디터 선택 영역 및 다중 선택 상태.
 * 단일 책임 원칙(SRP)에 따라 선택 영역 좌표, 크기, VoxelObject 바인딩 및 서브 선택 영역을 전담 관리합니다.
 */
public class EditorSelectionState extends EditorSettingsState {

    // ── 선택 영역 HUD ───────────────────────────────────
    public boolean showSelectionHud = true;
    public boolean showGizmo = true; // 3D selection gizmo overlay
    /** Whether symmetry mirror planes are shown in the viewport (§9.13 Saved Views layer). */
    public boolean showSymmetryPlanes = true;
    /** Optional view-level slice Y level stored per saved view (§9.13; null = disabled). */
    public Integer viewSliceHeight = null;
    /** 화면 좌하단 히스토리 타임라인 오버레이 표시 여부 (Phase C-3). */
    public boolean showHistoryTimeline = true;
    public String  selectionSize    = "";
    public String  pos1             = "";
    public String  pos2             = "";
    public boolean hasSelection     = false;

    /** 3D 박스 렌더링용 블록 좌표 */
    public BlockPos selectionPos1   = null;
    public BlockPos selectionPos2   = null;

    // ── 선택 모드 ────────────────────────────────────────
    /** cuboid / sphere / cylinder / ellipsoid */
    public String selectionMode = "cuboid";

    // ── Fast 모드 및 블록 제한 ──────────────────────────
    public boolean fastMode = false;
    public int blockLimit = -1;

    // ── VoxelObject 객체화 ────────────────────────────────
    public VoxelObject activeVoxelObject = null;

    public void setActiveVoxelObject(VoxelObject obj) {
        this.activeVoxelObject = obj;
    }

    public void clearActiveVoxelObject() {
        this.activeVoxelObject = null;
    }

    public void updateSelection(String size, String p1, String p2) {
        this.selectionSize = size != null ? size : "";
        this.pos1          = p1   != null ? p1   : "";
        this.pos2          = p2   != null ? p2   : "";
        this.hasSelection  = !selectionSize.isEmpty();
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
            long vol = (long) dx * dy * dz;
            this.selectionSize = dx + " × " + dy + " × " + dz + " (" + GuiText.tr("gui.server_parser.blocks_count", vol).getString() + ")";
            this.hasSelection = true;
        }
    }

    public void clearSelection() {
        selectionSize = ""; pos1 = ""; pos2 = "";
        selectionPos1 = null; selectionPos2 = null;
        SelectionShapeStore.clear();
        hasSelection = false;
    }

    private static final Pattern COORD_SPLIT_PATTERN = Pattern.compile("[,\\s]+");
    private static final int[] SELECTION_COLORS = {
        0xFF9C27B0, // 보라
        0xFFFF9800, // 주황
        0xFF00BCD4, // 청록
        0xFFE91E63, // 분홍
        0xFF8BC34A, // 연두
        0xFFFF5722, // 빨주
        0xFF607D8B, // 청회
        0xFFFFEB3B, // 노랑
    };

    protected static BlockPos parseBlockPos(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            String[] parts = COORD_SPLIT_PATTERN.split(s.trim());
            if (parts.length >= 3) {
                return new BlockPos(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim()));
            }
        } catch (NumberFormatException ignored) {}
        return null;
    }

    // ── Multi-Selection (복수 선택 영역) ─────────────────
    /** An extra selection: its box, name, colour, and its shape when it had one (a sphere, a lasso...; null: the box). */
    public record SelectionRegion(BlockPos pos1, BlockPos pos2, String name, int colorArgb, dev.buildpali.api.region.Region shape) {
        public static SelectionRegion of(BlockPos p1, BlockPos p2, int index, dev.buildpali.api.region.Region shape) {
            return new SelectionRegion(p1, p2,
                GuiText.tr("gui.selection.extra_name", (index + 2)).getString(),
                SELECTION_COLORS[index % SELECTION_COLORS.length], shape);
        }
    }

    private final List<SelectionRegion> extraSelections = new ArrayList<>();

    public void addExtraSelection(BlockPos p1, BlockPos p2) {
        // the shape it has now goes with it (it was kept as its box and drawn as one)
        extraSelections.add(SelectionRegion.of(p1, p2, extraSelections.size(), SelectionShapeStore.region()));
    }

    public List<SelectionRegion> getExtraSelections() {
        return Collections.unmodifiableList(extraSelections);
    }

    public int getExtraSelectionCount() { return extraSelections.size(); }

    public void removeExtraSelection(int index) {
        if (index >= 0 && index < extraSelections.size())
            extraSelections.remove(index);
    }

    public void clearExtraSelections() { extraSelections.clear(); }
}
