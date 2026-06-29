package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.SelectionGrabHandler;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.SliderWidget;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Selection Panel — AXIOM 스타일.
 *
 * <h3>AXIOM vs 버튼 방식</h3>
 * <ul>
 *   <li>🥇 AXIOM 방식: 선택 박스 페이스 핸들을 바라보고 <b>G키</b> → 드래그 → 확장/축소</li>
 *   <li>🥈 보조: 이 패널의 버튼으로 정확한 블록 수 확장/축소</li>
 * </ul>
 *
 * <h3>면 핸들 색상</h3>
 * <ul>
 *   <li>빨강 = X축 (-X/-X), 초록 = Y축 (위/아래), 파랑 = Z축 (북/남)</li>
 * </ul>
 */
public class SelectionPanel extends BasePanel {

    private LabelWidget selInfoLabel;
    private LabelWidget grabStatusLabel;
    private SliderWidget amountSlider;

    public SelectionPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15;
        int cy = y + 15;
        int cw = width - 30;
        int half = (cw - 8) / 2;

        // ── AXIOM 스타일 안내 ─────────────────────────────
        addWidget(new LabelWidget(cx, cy, "§e[G키] §f면 핸들 드래그 (AXIOM)", 0xFFFFAA00));
        cy += 14;
        grabStatusLabel = new LabelWidget(cx, cy, getGrabStatus(), 0xFFFFFFFF);
        addWidget(grabStatusLabel);
        cy += 14;
        selInfoLabel = new LabelWidget(cx, cy, getSelInfo(), 0xFFAAAAAA);
        addWidget(selInfoLabel);
        cy += 22;

        // ── 마법 지팡이 ───────────────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 선택 도구", 0xFFFFAA00));
        cy += 14;
        addWidget(new ButtonWidget(cx, cy, half, 22, Text.literal("🪄 Wand"), b -> CommandBuilder.sendWandCommand()));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 22, Text.literal("🎯 HPos1"),
            b -> CommandBuilder.sendSelHPos1Command()));
        cy += 28;
        addWidget(new ButtonWidget(cx, cy, half, 22, Text.literal("🎯 HPos2"),
            b -> CommandBuilder.sendSelHPos2Command()));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 22, Text.literal("🗺 청크 선택"),
            b -> CommandBuilder.sendCommand("sel chunk")));
        cy += 32;

        // ── 확장/축소 (보조 버튼) ─────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 확장/축소 (보조 — AXIOM은 핸들 드래그)", 0xFFFFAA00));
        cy += 14;
        addWidget(new LabelWidget(cx, cy, "블록 수:", 0xFFFFFF));
        amountSlider = new SliderWidget(cx + 40, cy, cw - 40, 20, 1, 64, 1);
        addWidget(amountSlider);
        cy += 28;

        // 방향별 확장
        int w3 = (cw - 8) / 3;
        addWidget(new LabelWidget(cx, cy, "확장:", 0xFFAAFF88));
        cy += 13;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("+X (동)"),
            b -> sendExpand("east")));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("+Y (위)"),
            b -> sendExpand("up")));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20, Text.literal("+Z (남)"),
            b -> sendExpand("south")));
        cy += 26;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("-X (서)"),
            b -> sendExpand("west")));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("-Y (↓)"),
            b -> sendExpand("down")));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20, Text.literal("-Z (북)"),
            b -> sendExpand("north")));
        cy += 28;

        // 방향별 축소
        addWidget(new LabelWidget(cx, cy, "축소:", 0xFFFF8888));
        cy += 13;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("-X (동)"),
            b -> sendContract("east")));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("-Y (위)"),
            b -> sendContract("up")));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20, Text.literal("-Z (남)"),
            b -> sendContract("south")));
        cy += 26;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("-X (서)"),
            b -> sendContract("west")));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("-Y (↓)"),
            b -> sendContract("down")));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20, Text.literal("-Z (북)"),
            b -> sendContract("north")));
        cy += 32;

        // ── Shift / Inset / Outset ────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 이동 / 전체 축소·확대", 0xFFFFAA00));
        cy += 14;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("Shift"),
            b -> sendShift()));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("Inset"),
            b -> sendInset()));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20, Text.literal("Outset"),
            b -> sendOutset()));
        cy += 32;

        // ── 초기화 ───────────────────────────────────────
        addWidget(new ButtonWidget(cx, cy, cw, 22, Text.literal("⬛ 선택 초기화"),
            b -> CommandBuilder.sendClearSelectionCommand()));
    }

    private void sendExpand(String dir) {
        int amount = (int) amountSlider.getValue();
        CommandBuilder.sendCommand("sel expand " + amount + " " + dir);
    }

    private void sendContract(String dir) {
        int amount = (int) amountSlider.getValue();
        CommandBuilder.sendCommand("sel contract " + amount + " " + dir);
    }

    private void sendShift() {
        int amount = (int) amountSlider.getValue();
        CommandBuilder.sendCommand("sel shift " + amount);
    }

    private void sendInset() {
        int amount = (int) amountSlider.getValue();
        CommandBuilder.sendCommand("sel inset " + amount);
    }

    private void sendOutset() {
        int amount = (int) amountSlider.getValue();
        CommandBuilder.sendCommand("sel outset " + amount);
    }

    private String getGrabStatus() {
        SelectionGrabHandler.Face hov = SelectionGrabHandler.getHoveredFace();
        SelectionGrabHandler.Face grb = SelectionGrabHandler.getGrabbedFace();
        if (SelectionGrabHandler.isGrabbing()) {
            return "§a⊞ GRAB 중: §e" + grb.name() + " §7(마우스 드래그)";
        }
        if (hov != SelectionGrabHandler.Face.NONE) {
            return "§b● 핸들 호버: §f" + hov.name() + " §7→ G키로 Grab";
        }
        return "§7○ 핸들 없음 §8— 선택 영역 면을 바라보세요";
    }

    private String getSelInfo() {
        EditorState s = EditorState.get();
        if (s.selectionPos1 != null && s.selectionPos2 != null) {
            BlockPos p1 = s.selectionPos1, p2 = s.selectionPos2;
            int dx = Math.abs(p2.getX() - p1.getX()) + 1;
            int dy = Math.abs(p2.getY() - p1.getY()) + 1;
            int dz = Math.abs(p2.getZ() - p1.getZ()) + 1;
            return "§7크기: §f" + dx + "×" + dy + "×" + dz
                + " §7(" + (long)dx*dy*dz + "블록)";
        }
        return "§7선택 영역 없음";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (grabStatusLabel != null) grabStatusLabel.setText(getGrabStatus());
        if (selInfoLabel != null) selInfoLabel.setText(getSelInfo());
        super.render(context, mouseX, mouseY, delta);
    }
}
