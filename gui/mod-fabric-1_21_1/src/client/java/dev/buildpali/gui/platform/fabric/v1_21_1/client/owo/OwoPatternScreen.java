package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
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
 * PATTERN 패널 — owo-lib 마이그레이션.
 *
 * <p>9슬롯 블록 팔레트 + 가중치 슬라이더 + 빠른 블록 선택.</p>
 *
 * <h3>바닐라 대비 개선</h3>
 * <ul>
 *   <li>슬롯 선택 시 슬라이더로 가중치 실시간 조절</li>
 *   <li>패턴 표현식 미리보기 실시간 갱신</li>
 * </ul>
 */
public class OwoPatternScreen extends BaseOwoEditorPanel {

    private final String[] slots   = new String[]{"stone","","","","","","","",""};
    private final double[] weights = new double[]{100, 0, 0, 0, 0, 0, 0, 0, 0};
    private int selectedSlot = 0;
    private String slotBlockText = "stone";
    private int slotWeightInt    = 100; // 0~100

    private static final String[] QUICK_BLOCKS = {
        "stone","dirt","grass_block","sand","oak_planks","bricks",
        "stone_bricks","cobblestone","glass","white_wool","iron_block","gold_block",
        "diamond_block","obsidian","netherrack","end_stone","quartz_block","diorite"
    };

    public OwoPatternScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.pattern_palette"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 슬롯 그리드 3×3 ───────────────────────────────
        content.child(sectionHeader("▶ 팔레트 슬롯 (3×3)"));
        content.child(buildSlotGrid());

        // ── 슬롯 편집 ─────────────────────────────────────
        content.child(sectionHeader("▶ 선택 슬롯 편집"));
        content.child(textRow("블록:", slotBlockText, v -> slotBlockText = v));
        content.child(weightRow());
        content.child(fullWidthBtn("💾 슬롯 저장",
                b -> {
                    slots[selectedSlot] = slotBlockText;
                    weights[selectedSlot] = slotWeightInt;
                }));

        // ── 빠른 블록 선택 ────────────────────────────────
        content.child(sectionHeader("▶ 빠른 블록 선택"));
        content.child(buildQuickGrid());

        // ── 패턴 미리보기 + 적용 ──────────────────────────
        content.child(sectionHeader("▶ 패턴 표현식"));
        content.child(infoLabel("§f" + buildExpr()));
        content.child(fullWidthBtn("✔ 패턴 적용 (Fill)",
                b -> CommandBuilder.sendPatternSetCommand(buildExpr())));
    }

    // ── 3×3 슬롯 그리드 ──────────────────────────────────

    private FlowLayout buildSlotGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(4).padding(Insets.of(2, 0, 6, 0));
        int slotSize = 36;
        for (int r = 0; r < 3; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(slotSize));
            rowL.gap(4);
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                final int fi = idx;
                boolean sel = selectedSlot == fi;

                // 블록 색상 코딩
                String blockId    = slots[fi] != null ? slots[fi] : "";
                int blockColor    = BlockColorHelper.getColor(blockId);
                String shortName  = blockId.isEmpty() ? String.valueOf(fi + 1)
                        : blockId.replace("minecraft:", "").replace("_", " ");
                if (shortName.length() > 6) shortName = shortName.substring(0, 5) + ".";
                String wStr = weights[fi] > 0 ? String.format("%.0f%%", weights[fi]) : "0%";
                // 선택된 슬롯은 §e로 강조
                String display = (sel ? "§e●§r " : "§8" + (fi+1) + " §r") + shortName + "\n§8" + wStr;

                rowL.child(
                    Components.button(Text.literal(display), b -> {
                            selectedSlot = fi;
                            slotBlockText = slots[fi] != null ? slots[fi] : "";
                            slotWeightInt = (int) weights[fi];
                            if (this.client != null)
                                this.client.setScreen(new OwoPatternScreen(null));
                        })
                        .sizing(Sizing.fixed(slotSize + 4), Sizing.fixed(slotSize - 2))
                );
            }
            grid.child(rowL);
        }

        // 패턴 요약 줄
        int active = 0;
        for (int i = 0; i < 9; i++) if (slots[i] != null && !slots[i].isEmpty() && weights[i] > 0) active++;
        FlowLayout summary = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(13));
        summary.child(Components.label(
            Text.literal("§8슬롯 " + active + "/9 · §7" + buildExpr().substring(0, Math.min(buildExpr().length(), 28))))
            .sizing(Sizing.fill(100), Sizing.content()));
        grid.child(summary);
        return grid;
    }

    // ── 가중치 슬라이더 ──────────────────────────────────

    private FlowLayout weightRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.translatable("gui.label.weight"))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(44), Sizing.content()));
        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), 0, 100)
                .setFromDiscreteValue(slotWeightInt)
                .decimalPlaces(0);
        slider.message(v -> Text.literal((int) Math.round(v) + "%"));
        slider.onChanged().subscribe(v -> slotWeightInt = (int) Math.round(v));
        row.child(w(slider));
        return row;
    }

    // ── 빠른 블록 그리드 ─────────────────────────────────

    private FlowLayout buildQuickGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 4, 0));
        int cols = 6;
        int btnW = (PANEL_WIDTH - 20 - 4 * (cols - 1)) / cols;
        int rows = (int) Math.ceil((double) QUICK_BLOCKS.length / cols);
        for (int r = 0; r < rows; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
            rowL.gap(4);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= QUICK_BLOCKS.length) break;
                final int fi = idx;
                String short5 = getShort(QUICK_BLOCKS[fi]);
                rowL.child(
                    Components.button(Text.literal(short5), b -> {
                            slots[selectedSlot] = QUICK_BLOCKS[fi];
                            slotBlockText = QUICK_BLOCKS[fi];
                            if (weights[selectedSlot] == 0) weights[selectedSlot] = 100;
                        })
                        .sizing(Sizing.fixed(btnW), Sizing.fixed(16))
                );
            }
            grid.child(rowL);
        }
        return grid;
    }

    // ── 텍스트 입력 ──────────────────────────────────────

    private FlowLayout textRow(String label, String initial,
                               java.util.function.Consumer<String> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(30), Sizing.content()));
        TextBoxComponent tb = Components.textBox(Sizing.fill(), initial);
        tb.onChanged().subscribe(v -> setter.accept(v));
        row.child(tb);
        return row;
    }

    // ── 유틸 ─────────────────────────────────────────────

    private String getShort(String blockId) {
        if (blockId == null || blockId.isEmpty()) return "---";
        String s = blockId.replace("minecraft:", "").replace("_block", "").replace("_", "");
        return s.length() > 5 ? s.substring(0, 5) : s;
    }

    private String buildExpr() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 9; i++) {
            if (slots[i] != null && !slots[i].isEmpty() && weights[i] > 0) {
                if (sb.length() > 0) sb.append(",");
                sb.append(String.format("%.0f%%%s", weights[i], slots[i]));
            }
        }
        return sb.length() > 0 ? sb.toString() : "stone";
    }
}



