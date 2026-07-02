package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * 지형/구조물 생성 owo 패널.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>나무 생성 (8종)</li>
 *   <li>광석 생성 (블록/크기/시도 횟수)</li>
 *   <li>노이즈 지형 (5종/스케일)</li>
 *   <li>미로 생성 (알고리즘 7종/벽 블록/방 크기/벽 두께)</li>
 *   <li>레이어 표현식</li>
 * </ul>
 *
 * @see WorldEditorPanelState#GEN_TREE_IDS
 * @see CommandBuilder#sendGenTreeCommand(String)
 */
public class OwoGenerateScreen extends BaseOwoEditorPanel {

    // 세션 유지 필드
    private static int    treeIdx     = 0;
    private static String oreBlock    = "diamond_ore";
    private static int    oreSize     = 8;
    private static int    oreCount    = 5;
    private static int    noiseIdx    = 0;
    private static double noiseScale  = 0.1;
    private static String mazeWall    = "stone_bricks";
    private static int    mazeRoom    = 3;
    private static int    mazeWallW   = 1;
    private static int    mazeAlgoIdx = 0;
    private static String layersExpr  = "3*stone,2*dirt,1*grass_block";

    public OwoGenerateScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.generate"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {
        // ── 나무 생성 ─────────────────────────────────────
        content.child(sectionHeader("▶ 나무 생성"));
        String[] trees = WorldEditorPanelState.GEN_TREE_LABELS;
        for (int i = 0; i < trees.length; i++) {
            final int idx = i;
            boolean active = treeIdx == idx;
            String label = (active ? "§a● " : "§8○ ") + trees[i];
            content.child(fullWidthBtn(label, b -> { treeIdx = idx; refresh(); }));
        }
        content.child(fullWidthBtn("🌲 선택 영역에 나무 생성 (즉시)",
                b -> CommandBuilder.sendGenTreeCommand(WorldEditorPanelState.GEN_TREE_IDS[treeIdx])));

        // AXIOM 스타일 나무 심기 도구: 활성 시 크로스헤어에 트리 실루엣 프리뷰
        // (GhostBlockRenderer#renderTreePreview) 표시, 좌클릭마다 gen tree 실행.
        boolean treeToolActive = EditorState.get().treePlantToolActive
                && WorldEditorPanelState.GEN_TREE_IDS[treeIdx].equals(EditorState.get().treePlantType);
        String treeToolLabel = treeToolActive
                ? "§a● 트리 심기 도구 ON — 월드 좌클릭으로 반복 심기 (다시 클릭=OFF)"
                : "🎯 트리 심기 도구 활성화 (AXIOM 프리뷰)";
        content.child(fullWidthBtn(treeToolLabel, b -> {
            EditorState ed = EditorState.get();
            if (ed.treePlantToolActive
                    && WorldEditorPanelState.GEN_TREE_IDS[treeIdx].equals(ed.treePlantType)) {
                ed.deactivateTreePlantTool();
            } else {
                ed.activateTreePlantTool(WorldEditorPanelState.GEN_TREE_IDS[treeIdx]);
            }
            refresh();
        }));

        // 재추첨(salt) 버튼: 도구 활성 상태에서만 노출. 클릭 시 salt 갱신 → 프리뷰 즉시 갱신.
        // 좌클릭 시 이 salt 가 서버로 전송되어 프리뷰-실제 결과 완전 일치 유지.
        if (treeToolActive) {
            long saltNow = EditorState.get().treePlantSalt;
            String saltLabel = saltNow == 0L
                    ? "🎲 재추첨 (현재: §7기본 결정적§r)"
                    : "🎲 재추첨 (현재: §b#" + Long.toHexString(saltNow & 0xFFFFFFL) + "§r)";
            content.child(fullWidthBtn(saltLabel, b -> {
                EditorState.get().rerollTreeSalt();
                refresh();
            }));
            content.child(fullWidthBtn("↺ 결정적 모드 (salt=0, 같은 위치→같은 나무)", b -> {
                EditorState.get().treePlantSalt = 0L;
                refresh();
            }));
        }

        // ── 광석 생성 ─────────────────────────────────────
        content.child(sectionHeader("▶ 광석 생성"));
        content.child(labelInputRow("블록:", oreBlock, v -> oreBlock = v));
        content.child(intSlider("크기:",  oreSize,  1, 64, v -> oreSize  = v));
        content.child(intSlider("시도:",  oreCount, 1, 32, v -> oreCount = v));
        content.child(fullWidthBtn("⛏ 광석 생성",
                b -> CommandBuilder.sendGenOreCommand(oreBlock, oreSize, oreCount)));

        // ── 노이즈 지형 ───────────────────────────────────
        content.child(sectionHeader("▶ 노이즈 지형"));
        String[] noises = WorldEditorPanelState.GEN_NOISE_LABELS;
        for (int i = 0; i < noises.length; i++) {
            final int idx = i;
            boolean active = noiseIdx == idx;
            content.child(fullWidthBtn((active ? "§a● " : "§8○ ") + noises[i],
                    b -> { noiseIdx = idx; refresh(); }));
        }
        content.child(doubleSlider("스케일:", noiseScale, 0.01, 1.0, v -> noiseScale = v));
        content.child(fullWidthBtn("🌊 노이즈 적용",
                b -> CommandBuilder.sendGenNoiseCommand(
                        WorldEditorPanelState.GEN_NOISE_IDS[noiseIdx], noiseScale)));

        // ── 미로 생성 ─────────────────────────────────────
        content.child(sectionHeader("▶ 미로 생성"));
        content.child(labelInputRow("벽 블록:", mazeWall, v -> mazeWall = v));
        content.child(intSlider("방 크기:", mazeRoom,  1, 20, v -> mazeRoom  = v));
        content.child(intSlider("벽 두께:", mazeWallW, 1, 5,  v -> mazeWallW = v));
        String[] algos = WorldEditorPanelState.GEN_MAZE_ALGO_LABELS;
        for (int i = 0; i < algos.length; i++) {
            final int idx = i;
            boolean active = mazeAlgoIdx == idx;
            content.child(fullWidthBtn((active ? "§a● " : "§8○ ") + algos[i],
                    b -> { mazeAlgoIdx = idx; refresh(); }));
        }
        content.child(fullWidthBtn("🏰 미로 생성",
                b -> CommandBuilder.sendGenMazeCommand(
                        mazeWall, mazeRoom, mazeWallW,
                        WorldEditorPanelState.GEN_MAZE_ALGO_IDS[mazeAlgoIdx])));

        // ── 레이어 생성 ───────────────────────────────────
        content.child(sectionHeader("▶ 레이어 생성"));
        content.child(infoLabel("§8형식: 3*stone,2*dirt,1*grass_block"));
        content.child(labelInputRow("식:", layersExpr, v -> layersExpr = v));
        content.child(fullWidthBtn("📐 레이어 적용",
                b -> CommandBuilder.sendGenLayersCommand(layersExpr)));
    }

    // ── UI 헬퍼 ────────────────────────────────────────────────────

    private FlowLayout labelInputRow(String label, String initial,
                                     java.util.function.Consumer<String> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(0, 0, 2, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(60), Sizing.content()));
        TextBoxComponent tb = Components.textBox(Sizing.fill(), initial);
        tb.onChanged().subscribe(setter::accept);
        row.child(w(tb));
        return row;
    }

    private FlowLayout intSlider(String label, int initial, int min, int max,
                                 java.util.function.IntConsumer setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(60), Sizing.content()));
        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial)
                .decimalPlaces(0);
        slider.message(v -> Text.literal(String.valueOf((int)Math.round(v))));
        slider.onChanged().subscribe(v -> setter.accept((int)Math.round(v)));
        row.child(w(slider));
        return row;
    }

    private FlowLayout doubleSlider(String label, double initial, double min, double max,
                                    java.util.function.DoubleConsumer setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(60), Sizing.content()));
        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial)
                .decimalPlaces(2);
        slider.message(v -> Text.literal(String.format("%.2f", v)));
        slider.onChanged().subscribe(setter::accept);
        row.child(w(slider));
        return row;
    }

    private void refresh() {
        if (this.client != null) this.client.setScreen(new OwoGenerateScreen(null));
    }
}




