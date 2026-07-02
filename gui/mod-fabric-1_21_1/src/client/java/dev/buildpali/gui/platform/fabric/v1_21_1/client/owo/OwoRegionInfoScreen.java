package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * 선택 영역 통계 패널 — Axiom의 "Region Info" 패널과 동일한 기능.
 *
 * <h3>실시간 표시 정보</h3>
 * <ul>
 *   <li>선택 영역 크기 (X × Y × Z, 총 블록 수)</li>
 *   <li>Pos1 / Pos2 좌표</li>
 *   <li>중심 좌표</li>
 *   <li>예상 작업 시간 (대략적)</li>
 * </ul>
 */
public class OwoRegionInfoScreen extends BaseOwoEditorPanel {

    public OwoRegionInfoScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.region_info"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {
        EditorState f = EditorState.get();

        // ── 선택 영역 크기 ─────────────────────────────────
        content.child(sectionHeader("▶ 선택 영역 크기"));
        if (f.hasSelection && !f.selectionSize.isEmpty()) {
            content.child(bigLabel("§b" + f.selectionSize));
            content.child(infoLabel("§8P1: §7" + formatCoord(f.pos1)));
            content.child(infoLabel("§8P2: §7" + formatCoord(f.pos2)));

            // 중심 좌표 계산
            if (f.selectionPos1 != null && f.selectionPos2 != null) {
                int mx = (f.selectionPos1.getX() + f.selectionPos2.getX()) / 2;
                int my = (f.selectionPos1.getY() + f.selectionPos2.getY()) / 2;
                int mz = (f.selectionPos1.getZ() + f.selectionPos2.getZ()) / 2;
                content.child(infoLabel("§8중심: §7" + mx + ", " + my + ", " + mz));

                // 예상 작업량
                int volume = calcVolume();
                String estimate = estimateTime(volume);
                content.child(infoLabel("§8예상 fill 시간: §7" + estimate));
            }
        } else {
            content.child(infoLabel("§8선택 영역 없음"));
            content.child(infoLabel("§8Wand 도구로 Pos1, Pos2를 설정하세요"));
        }

        // ── 측정 도구 ─────────────────────────────────────
        content.child(sectionHeader("▶ 측정"));
        content.child(halfBtnRow(
                "📐 크기 측정",  b -> CommandBuilder.sendRegionSizeCommand(),
                "⊕ 중심 확인",  b -> CommandBuilder.sendRegionCenterCommand()
        ));
        content.child(halfBtnRow(
                "📊 블록 분포",  b -> CommandBuilder.sendRegionDistrCommand(),
                "🔄 HUD 갱신",  b -> {
                    if (this.client != null) this.client.setScreen(new OwoRegionInfoScreen(null));
                }
        ));

        // ── Pos 설정 ──────────────────────────────────────
        content.child(sectionHeader("▶ Pos 설정"));
        content.child(halfBtnRow(
                "📍 Pos1 (현재 위치)", b -> CommandBuilder.sendRegionPos1Command(),
                "📍 Pos2 (현재 위치)", b -> CommandBuilder.sendRegionPos2Command()
        ));
        content.child(fullWidthBtn("⬛ 선택 초기화",
                b -> CommandBuilder.sendClearSelectionCommand()));

        // ── HUD 통계 ──────────────────────────────────────
        content.child(sectionHeader("▶ HUD 설정"));
        boolean hudOn = f.showSelectionHud;
        content.child(halfBtnRow(
                hudOn ? "§aHUD 켜짐" : "§8HUD 꺼짐",
                b -> {
                    f.showSelectionHud = !f.showSelectionHud;
                    if (this.client != null) this.client.setScreen(new OwoRegionInfoScreen(null));
                },
                "기즈모 " + (f.showGizmo ? "§a켜짐" : "§8꺼짐"),
                b -> {
                    f.showGizmo = !f.showGizmo;
                    if (this.client != null) this.client.setScreen(new OwoRegionInfoScreen(null));
                }
        ));
    }

    // ── 헬퍼 ─────────────────────────────────────────────

    private FlowLayout bigLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.padding(Insets.of(0, 0, 4, 0));
        row.child(Components.label(Text.literal(text))
                .color(Color.ofArgb(0xFF4A9EFF))
                .sizing(Sizing.fill(100), Sizing.content()));
        return row;
    }

    private String formatCoord(String coords) {
        if (coords == null || coords.isEmpty()) return "미설정";
        return coords.length() > 22 ? coords.substring(0, 20) + "…" : coords;
    }

    private int calcVolume() {
        EditorState f = EditorState.get();
        if (f.selectionPos1 == null || f.selectionPos2 == null) return 0;
        int dx = Math.abs(f.selectionPos2.getX() - f.selectionPos1.getX()) + 1;
        int dy = Math.abs(f.selectionPos2.getY() - f.selectionPos1.getY()) + 1;
        int dz = Math.abs(f.selectionPos2.getZ() - f.selectionPos1.getZ()) + 1;
        return dx * dy * dz;
    }

    private String estimateTime(int volume) {
        // 대략 1000블록/초 처리 가정
        if (volume <= 0) return "?";
        if (volume < 1_000) return "< 1초";
        if (volume < 10_000) return String.format("%.1f초", volume / 1000.0);
        if (volume < 100_000) return String.format("%.0f초", volume / 1000.0);
        return String.format("%.1f분", volume / 60_000.0);
    }
}



