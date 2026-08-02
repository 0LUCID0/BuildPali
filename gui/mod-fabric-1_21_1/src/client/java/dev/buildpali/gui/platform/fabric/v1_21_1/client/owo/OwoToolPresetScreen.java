package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ToolPresetManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;

/**
 * 도구 프리셋 관리 패널 — 저장 / 불러오기.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>내장 프리셋 5개 즉시 실행</li>
 *   <li>현재 도구 설정 저장</li>
 *   <li>Alt+1~5 단축키 안내</li>
 * </ul>
 */
public class OwoToolPresetScreen extends BaseOwoEditorPanel {

    private String saveName = "my_preset";
    private String saveSlot = "1";

    public OwoToolPresetScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.tool_preset"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 내장 프리셋 ───────────────────────────────────
        content.child(sectionHeader("▶ 내장 프리셋 (Alt+1~5)"));
        content.child(infoLabel("§8Alt+숫자 키로 즉시 실행"));

        List<ToolPresetManager.Preset> all = ToolPresetManager.getAllPresets();
        for (int i = 0; i < all.size(); i++) {
            ToolPresetManager.Preset p = all.get(i);
            final String slot = String.valueOf(i + 1);
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
            row.gap(4).padding(Insets.of(0, 0, 3, 0));

            row.child(
                Components.label(Text.literal("§b" + slot + ". §f" + p.name() + " §8(" + p.command() + ")"))
                    .color(Color.ofArgb(COL_TEXT))
                    .sizing(Sizing.fill(), Sizing.content())
            );
            row.child(ws(
                Components.button(Text.translatable("gui.button.play"), b ->
                        ToolPresetManager.activatePreset(slot)),
                Sizing.fixed(55), Sizing.fixed(18)
            ));
            content.child(row);
            content.child(infoLabel("§8" + p.description() + " | block=" + p.block() + ", r=" + p.radius() + ", biome=" + p.biome()));
        }

        // ── 현재 설정 저장 ────────────────────────────────
        content.child(sectionHeader("▶ 현재 설정 저장"));
        content.child(infoLabel("§8현재 브러시/도형 설정을 슬롯에 저장"));

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        nameRow.gap(4).padding(Insets.of(0, 0, 2, 0));
        nameRow.child(Components.label(Text.translatable("gui.label.name_prefix"))
                .sizing(Sizing.fixed(36), Sizing.content()));
        TextBoxComponent nameBox = Components.textBox(Sizing.fill(), saveName);
        nameBox.onChanged().subscribe(v -> saveName = v);
        nameRow.child(w(nameBox));
        content.child(nameRow);

        FlowLayout slotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        slotRow.gap(4).padding(Insets.of(0, 0, 4, 0));
        slotRow.child(Components.label(Text.translatable("gui.label.slot_prefix"))
                .sizing(Sizing.fixed(36), Sizing.content()));
        TextBoxComponent slotBox = Components.textBox(Sizing.fixed(40), saveSlot);
        slotBox.onChanged().subscribe(v -> saveSlot = v);
        slotRow.child(w(slotBox));
        slotRow.child(ws(
            Components.button(Text.translatable("gui.button.save"), b -> {
                ToolPresetManager.saveCurrentTool(normalizedSlot(saveSlot), saveName.isBlank() ? "preset" : saveName);
                if (this.client != null) this.client.setScreen(new OwoToolPresetScreen(null));
            }), Sizing.fill(), Sizing.fixed(18)
        ));
        content.child(slotRow);
    }

    private static String normalizedSlot(String slotText) {
        try {
            int slot = Integer.parseInt(slotText == null ? "1" : slotText.trim());
            if (slot < 1) slot = 1;
            if (slot > 5) slot = 5;
            return String.valueOf(slot);
        } catch (NumberFormatException e) {
            return "1";
        }
    }
}
