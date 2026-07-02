package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * 클립보드 조작 패널 — Axiom 스타일 Gizmo 컨트롤.
 *
 * <h3>Axiom 대비 개선</h3>
 * <ul>
 *   <li>붙여넣기 오프셋 X/Y/Z 슬라이더</li>
 *   <li>회전/뒤집기 버튼</li>
 *   <li>클립보드 크기 실시간 표시</li>
 *   <li>3D 프리뷰 ON/OFF (SelectionBoxRenderer 연동)</li>
 * </ul>
 */
public class OwoClipboardScreen extends BaseOwoEditorPanel {

    private int offsetX = 0, offsetY = 0, offsetZ = 0;

    public OwoClipboardScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.clipboard"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {
        EditorState f = EditorState.get();

        // ── 클립보드 상태 ─────────────────────────────────
        content.child(sectionHeader("▶ 클립보드 상태"));
        if (f.clipboardPreviewActive) {
            content.child(infoLabel("§a📋 크기: §f" + f.clipboardW + " × " + f.clipboardH + " × " + f.clipboardD));
            content.child(infoLabel("§8바라보는 블록에 초록 박스 + 축 화살표 표시"));
        } else {
            content.child(infoLabel("§8클립보드 비어 있음"));
        }

        // ── 기본 작업 ─────────────────────────────────────
        content.child(sectionHeader("▶ 기본 작업"));
        content.child(halfBtnRow(
                "📋 복사",
                b -> {
                    CommandBuilder.sendCopyCommandWithTracking();
                    if (this.client != null) this.client.setScreen(new OwoClipboardScreen(null));
                },
                "📌 붙여넣기",
                b -> {
                    String offsetArg = offsetX != 0 || offsetY != 0 || offsetZ != 0
                            ? String.format(" %d %d %d", offsetX, offsetY, offsetZ)
                            : "";
                    CommandBuilder.sendCommand("clip paste" + offsetArg);
                    EditorState.get().showToast("§f붙여넣기" + (offsetArg.isEmpty() ? "" : " 오프셋: " + offsetArg), false);
                }
        ));

        // ── 오프셋 (Gizmo 핸들 연동) ──────────────────────
        content.child(sectionHeader("▶ 붙여넣기 오프셋 (Gizmo)"));
        content.child(infoLabel("§83D 화살표 방향으로 이동할 블록 수"));
        content.child(buildOffsetRow("X (빨강):", offsetX, v -> offsetX = v));
        content.child(buildOffsetRow("Y (초록):", offsetY, v -> offsetY = v));
        content.child(buildOffsetRow("Z (파랑):", offsetZ, v -> offsetZ = v));
        content.child(fullWidthBtn("오프셋 초기화 (0,0,0)",
                b -> {
                    offsetX = offsetY = offsetZ = 0;
                    if (this.client != null) this.client.setScreen(new OwoClipboardScreen(null));
                }));

        // ── 변형 ──────────────────────────────────────────
        content.child(sectionHeader("▶ 변형"));
        content.child(halfBtnRow("↺ 90° 회전",  b -> CommandBuilder.sendRotateCommand(90),
                                  "↻ 270° 회전", b -> CommandBuilder.sendRotateCommand(270)));
        content.child(buildFlipRow());

        // ── 3D 프리뷰 토글 ────────────────────────────────
        content.child(sectionHeader("▶ 3D 프리뷰"));
        boolean prev = f.clipboardPreviewActive;
        content.child(halfBtnRow(
                prev ? "§a● 프리뷰 ON" : "§8○ 프리뷰 OFF",
                b -> {
                    f.clipboardPreviewActive = !f.clipboardPreviewActive;
                    if (this.client != null) this.client.setScreen(new OwoClipboardScreen(null));
                },
                "클립보드 비우기",
                b -> {
                    f.clearClipboard();
                    CommandBuilder.sendCommand("clip clear");
                    if (this.client != null) this.client.setScreen(new OwoClipboardScreen(null));
                }
        ));
    }

    // ── 오프셋 슬라이더 행 ───────────────────────────────

    private FlowLayout buildOffsetRow(String label, int initial,
                                       java.util.function.Consumer<Integer> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(55), Sizing.content()));
        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), -64, 64)
                .setFromDiscreteValue(initial)
                .decimalPlaces(0);
        slider.message(v -> Text.literal(String.valueOf((int)Math.round(v))));
        slider.onChanged().subscribe(v -> setter.accept((int)Math.round(v)));
        row.child(w(slider));
        return row;
    }

    // ── 뒤집기 버튼 행 ──────────────────────────────────

    private FlowLayout buildFlipRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(3).padding(Insets.of(0, 0, 4, 0));
        int btnW = (PANEL_WIDTH - 20 - 8) / 3;
        row.child(ws(Components.button(Text.translatable("gui.button.flip_x"),
                b -> CommandBuilder.sendFlipCommand("x")),
                Sizing.fixed(btnW), Sizing.fixed(20)));
        row.child(ws(Components.button(Text.translatable("gui.button.flip_y"),
                b -> CommandBuilder.sendFlipCommand("y")),
                Sizing.fixed(btnW), Sizing.fixed(20)));
        row.child(ws(Components.button(Text.translatable("gui.button.flip_z"),
                b -> CommandBuilder.sendFlipCommand("z")),
                Sizing.fixed(btnW), Sizing.fixed(20)));
        return row;
    }
}



