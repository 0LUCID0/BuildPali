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
 * SELECTION 패널 — owo-lib 마이그레이션 버전.
 *
 * <h3>바닐라 대비 추가된 기능</h3>
 * <ul>
 *   <li>선택 타입 전환 (Cuboid / Sphere / Cylinder / Polygon)</li>
 *   <li>expand/contract 수량 슬라이더</li>
 *   <li>Pos1 / Pos2 수동 설정</li>
 *   <li>크기/분포 측정 도구</li>
 * </ul>
 */
public class OwoSelectionScreen extends BaseOwoEditorPanel {

    private int expandAmount   = 5;
    private int contractAmount = 5;
    private int selTypeIndex   = 0;

    private static final String[] SEL_TYPE_LABELS = {"직육면체", "구형", "원통형", "폴리곤"};

    public OwoSelectionScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.selection"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 선택 타입 ─────────────────────────────────────
        content.child(sectionHeader("▶ 선택 타입"));
        content.child(buildTypeGrid());

        // ── 기본 도구 ─────────────────────────────────────
        content.child(sectionHeader("▶ 선택 도구"));
        content.child(fullWidthBtn("🪄  마법 지팡이 (Wand) 활성화",
                b -> CommandBuilder.sendWandCommand()));

        // ── 확대 / 축소 ───────────────────────────────────
        content.child(sectionHeader("▶ 영역 확대 / 축소"));
        content.child(buildSliderActionRow(
                "확대 칸수:", 1, 32, expandAmount,
                v -> expandAmount = v,
                "➕ 확대", b -> CommandBuilder.sendExpandCommand(expandAmount)));
        content.child(buildSliderActionRow(
                "축소 칸수:", 1, 32, contractAmount,
                v -> contractAmount = v,
                "➖ 축소", b -> CommandBuilder.sendContractCommand(contractAmount)));

        // ── Pos1 / Pos2 ───────────────────────────────────
        content.child(sectionHeader("▶ 위치 수동 지정"));
        content.child(halfBtnRow(
                "📍 Pos1 설정", b -> CommandBuilder.sendRegionPos1Command(),
                "📍 Pos2 설정", b -> CommandBuilder.sendRegionPos2Command()
        ));

        // ── 초기화 ────────────────────────────────────────
        content.child(sectionHeader("▶ 초기화"));
        content.child(fullWidthBtn("⬛  선택 초기화",
                b -> CommandBuilder.sendClearSelectionCommand()));

        // ── 측정 도구 ─────────────────────────────────────
        content.child(sectionHeader("▶ 정보 / 측정"));
        content.child(infoLabel("§7명령 실행 후 갱신됩니다"));
        content.child(halfBtnRow(
                "📐 크기 확인", b -> {
                    CommandBuilder.sendRegionSizeCommand();
                    // HUD에도 업데이트 (실제 응답은 서버에서 오지만 트리거)
                    EditorState.get().showSelectionHud = true;
                },
                "⊕ 중심 이동",  b -> CommandBuilder.sendRegionCenterCommand()
        ));
        content.child(fullWidthBtn("📊 블록 분포 분석",
                b -> CommandBuilder.sendRegionDistrCommand()));

        // ── HUD 토글 ─────────────────────────────
        content.child(sectionHeader("▶ RegionInfo HUD"));
        boolean hudOn = EditorState.get().showSelectionHud;
        content.child(halfBtnRow(
                hudOn ? "§aHUD 켜짐" : "§8HUD 꺼짐",
                b -> {
                    EditorState.get().showSelectionHud = !EditorState.get().showSelectionHud;
                    if (this.client != null)
                        this.client.setScreen(new OwoSelectionScreen(null));
                },
                "선택 초기화", b -> {
                    CommandBuilder.sendClearSelectionCommand();
                    EditorState.get().clearSelection();
                }
        ));
        content.child(infoLabel("§8게임 화면에서 선택 정보를 우측에 표시"));
    }

    // ── 선택 타입 버튼 그리드 (2 × 2) ──────────────────────

    private FlowLayout buildTypeGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 4, 0));

        int btnW = (PANEL_WIDTH - 20) / 2;

        for (int row = 0; row < 2; row++) {
            FlowLayout rowLayout = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowLayout.gap(4);
            for (int col = 0; col < 2; col++) {
                int idx = row * 2 + col;
                if (idx >= SEL_TYPE_LABELS.length) break;
                final int fi = idx;
                boolean sel = selTypeIndex == fi;
                rowLayout.child(
                    Components.button(
                            Text.literal(sel ? "§b✔ " + SEL_TYPE_LABELS[fi] : SEL_TYPE_LABELS[fi]),
                            b -> {
                                selTypeIndex = fi;
                                if (this.client != null)
                                    this.client.setScreen(new OwoSelectionScreen(null));
                            })
                        .sizing(Sizing.fixed(btnW), Sizing.fixed(18))
                );
            }
            grid.child(rowLayout);
        }
        return grid;
    }

    // ── 슬라이더 + 버튼 행 ─────────────────────────────────

    private FlowLayout buildSliderActionRow(
            String label, int min, int max, int initial,
            java.util.function.Consumer<Integer> setter,
            String btnLabel,
            java.util.function.Consumer<ButtonComponent> onPress) {

        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 3, 0));

        col.child(
            Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED))
        );

        FlowLayout ctrlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        ctrlRow.gap(4);

        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial)
                .decimalPlaces(0);
        slider.message(v -> Text.literal(String.valueOf((int) Double.parseDouble(v))));
        slider.onChanged().subscribe(v -> setter.accept((int) Math.round(v)));
        ctrlRow.child(slider);

        ctrlRow.child(
            Components.button(Text.literal(btnLabel), onPress::accept)
                .sizing(Sizing.fixed(60), Sizing.fixed(18))
        );

        col.child(ctrlRow);
        return col;
    }
}


