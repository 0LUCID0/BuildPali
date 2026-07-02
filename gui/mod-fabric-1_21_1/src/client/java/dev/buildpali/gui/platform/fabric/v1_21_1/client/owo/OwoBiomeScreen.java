package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * 바이옴 편집 owo 패널.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>바이옴 검색 (텍스트 필터)</li>
 *   <li>필터된 바이옴 리스트 (최대 12개, 스크롤 대응)</li>
 *   <li>Set(포인트) / Fill(선택 영역) 모드 토글</li>
 *   <li>선택된 바이옴을 크로스헤어/선택 영역에 적용</li>
 * </ul>
 *
 * @see WorldEditorPanelState#BIOME_LABELS
 * @see CommandBuilder#sendBiomeSetCommand(String)
 * @see CommandBuilder#sendBiomeFillCommand(String)
 */
public class OwoBiomeScreen extends BaseOwoEditorPanel {

    /** 검색어 (세션 동안 유지). */
    private static String searchQuery = "";
    /** 현재 선택된 바이옴 인덱스 ({@link WorldEditorPanelState#BIOME_LABELS} 기준). */
    private static int selectedBiome = 0;
    /** false = Set(포인트), true = Fill(선택 영역). */
    private static boolean fillMode = false;
    /** 리스트에 한 번에 보여줄 최대 바이옴 개수. */
    private static final int MAX_VISIBLE = 12;

    public OwoBiomeScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.biome"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {
        // ── 검색 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 바이옴 검색"));
        var searchBox = Components.textBox(Sizing.fill(100), searchQuery);
        searchBox.onChanged().subscribe(v -> {
            searchQuery = v == null ? "" : v;
            refresh();
        });
        content.child(w(searchBox));

        // ── 리스트 ────────────────────────────────────────
        content.child(sectionHeader("▶ 바이옴 선택"));
        int[] filtered = filterBiomes(searchQuery);
        int shown = Math.min(filtered.length, MAX_VISIBLE);
        for (int i = 0; i < shown; i++) {
            int biomeIdx = filtered[i];
            boolean active = selectedBiome == biomeIdx;
            String prefix = active ? "§a● " : "§8○ ";
            String shortId = WorldEditorPanelState.BIOME_IDS[biomeIdx].replace("minecraft:", "");
            content.child(fullWidthBtn(prefix + WorldEditorPanelState.BIOME_LABELS[biomeIdx]
                    + " §8(" + shortId + ")", b -> {
                selectedBiome = biomeIdx;
                refresh();
            }));
        }
        if (filtered.length > MAX_VISIBLE) {
            content.child(infoLabel("§8…외 " + (filtered.length - MAX_VISIBLE) + "개 (검색어로 좁혀주세요)"));
        }
        if (filtered.length == 0) {
            content.child(infoLabel("§c일치하는 바이옴 없음"));
        }

        // ── 모드 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 적용 모드"));
        content.child(halfBtnRow(
                (!fillMode ? "§a● " : "§8○ ") + "Set (포인트)",
                b -> { fillMode = false; refresh(); },
                (fillMode ? "§a● " : "§8○ ") + "Fill (선택 영역)",
                b -> { fillMode = true; refresh(); }));

        // ── 적용 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 실행"));
        String curLabel = validIndex() ? WorldEditorPanelState.BIOME_LABELS[selectedBiome] : "?";
        content.child(infoLabel("§7현재 선택: §f" + curLabel));
        content.child(fullWidthBtn("🌍 바이옴 적용 (즉시)", b -> {
            if (!validIndex()) {
                EditorState.get().showToast("§c바이옴을 먼저 선택하세요", true);
                return;
            }
            String biomeId = WorldEditorPanelState.BIOME_IDS[selectedBiome];
            if (fillMode) CommandBuilder.sendBiomeFillCommand(biomeId);
            else          CommandBuilder.sendBiomeSetCommand(biomeId);
        }));

        // AXIOM 도구 토글: 활성 시 크로스헤어에 원 프리뷰 + 좌클릭마다 연속 페인팅
        boolean toolActive = EditorState.get().biomeToolActive;
        String toolLabel = toolActive
                ? "§a● Biome 페인트 도구 ON — 월드 좌클릭 반복 (다시 클릭=OFF)"
                : "🖌 Biome 페인트 도구 활성화 (AXIOM 스타일)";
        content.child(fullWidthBtn(toolLabel, b -> {
            EditorState ed = EditorState.get();
            if (ed.biomeToolActive) {
                ed.deactivateBiomeTool();
            } else {
                if (!validIndex()) {
                    ed.showToast("§c바이옴을 먼저 선택하세요", true);
                    return;
                }
                ed.activateBiomeTool(WorldEditorPanelState.BIOME_IDS[selectedBiome], fillMode);
            }
            refresh();
        }));
    }

    /** {@link #searchQuery} 로 필터된 바이옴 인덱스 배열. 빈 검색어 = 모두. */
    private static int[] filterBiomes(String query) {
        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) {
            int[] all = new int[WorldEditorPanelState.BIOME_LABELS.length];
            for (int i = 0; i < all.length; i++) all[i] = i;
            return all;
        }
        java.util.List<Integer> hits = new java.util.ArrayList<>();
        for (int i = 0; i < WorldEditorPanelState.BIOME_LABELS.length; i++) {
            if (WorldEditorPanelState.BIOME_LABELS[i].toLowerCase().contains(q)
                    || WorldEditorPanelState.BIOME_IDS[i].toLowerCase().contains(q)) {
                hits.add(i);
            }
        }
        int[] out = new int[hits.size()];
        for (int i = 0; i < out.length; i++) out[i] = hits.get(i);
        return out;
    }

    private static boolean validIndex() {
        return selectedBiome >= 0 && selectedBiome < WorldEditorPanelState.BIOME_LABELS.length;
    }

    /** 임베디드/독립 스크린 모두에서 UI 재구성. */
    private void refresh() {
        if (this.client != null) this.client.setScreen(new OwoBiomeScreen(null));
    }
}

