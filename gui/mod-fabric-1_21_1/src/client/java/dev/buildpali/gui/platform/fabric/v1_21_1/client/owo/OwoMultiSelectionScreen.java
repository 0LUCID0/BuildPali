package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * Multi-Selection 관리 패널.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>현재 선택을 추가 선택 목록에 추가 (Ctrl+A)</li>
 *   <li>모든 선택에 동일한 작업 적용</li>
 *   <li>개별 선택 삭제</li>
 *   <li>선택 간 이동 (특정 선택을 기본으로 설정)</li>
 * </ul>
 */
public class OwoMultiSelectionScreen extends BaseOwoEditorPanel {

    public OwoMultiSelectionScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.multi_selection"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {
        EditorState f = EditorState.get();

        // ── 기본 선택 ─────────────────────────────────────
        content.child(sectionHeader("▶ 기본 선택 (파랑)"));
        if (f.hasSelection) {
            content.child(infoLabel("§b■ §f" + f.selectionSize));
            content.child(halfBtnRow(
                    "여기 추가", b -> {
                        if (f.selectionPos1 != null && f.selectionPos2 != null) {
                            f.addExtraSelection(f.selectionPos1, f.selectionPos2);
                            if (this.client != null) this.client.setScreen(new OwoMultiSelectionScreen(null));
                        }
                    },
                    "선택 초기화", b -> CommandBuilder.sendClearSelectionCommand()
            ));
        } else {
            content.child(infoLabel("§8기본 선택 없음"));
        }

        // ── 추가 선택 목록 ────────────────────────────────
        List<EditorState.SelectionRegion> extras = f.getExtraSelections();
        content.child(sectionHeader("▶ 추가 선택 (" + extras.size() + "개)"));
        content.child(infoLabel("§8Ctrl+A: 현재 선택 추가 | 인게임 색상 구분"));

        if (extras.isEmpty()) {
            content.child(infoLabel("§8추가된 선택 없음"));
        } else {
            for (int i = 0; i < extras.size(); i++) {
                content.child(buildExtraRow(extras.get(i), i, f));
            }
        }

        // ── 전체 선택에 작업 적용 ──────────────────────────
        if (!extras.isEmpty()) {
            content.child(sectionHeader("▶ 모든 선택에 적용"));
            content.child(infoLabel("§8" + (extras.size() + 1) + "개 선택 영역 모두에 적용됨"));
            content.child(halfBtnRow(
                    "Fill (stone)", b -> applyToAll(f, "edit fill stone"),
                    "Fill (air)",   b -> applyToAll(f, "edit fill air")
            ));
            content.child(halfBtnRow(
                    "Smooth",  b -> applyToAll(f, "edit smooth 2"),
                    "Hollow",  b -> applyToAll(f, "edit hollow 1")
            ));
        }

        // ── 전체 초기화 ───────────────────────────────────
        content.child(sectionHeader("▶ 관리"));
        content.child(fullWidthBtn("🗑 추가 선택 전체 삭제", b -> {
            f.clearExtraSelections();
            if (this.client != null) this.client.setScreen(new OwoMultiSelectionScreen(null));
        }));
    }

    private FlowLayout buildExtraRow(EditorState.SelectionRegion region, int idx,
                                      EditorState f) {
        FlowLayout row = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(2, 0, 4, 0));

        // 색상 표시 + 이름
        int c = region.colorArgb();
        String colorCode = colorCode(c);
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        header.gap(4);
        header.child(Components.label(Text.literal(colorCode + "■ §f" + region.name()))
                .sizing(Sizing.fill(), Sizing.content()));
        header.child(ws(Components.button(Text.translatable("gui.button.trash"), b -> {
            f.removeExtraSelection(idx);
            if (this.client != null) this.client.setScreen(new OwoMultiSelectionScreen(null));
        }), Sizing.fixed(20), Sizing.fixed(14)));
        row.child(header);

        // 크기 정보
        int dx = Math.abs(region.pos2().getX() - region.pos1().getX()) + 1;
        int dy = Math.abs(region.pos2().getY() - region.pos1().getY()) + 1;
        int dz = Math.abs(region.pos2().getZ() - region.pos1().getZ()) + 1;
        row.child(infoLabel("§8  " + dx + "×" + dy + "×" + dz + " (" + (dx*dy*dz) + "블록)"));

        return row;
    }

    /** 모든 선택 영역에 같은 명령 적용 */
    private void applyToAll(EditorState f, String cmd) {
        // 기본 선택에 적용
        CommandBuilder.sendCommand(cmd);

        // 추가 선택들에 적용 — 각각 Pos1/Pos2 설정 후 명령
        for (EditorState.SelectionRegion region : f.getExtraSelections()) {
            if (region.pos1() == null || region.pos2() == null) continue;
            CommandBuilder.sendCommand(String.format("sel pos1 %d,%d,%d",
                    region.pos1().getX(), region.pos1().getY(), region.pos1().getZ()));
            CommandBuilder.sendCommand(String.format("sel pos2 %d,%d,%d",
                    region.pos2().getX(), region.pos2().getY(), region.pos2().getZ()));
            CommandBuilder.sendCommand(cmd);
        }

        // 기본 선택 복구
        if (f.selectionPos1 != null && f.selectionPos2 != null) {
            CommandBuilder.sendCommand(String.format("sel pos1 %d,%d,%d",
                    f.selectionPos1.getX(), f.selectionPos1.getY(), f.selectionPos1.getZ()));
            CommandBuilder.sendCommand(String.format("sel pos2 %d,%d,%d",
                    f.selectionPos2.getX(), f.selectionPos2.getY(), f.selectionPos2.getZ()));
        }

        f.showToast("§f" + (f.getExtraSelectionCount() + 1) + "개 선택에 §b" + cmd + " §f적용됨", false);
    }

    private String colorCode(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >>  8) & 0xFF;
        int b =  argb        & 0xFF;
        // 가장 강한 채널로 색상 결정
        if (r > g && r > b) return "§c";
        if (g > r && g > b) return "§a";
        if (b > r && b > g) return "§9";
        return "§e";
    }
}



