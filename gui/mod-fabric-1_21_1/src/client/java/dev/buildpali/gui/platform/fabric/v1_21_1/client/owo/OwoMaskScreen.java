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
 * MASK 패널 — owo-lib 마이그레이션.
 *
 * <p>마스크 표현식 + GMask + 프리셋 버튼.</p>
 */
public class OwoMaskScreen extends BaseOwoEditorPanel {

    private String maskExpr  = "";
    private String gmaskExpr = "";
    private boolean maskActive  = false;
    private boolean gmaskActive = false;

    private static final String[] PRESET_LABELS = {"돌류","흙류","공기","수분","나무류","사용자 정의"};
    private static final String[] PRESET_VALUES = {
        "#stone,cobblestone,smooth_stone",
        "#dirt,grass_block,coarse_dirt",
        "!#solid",
        "water,lava",
        "#logs,#leaves,#planks",
        ""
    };

    public OwoMaskScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.mask"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 상태 표시 ─────────────────────────────────────
        content.child(buildStatusRow());

        // ── 프리셋 ────────────────────────────────────────
        content.child(sectionHeader("▶ 프리셋"));
        content.child(buildPresetGrid());

        // ── 마스크 표현식 ─────────────────────────────────
        content.child(sectionHeader("▶ 마스크 표현식"));
        content.child(textRow(maskExpr, v -> maskExpr = v));
        content.child(halfBtnRow(
                "✔ 마스크 적용", b -> {
                    maskActive = true;
                    CommandBuilder.sendMaskCommand(maskExpr);
                    if (this.client != null) this.client.setScreen(new OwoMaskScreen(null));
                },
                "✖ 마스크 해제", b -> {
                    maskActive = false;
                    CommandBuilder.sendMaskClearCommand();
                    if (this.client != null) this.client.setScreen(new OwoMaskScreen(null));
                }
        ));

        // ── 전역 마스크 ───────────────────────────────────
        content.child(sectionHeader("▶ 전역 마스크 (GMask)"));
        content.child(buildGmaskStatusRow());
        content.child(textRow(gmaskExpr, v -> gmaskExpr = v));
        content.child(halfBtnRow(
                "✔ GMask 적용", b -> {
                    gmaskActive = true;
                    CommandBuilder.sendGlobalMaskCommand(gmaskExpr);
                    if (this.client != null) this.client.setScreen(new OwoMaskScreen(null));
                },
                "✖ GMask 해제", b -> {
                    gmaskActive = false;
                    CommandBuilder.sendGlobalMaskCommand("");
                    if (this.client != null) this.client.setScreen(new OwoMaskScreen(null));
                }
        ));
    }

    private FlowLayout buildStatusRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(8).padding(Insets.of(2, 0, 6, 0));
        row.child(Components.label(
                Text.literal("마스크: " + (maskActive ? "§a● 활성" : "§c○ 비활성")))
                .sizing(Sizing.fill(), Sizing.content()));
        return row;
    }

    private FlowLayout buildGmaskStatusRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(8).padding(Insets.of(2, 0, 4, 0));
        row.child(Components.label(
                Text.literal("GMask: " + (gmaskActive ? "§a● 활성" : "§c○ 비활성")))
                .sizing(Sizing.fill(), Sizing.content()));
        return row;
    }

    private FlowLayout buildPresetGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 6, 0));
        int cols = 3;
        int btnW = (PANEL_WIDTH - 20 - 4 * (cols - 1)) / cols;
        int rows = (int) Math.ceil((double) PRESET_LABELS.length / cols);
        for (int r = 0; r < rows; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowL.gap(4);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= PRESET_LABELS.length) break;
                final int fi = idx;
                rowL.child(ws(Components.button(Text.literal(PRESET_LABELS[fi]), b -> {
                        maskExpr = PRESET_VALUES[fi];
                        if (this.client != null)
                            this.client.setScreen(new OwoMaskScreen(null));
                    }), Sizing.fixed(btnW), Sizing.fixed(18)));
            }
            grid.child(rowL);
        }
        return grid;
    }

    private FlowLayout textRow(String initial, java.util.function.Consumer<String> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.padding(Insets.of(0, 0, 4, 0));
        TextBoxComponent tb = Components.textBox(Sizing.fill(), initial);
        tb.onChanged().subscribe(v -> setter.accept(v));
        row.child(w(tb));
        return row;
    }
}



