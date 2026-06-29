package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.widgets.*;
import dev.buildpali.gui.integration.CommandBuilder;

import net.minecraft.text.Text;

/**
 * Clipboard Panel — /bp clip copy|cut|paste|rotate|flip|clear|info|history
 */
public class ClipboardPanel extends BasePanel {

    private DropdownWidget rotateDegreesDropdown;
    private DropdownWidget flipAxisDropdown;

    public ClipboardPanel(int x, int y, int width, int height) {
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

        addWidget(new LabelWidget(cx, cy, "§l클립보드 관리", 0xFFFFFF));
        cy += 20;

        // ── 기본 복사/잘라내기/붙여넣기 ─────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 복사 / 잘라내기", 0xFFFFAA00));
        cy += 14;
        addWidget(new ButtonWidget(cx, cy, half, 22, Text.literal("📋 복사 (copy)"),
            b -> CommandBuilder.sendCopyCommandWithTracking()));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 22, Text.literal("✂ 잘라내기 (cut)"),
            b -> CommandBuilder.sendCommand("clip cut")));
        cy += 28;

        addWidget(new ButtonWidget(cx, cy, cw, 22, Text.literal("📌 붙여넣기 (paste)"),
            b -> CommandBuilder.sendPasteCommand()));
        cy += 32;

        // ── 회전 ─────────────────────────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 회전 각도 (axis=Y 기본)", 0xFFFFAA00));
        cy += 14;
        rotateDegreesDropdown = new DropdownWidget(cx, cy, cw - 80, 20, "90",
            new String[]{"90", "180", "270", "-90"});
        addWidget(rotateDegreesDropdown);
        addWidget(new ButtonWidget(cx + cw - 75, cy, 75, 20, Text.literal("🔄 회전"),
            b -> {
                String deg = rotateDegreesDropdown.getSelectedValue();
                int degrees = 90;
                try { degrees = Integer.parseInt(deg); } catch (NumberFormatException ignored) {}
                CommandBuilder.sendRotateCommand(degrees);
            }));
        cy += 28;

        // ── 뒤집기 ───────────────────────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 뒤집기 (flip)", 0xFFFFAA00));
        cy += 14;
        flipAxisDropdown = new DropdownWidget(cx, cy, cw - 80, 20, "north",
            new String[]{"north", "south", "east", "west", "up", "down", "me"});
        addWidget(flipAxisDropdown);
        addWidget(new ButtonWidget(cx + cw - 75, cy, 75, 20, Text.literal("↔ 뒤집기"),
            b -> CommandBuilder.sendFlipCommand(flipAxisDropdown.getSelectedValue())));
        cy += 28;

        // ── 클립보드 정보 / 초기화 ───────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 클립보드 관리", 0xFFFFAA00));
        cy += 14;
        addWidget(new ButtonWidget(cx, cy, half, 20, Text.literal("ℹ 클립보드 정보"),
            b -> CommandBuilder.sendCommand("clip info")));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("🗑 초기화 (clear)"),
            b -> CommandBuilder.sendCommand("clip clear")));
        cy += 28;

        // ── 클립보드 히스토리 ─────────────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 클립보드 히스토리", 0xFFFFAA00));
        cy += 14;
        int w3 = (cw - 8) / 3;
        addWidget(new ButtonWidget(cx, cy, w3, 20, Text.literal("목록"),
            b -> CommandBuilder.sendCommand("clip history list")));
        addWidget(new ButtonWidget(cx + w3 + 4, cy, w3, 20, Text.literal("↩ Undo"),
            b -> CommandBuilder.sendCommand("clip history undo")));
        addWidget(new ButtonWidget(cx + (w3 + 4) * 2, cy, w3, 20, Text.literal("↪ Redo"),
            b -> CommandBuilder.sendCommand("clip history redo")));
        cy += 28;

        // ── 클립보드 적용 변형 ────────────────────────────────
        addWidget(new LabelWidget(cx, cy, "▶ 클립보드 변형 적용", 0xFFFFAA00));
        cy += 14;
        addWidget(new ButtonWidget(cx, cy, half, 20, Text.literal("◻ Hollow 적용"),
            b -> CommandBuilder.sendCommand("clip apply hollow")));
        addWidget(new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("⊕ 중앙 배치"),
            b -> CommandBuilder.sendCommand("clip apply center stone")));
    }
}
