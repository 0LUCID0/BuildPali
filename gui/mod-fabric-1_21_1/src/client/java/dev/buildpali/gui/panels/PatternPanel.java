package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Pattern Panel — 9-슬롯 시각적 블록 팔레트 + 가중치
 */
public class PatternPanel extends BasePanel {

    private static final String[] COMMON_BLOCKS = {
        "stone","dirt","grass_block","sand","gravel","oak_planks","bricks",
        "stone_bricks","cobblestone","oak_log","glass","white_wool",
        "terracotta","quartz_block","iron_block","gold_block","diamond_block",
        "obsidian","netherrack","end_stone","prismarine","purpur_block","hay_block","diorite"
    };

    private final String[] slots   = new String[]{"stone","","","","","","","",""};
    private final double[] weights = new double[]{100, 0, 0, 0, 0, 0, 0, 0, 0};
    private int selectedSlot = 0;

    private TextInputWidget slotBlockInput;
    private SliderWidget slotWeightSlider;
    private LabelWidget patternPreviewLabel;

    public PatternPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;

        // 9슬롯 그리드 (3x3)
        addWidget(new LabelWidget(cx, cy, "▶ 팔레트 슬롯 (3×3)", 0xFFFFAA00));
        cy += 16;
        int slotSize = Math.min(40, (cw - 2*6) / 3);
        for (int i = 0; i < 9; i++) {
            final int si = i;
            int col = i % 3, row = i / 3;
            int bx = cx + col * (slotSize + 6);
            int by = cy + row * (slotSize + 6);
            String label = getSlotLabel(i) + "\n" + String.format("%.0f%%", weights[i]);
            addWidget(new ButtonWidget(bx, by, slotSize, slotSize,
                Text.literal(getSlotLabel(i)),
                b -> {
                    selectedSlot = si;
                    if (slotBlockInput != null) slotBlockInput.setText(slots[si] != null ? slots[si] : "");
                    if (slotWeightSlider != null) slotWeightSlider.setValue(weights[si]);
                }));
        }
        cy += 3 * (slotSize + 6) + 8;

        // 슬롯 편집
        addWidget(new LabelWidget(cx, cy, "▶ 슬롯 편집", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "블록:", 0xFFFFFFFF));
        slotBlockInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("stone"));
        addWidget(slotBlockInput);
        cy += 28;
        addWidget(new LabelWidget(cx, cy, "가중치:", 0xFFFFFFFF));
        slotWeightSlider = new SliderWidget(cx + 40, cy, cw - 40, 20, 0, 100, 100);
        addWidget(slotWeightSlider);
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("슬롯 저장"),
            b -> {
                slots[selectedSlot] = slotBlockInput.getText();
                weights[selectedSlot] = slotWeightSlider.getValue();
                updatePreview();
            }));
        cy += 32;

        // 빠른 블록 선택
        addWidget(new LabelWidget(cx, cy, "▶ 빠른 선택", 0xFFFFAA00));
        cy += 16;
        int qCols = 6, qBw = (cw - (qCols-1)*3) / qCols;
        for (int i = 0; i < Math.min(COMMON_BLOCKS.length, 24); i++) {
            final int bi = i;
            int col = i % qCols, row = i / qCols;
            int bx = cx + col * (qBw + 3);
            int by = cy + row * 22;
            String shortName = COMMON_BLOCKS[i].replace("_block","").replace("_","").substring(0,
                Math.min(5, COMMON_BLOCKS[i].replace("_block","").replace("_","").length()));
            addWidget(new ButtonWidget(bx, by, qBw, 18, Text.literal(shortName),
                b -> {
                    slots[selectedSlot] = COMMON_BLOCKS[bi];
                    if (slotBlockInput != null) slotBlockInput.setText(COMMON_BLOCKS[bi]);
                    if (weights[selectedSlot] == 0) weights[selectedSlot] = 100;
                    updatePreview();
                }));
        }
        int qRows = (int) Math.ceil(Math.min(COMMON_BLOCKS.length, 24) / (double) qCols);
        cy += qRows * 22 + 8;

        // 패턴 미리보기 + 적용
        addWidget(new LabelWidget(cx, cy, "▶ 패턴 표현식", 0xFFFFAA00));
        cy += 16;
        patternPreviewLabel = new LabelWidget(cx, cy, buildExpr(), 0xFFAAAAAA);
        addWidget(patternPreviewLabel);
        cy += 20;
        addWidget(new ButtonWidget(cx, cy, cw, 20, Text.literal("✔ 패턴 적용 (Fill)"),
            b -> CommandBuilder.sendPatternSetCommand(buildExpr())));
    }

    private void updatePreview() {
        if (patternPreviewLabel != null) patternPreviewLabel.setText(buildExpr());
    }

    private String getSlotLabel(int i) {
        if (slots[i] == null || slots[i].isEmpty()) return (i+1) + "";
        String s = slots[i].replace("minecraft:", "").replace("_", " ");
        return s.length() > 6 ? s.substring(0, 5) + "." : s;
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

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

