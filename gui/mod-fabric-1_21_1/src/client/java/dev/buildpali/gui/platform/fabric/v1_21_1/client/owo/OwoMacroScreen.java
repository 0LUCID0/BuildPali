package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.MacroManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.MacroManager.MacroEntry;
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
 * 명령 매크로 관리 패널 — owo-lib 기반.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>내장 매크로 목록 표시 + 실행</li>
 *   <li>녹화 시작/중지</li>
 *   <li>저장된 매크로 관리</li>
 * </ul>
 */
public class OwoMacroScreen extends BaseOwoEditorPanel {

    private String newMacroName = "my_macro";

    public OwoMacroScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.macro"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 녹화 상태 ─────────────────────────────────────
        boolean rec = MacroManager.isRecording();
        if (rec) {
            content.child(sectionHeader("▲ 녹화 중: " + MacroManager.getRecordingName()));
            content.child(fullWidthBtn("■ 녹화 중지", b -> {
                MacroManager.stopRecording();
                if (this.client != null) this.client.setScreen(new OwoMacroScreen(null));
            }));
        } else {
            content.child(sectionHeader("▶ 새 매크로 녹화"));
            FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
            nameRow.gap(4).padding(Insets.of(0, 0, 3, 0));
            TextBoxComponent nameBox = Components.textBox(Sizing.fill(), newMacroName);
            nameBox.onChanged().subscribe(v -> newMacroName = v);
            nameRow.child(w(nameBox));
            nameRow.child(ws(
                Components.button(Text.translatable("gui.button.record"), b -> {
                    MacroManager.startRecording(newMacroName.isBlank() ? "untitled" : newMacroName);
                    if (this.client != null) this.client.setScreen(new OwoMacroScreen(null));
                }), Sizing.fixed(52), Sizing.fixed(18)
            ));
            content.child(nameRow);
        }

        // ── 매크로 목록 ───────────────────────────────────
        content.child(sectionHeader("▶ 저장된 매크로"));
        List<MacroEntry> all = MacroManager.getAllMacros();
        if (all.isEmpty()) {
            content.child(infoLabel("§8(매크로 없음)"));
        } else {
            for (MacroEntry macro : all) {
                content.child(buildMacroRow(macro));
            }
        }
    }

    private FlowLayout buildMacroRow(MacroEntry macro) {
        FlowLayout row = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        row.surface(Surface.flat(0xFF1E1E1E));
        row.padding(Insets.of(4, 6, 4, 6));
        row.gap(3);

        // 이름 + 설명
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        header.gap(4);
        header.child(
            Components.label(Text.literal("§f" + macro.name()))
                .sizing(Sizing.fill(), Sizing.content())
        );
        header.child(
            Components.label(Text.literal("§8" + macro.commands().size() + "개"))
                .sizing(Sizing.content(), Sizing.content())
        );
        row.child(header);

        if (!macro.description().isEmpty()) {
            row.child(
                Components.label(Text.literal("§8" + macro.description()))
                    .sizing(Sizing.fill(100), Sizing.content())
            );
        }

        // 버튼 행
        FlowLayout btns = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        btns.gap(4);
        btns.child(ws(
            Components.button(Text.translatable("gui.button.play"), b -> {
                MacroManager.playMacro(macro.name());
            }), Sizing.fill(), Sizing.fixed(18)
        ));
        // 내장 매크로가 아니면 삭제 버튼
        btns.child(ws(
            Components.button(Text.translatable("gui.button.trash"), b -> {
                MacroManager.deleteMacro(macro.name());
                if (this.client != null) this.client.setScreen(new OwoMacroScreen(null));
            }), Sizing.fixed(22), Sizing.fixed(18)
        ));
        row.child(btns);

        return row;
    }
}

