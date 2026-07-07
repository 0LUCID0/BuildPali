package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * IO 패널 (스키매틱 저장/불러오기) — owo-lib 마이그레이션.
 *
 * <h3>바닐라 대비 개선</h3>
 * <ul>
 *   <li>파일 목록 클릭 선택 → 파일명 자동 입력</li>
 *   <li>파일 형식 토글 버튼</li>
 *   <li>삭제 버튼 (빨간색 강조)</li>
 * </ul>
 */
public class OwoIoScreen extends BaseOwoEditorPanel {

    private int    formatIndex   = 0;
    private int    selectedFile  = -1;
    private String fileName      = "";

    private final List<String> fileList = new ArrayList<>();

    private static final String[] FORMAT_LABELS = WorldEditorPanelState.FORMAT_LABELS;

    public OwoIoScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.io"), parentScreen);
        // 데모 파일 목록
        fileList.add("structure_01.nbt");
        fileList.add("castle_template.schematic");
        fileList.add("bridge_design.nbt");
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 파일 형식 ─────────────────────────────────────
        content.child(sectionHeader("▶ 파일 형식"));
        content.child(buildFormatRow());

        // ── 저장된 파일 목록 ──────────────────────────────
        content.child(sectionHeader("▶ 저장된 파일"));
        content.child(buildFileList());

        // ── 파일 이름 입력 ────────────────────────────────
        content.child(sectionHeader("▶ 파일 이름"));
        content.child(buildFileNameRow());

        // ── 작업 버튼 ─────────────────────────────────────
        content.child(sectionHeader("▶ 작업"));
        content.child(buildActionRow());
    }

    private FlowLayout buildFormatRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(2, 0, 6, 0));
        int btnW = (PANEL_WIDTH - 20 - 4 * (FORMAT_LABELS.length - 1)) / FORMAT_LABELS.length;
        for (int i = 0; i < FORMAT_LABELS.length; i++) {
            final int fi = i;
            boolean sel = formatIndex == fi;
            row.child(ws(Components.button(
                    Text.literal(sel ? "§b✔ " + FORMAT_LABELS[fi] : FORMAT_LABELS[fi]), b -> {
                        formatIndex = fi;
                        if (this.client != null) this.client.setScreen(new OwoIoScreen(null));
                    }), Sizing.fixed(btnW), Sizing.fixed(18)));
        }
        return row;
    }

    private FlowLayout buildFileList() {
        FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        list.gap(2).padding(Insets.of(0, 0, 4, 0));

        if (fileList.isEmpty()) {
            list.child(infoLabel("§8(파일 없음 — 목록 갱신 클릭)"));
        } else {
            for (int i = 0; i < fileList.size(); i++) {
                final int fi = i;
                final String fname = fileList.get(i);
                boolean sel = selectedFile == fi;
                String lbl  = sel ? "§b▶ " + fname : "§7  " + fname;
                list.child(ws(Components.button(Text.literal(lbl), b -> {
                        selectedFile = fi;
                        fileName = fname;
                        if (this.client != null) this.client.setScreen(new OwoIoScreen(null));
                    }), Sizing.fill(100), Sizing.fixed(20)));
            }
        }
        return list;
    }

    private FlowLayout buildFileNameRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.padding(Insets.of(0, 0, 6, 0));
        TextBoxComponent tb = Components.textBox(Sizing.fill(), fileName);
        tb.onChanged().subscribe(v -> fileName = v);
        row.child(w(tb));
        return row;
    }

    private FlowLayout buildActionRow() {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(4).padding(Insets.of(0, 0, 4, 0));

        // 목록 갱신 / 불러오기
        col.child(halfBtnRow(
                "🔄 목록 갱신", b -> CommandBuilder.sendSchematicListCommand(),
                "📂 불러오기",  b -> {
                    String target = selectedFile >= 0 && selectedFile < fileList.size()
                            ? fileList.get(selectedFile) : fileName;
                    if (!target.isBlank()) CommandBuilder.sendSchematicLoadCommand(target);
                }
        ));

        // 내보내기 / 삭제 (삭제는 강조)
        col.child(halfBtnRow(
                "💾 내보내기", b -> {
                    if (!fileName.isBlank()) CommandBuilder.sendSchematicSaveCommand(fileName);
                },
                "🗑 삭제", b -> {
                    String target = selectedFile >= 0 && selectedFile < fileList.size()
                            ? fileList.get(selectedFile) : fileName;
                    if (!target.isBlank()) {
                        CommandBuilder.sendSchematicDeleteCommand(target);
                        if (selectedFile >= 0 && selectedFile < fileList.size()) {
                            fileList.remove(selectedFile);
                            selectedFile = -1;
                        }
                        if (this.client != null) this.client.setScreen(new OwoIoScreen(null));
                    }
                }
        ));

        col.child(infoLabel("§8Ctrl+S: 빠른 저장 | Ctrl+O: 빠른 불러오기"));
        return col;
    }
}



