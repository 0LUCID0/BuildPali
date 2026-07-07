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
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * AI 패널 — owo-lib 마이그레이션.
 *
 * <p>건축 스타일 선택 + 프롬프트 입력 + 실행/내역.</p>
 *
 * <h3>바닐라 대비 개선</h3>
 * <ul>
 *   <li>TextBox 컴포넌트로 멀티라인 프롬프트 지원</li>
 *   <li>AI 전략 프리셋 버튼</li>
 *   <li>Undo/Redo AI 액션 버튼</li>
 * </ul>
 */
public class OwoAiScreen extends BaseOwoEditorPanel {

    private int styleIndex = 0;
    private String prompt  = "";
    private String status  = "대기 중";

    public OwoAiScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.ai"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 상태 표시 ─────────────────────────────────────
        content.child(buildStatusRow());

        // ── 건축 스타일 ───────────────────────────────────
        content.child(sectionHeader("▶ 건축 스타일"));
        content.child(buildStyleGrid());

        // ── 프롬프트 ─────────────────────────────────────
        content.child(sectionHeader("▶ 건축 프롬프트"));
        content.child(buildPromptBox());

        // ── 실행 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 실행"));
        content.child(fullWidthBtn("🤖  AI 실행 (Ctrl+Enter)",
                b -> {
                    CommandBuilder.sendAiCommand(
                            WorldEditorPanelState.STYLE_IDS[styleIndex],
                            prompt.isEmpty() ? "build" : prompt);
                    status = "AI 처리 중...";
                    if (this.client != null) this.client.setScreen(new OwoAiScreen(null));
                }));
        content.child(halfBtnRow(
                "📖 실행 내역", b -> CommandBuilder.sendCommand("ai history list"),
                "✅ 승인 (approve)", b -> CommandBuilder.sendCommand("ai approve")
        ));

        // ── AI Undo / Redo ────────────────────────────────
        content.child(sectionHeader("▶ AI 작업 취소 / 재실행"));
        content.child(halfBtnRow(
                "↩ AI Undo", b -> CommandBuilder.sendCommand("ai history undo"),
                "↪ AI Redo",  b -> CommandBuilder.sendCommand("ai history redo")
        ));

        // ── 전략 프리셋 ───────────────────────────────────
        content.child(sectionHeader("▶ AI 전략 프리셋"));
        content.child(buildStrategyRow());

        // ── 설정 ─────────────────────────────────────────
        content.child(sectionHeader("▶ AI 설정"));
        content.child(halfBtnRow(
                "▶ AI 상태 확인", b -> CommandBuilder.sendCommand("ai status"),
                "⚙ AI 설정 열기", b -> CommandBuilder.sendCommand("ai config")
        ));
        content.child(infoLabel("§7Local LLM: /bp ai config useLocal true"));
    }

    private FlowLayout buildStatusRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(2, 0, 4, 0));
        row.child(Components.label(Text.literal("§7상태: §f" + status)).sizing(Sizing.fill(), Sizing.content()));
        return row;
    }

    private FlowLayout buildStyleGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 6, 0));
        String[] labels = WorldEditorPanelState.STYLE_LABELS;
        int cols = 2;
        int btnW = (PANEL_WIDTH - 20 - 4 * (cols - 1)) / cols;
        int rows = (int) Math.ceil((double) labels.length / cols);
        for (int r = 0; r < rows; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowL.gap(4);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= labels.length) break;
                final int fi = idx;
                boolean sel = styleIndex == fi;
                rowL.child(ws(Components.button(
                        Text.literal(sel ? "§b✔ " + labels[fi] : labels[fi]), b -> {
                            styleIndex = fi;
                            if (this.client != null)
                                this.client.setScreen(new OwoAiScreen(null));
                        }), Sizing.fixed(btnW), Sizing.fixed(18)));
            }
            grid.child(rowL);
        }
        return grid;
    }

    private FlowLayout buildPromptBox() {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 6, 0));
        col.child(infoLabel("§8예: 중세식 성벽을 만들어줘"));
        TextBoxComponent tb = Components.textBox(Sizing.fill(), prompt);
        tb.onChanged().subscribe(v -> prompt = v);
        col.child(w(tb));
        return col;
    }

    private FlowLayout buildStrategyRow() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 6, 0));
        String[] presets = {"balanced", "conservative", "aggressive"};
        String[] labels  = {"균형", "보수", "공격"};
        FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        rowL.gap(4);
        int btnW = (PANEL_WIDTH - 20 - 4 * (presets.length - 1)) / presets.length;
        for (int i = 0; i < presets.length; i++) {
            final String preset = presets[i];
            rowL.child(ws(Components.button(Text.literal(labels[i]), b ->
                    CommandBuilder.sendCommand("ai strategy preset " + preset)),
                    Sizing.fixed(btnW), Sizing.fixed(18)));
        }
        grid.child(rowL);
        return grid;
    }
}



