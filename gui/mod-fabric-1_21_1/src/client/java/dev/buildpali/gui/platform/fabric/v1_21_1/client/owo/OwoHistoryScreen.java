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
 * HISTORY 패널 — 서버 응답 기반 실시간 히스토리 .
 */
public class OwoHistoryScreen extends BaseOwoEditorPanel {

    public OwoHistoryScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.history"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── Undo / Redo ───────────────────────────────────
        content.child(sectionHeader("▶ 실행 취소 / 다시 실행"));
        content.child(halfBtnRow(
                "↩ 실행 취소 (Z)", b -> CommandBuilder.sendUndoCommand(),
                "↪ 다시 실행 (Y)", b -> CommandBuilder.sendRedoCommand()
        ));

        // ── 서버 응답 기반 히스토리 타임라인 ─────────────
        content.child(sectionHeader("▶ 실행 내역 (서버 응답)"));
        EditorState f = EditorState.get();

        if (!f.hasHistory()) {
            content.child(infoLabel("§8아직 작업 내역 없음"));
            content.child(infoLabel("§8명령 실행 후 서버 응답이 여기 표시됩니다"));
        } else {
            List<EditorState.HistoryEntry> history = f.getHistory();
            for (int i = 0; i < Math.min(20, history.size()); i++) {
                EditorState.HistoryEntry entry = history.get(i);
                content.child(buildHistoryItem(i, entry));
            }
        }

        // ── 초기화 및 매크로 ─────────────────────────────
        content.child(sectionHeader("▶ 관리"));
        content.child(halfBtnRow(
                "🗑 히스토리 초기화", b -> {
                    f.clearHistory();
                    if (this.client != null) this.client.setScreen(new OwoHistoryScreen(null));
                },
                "● 매크로 녹화", b -> {
                    if (this.client != null) this.client.setScreen(new OwoMacroScreen(this));
                }
        ));
        content.child(fullWidthBtn("📋 매크로 관리 열기",
                b -> { if (this.client != null) this.client.setScreen(new OwoMacroScreen(this)); }));
    }

    private FlowLayout buildHistoryItem(int idx, EditorState.HistoryEntry entry) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(0, 0, 2, 0));

        long secsAgo = (System.currentTimeMillis() - entry.timeMs()) / 1000;
        String age = secsAgo < 60 ? secsAgo + "s" : (secsAgo / 60) + "m";
        String blocks = entry.blockCount() > 0 ? " §8(" + entry.blockCount() + "블록)" : "";
        String lbl = "§7" + (idx + 1) + ". §f" + entry.description() + blocks + " §8" + age;

        row.child(ws(
            Components.button(Text.literal(lbl), b -> {
                // 히스토리 항목 클릭 → 해당 작업 undo (goto 구현)
                // 현재는 N번 undo 전송
                for (int i = 0; i <= idx; i++)
                    CommandBuilder.sendUndoCommand();
            }), Sizing.fill(100), Sizing.fixed(20)
        ));
        return row;
    }
}


