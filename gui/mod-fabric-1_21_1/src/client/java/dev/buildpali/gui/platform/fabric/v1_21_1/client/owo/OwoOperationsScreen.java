package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * OPERATIONS 패널 — owo-lib 마이그레이션 버전.
 *
 * <p>fill / replace / set / hollow / smooth / stack / move / deform</p>
 */
public class OwoOperationsScreen extends BaseOwoEditorPanel {

    private String fillBlock   = "stone";
    private String replaceFrom = "stone";
    private String replaceTo   = "air";
    private String deformExpr  = "y+=sin(x*0.3)";
    private int hollowThick    = 1;
    private int smoothCount    = 1;
    private int stackCount     = 2;
    private int dirIndex       = 4; // 위(up)

    private static final String[] DIR_LABELS = {"북", "남", "동", "서", "위", "아래"};
    private static final String[] DIR_IDS    = {"north","south","east","west","up","down"};

    public OwoOperationsScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.operations"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 채우기 / Set / Replace ────────────────────────
        content.child(sectionHeader("▶ 채우기 / Set"));
        content.child(infoLabel("§8블록 ID 입력 (자동완성 지원)"));
        content.child(OwoBlockField.create(fillBlock, v -> fillBlock = v, PANEL_WIDTH));
        content.child(buildQuadBtnRow());
        content.child(halfBtnRow(
                "Walls",  b -> CommandBuilder.sendWallsCommand(fillBlock),
                "Faces",  b -> CommandBuilder.sendFacesCommand(fillBlock)
        ));

        content.child(sectionHeader("▶ Replace"));
        content.child(infoLabel("§8대상 블록"));
        content.child(OwoBlockField.create(replaceFrom, v -> replaceFrom = v, PANEL_WIDTH));
        content.child(infoLabel("§8교체할 블록"));
        content.child(OwoBlockField.create(replaceTo, v -> replaceTo = v, PANEL_WIDTH));
        content.child(fullWidthBtn("🔄 Replace 실행",
                b -> CommandBuilder.sendReplaceCommand(replaceFrom, replaceTo)));

        // ── 구조 변형 ─────────────────────────────────────
        content.child(sectionHeader("▶ 구조 변형"));
        content.child(sliderBtnRow("두께 (Hollow):", 1, 10, hollowThick,
                v -> hollowThick = v, "Hollow",
                b -> CommandBuilder.sendHollowCommand(hollowThick)));
        content.child(sliderBtnRow("Smooth 횟수:", 1, 10, smoothCount,
                v -> smoothCount = v, "Smooth",
                b -> CommandBuilder.sendSmoothCommand(smoothCount)));

        // ── Stack / Move ──────────────────────────────────
        content.child(sectionHeader("▶ Stack / Move"));
        content.child(buildDirGrid());
        content.child(sliderBtnRow("횟수/거리:", 1, 64, stackCount,
                v -> stackCount = v, "", null));
        content.child(halfBtnRow(
                "Stack", b -> CommandBuilder.sendStackCommand(stackCount, DIR_IDS[dirIndex]),
                "Move",  b -> CommandBuilder.sendMoveCommand(stackCount, DIR_IDS[dirIndex])
        ));

        // ── Deform ────────────────────────────────────────
        content.child(sectionHeader("▶ Deform 표현식"));
        content.child(textRow("식:", deformExpr, v -> deformExpr = v));
        content.child(fullWidthBtn("▶ Deform 실행",
                b -> CommandBuilder.sendDeformCommand(deformExpr)));
    }

    // ── Fill/Set/Overlay/Naturalize 4버튼 행 ─────────────

    private FlowLayout buildQuadBtnRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(3).padding(Insets.of(0, 0, 3, 0));
        int availW = PANEL_WIDTH - 20;
        int btnW   = (availW - 9) / 4;
        row.child(ws(Components.button(Text.translatable("gui.button.fill"),       b -> CommandBuilder.sendFillCommand(fillBlock)),      Sizing.fixed(btnW), Sizing.fixed(20)));
        row.child(ws(Components.button(Text.translatable("gui.button.set"),        b -> CommandBuilder.sendSetCommand(fillBlock)),       Sizing.fixed(btnW), Sizing.fixed(20)));
        row.child(ws(Components.button(Text.translatable("gui.button.overlay"),    b -> CommandBuilder.sendOverlayCommand(fillBlock)),   Sizing.fixed(btnW), Sizing.fixed(20)));
        row.child(ws(Components.button(Text.translatable("gui.button.naturalize"),        b -> CommandBuilder.sendNaturalizeCommand()),         Sizing.fixed(btnW), Sizing.fixed(20)));
        return row;
    }

    // ── 방향 그리드 (3 × 2) ──────────────────────────────

    private FlowLayout buildDirGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 4, 0));
        int btnW = (PANEL_WIDTH - 20 - 8) / 3;
        for (int r = 0; r < 2; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowL.gap(4);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                if (idx >= DIR_LABELS.length) break;
                final int fi = idx;
                boolean sel = dirIndex == fi;
                rowL.child(
                    Components.button(
                            Text.literal(sel ? "§b✔" + DIR_LABELS[fi] : DIR_LABELS[fi]),
                            b -> {
                                dirIndex = fi;
                                if (this.client != null)
                                    this.client.setScreen(new OwoOperationsScreen(null));
                            })
                        .sizing(Sizing.fixed(btnW), Sizing.fixed(18))
                );
            }
            grid.child(rowL);
        }
        return grid;
    }

    // ── 텍스트 입력 행 ────────────────────────────────────

    private FlowLayout textRow(String labelText, String initial,
                               java.util.function.Consumer<String> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(0, 0, 3, 0));
        row.child(
            Components.label(Text.literal(labelText))
                .color(Color.ofArgb(COL_MUTED))
                .sizing(Sizing.fixed(30), Sizing.content())
        );
        TextBoxComponent textBox = Components.textBox(Sizing.fill(), initial);
        textBox.onChanged().subscribe(v -> setter.accept(v));
        row.child(w(textBox));
        return row;
    }

    // ── 슬라이더 + 버튼 행 ───────────────────────────────

    private FlowLayout sliderBtnRow(
            String label, int min, int max, int initial,
            java.util.function.Consumer<Integer> setter,
            String btnLabel,
            java.util.function.Consumer<ButtonComponent> onPress) {

        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 3, 0));

        col.child(
            Components.label(Text.literal(label)).color(Color.ofArgb(COL_MUTED))
        );

        FlowLayout ctrlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        ctrlRow.gap(4);

        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial)
                .decimalPlaces(0);
        slider.message(v -> Text.literal(String.valueOf((int) Double.parseDouble(v))));
        slider.onChanged().subscribe(v -> setter.accept((int) Math.round(v)));
        ctrlRow.child(w(slider));

        if (onPress != null && !btnLabel.isEmpty()) {
            ctrlRow.child(
                Components.button(Text.literal(btnLabel), onPress::accept)
                    .sizing(Sizing.fixed(55), Sizing.fixed(18))
            );
        }

        col.child(ctrlRow);
        return col;
    }
}


