package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.MirrorModeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RenderingModule;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * SETTINGS 패널 — owo-lib 마이그레이션.
 *
 * <p>테마 전환 + 실시간 미리보기/자동저장 토글 + 작업 속도.</p>
 */
public class OwoSettingsScreen extends BaseOwoEditorPanel {

    public OwoSettingsScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.settings"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 테마 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 테마"));
        boolean light = UIThemeManager.isLightMode();
        content.child(fullWidthBtn(
                light ? "☀ 라이트 모드 → 다크로 전환" : "🌙 다크 모드 → 라이트로 전환",
                b -> {
                    UIThemeManager.toggleThemeWithNotification();
                    persistSettings();
                    refreshOrReopen(new OwoSettingsScreen(null));
                }));

        // ── 옵션 토글 ─────────────────────────────────────
        content.child(sectionHeader("▶ 옵션"));
        content.child(buildToggleRow("실시간 미리보기", EditorState.get().previewEnabled, b -> {
            EditorState.get().previewEnabled = !EditorState.get().previewEnabled;
            persistSettings();
            refreshOrReopen(new OwoSettingsScreen(null));
        }));
        content.child(buildToggleRow("자동 저장", EditorState.get().autoSave, b -> {
            EditorState.get().autoSave = !EditorState.get().autoSave;
            persistSettings();
            refreshOrReopen(new OwoSettingsScreen(null));
        }));

        // ── 작업 속도 ─────────────────────────────────────
        content.child(sectionHeader("▶ 작업 속도"));
        content.child(buildSpeedRow());

        // ── 저장 / 초기화 ─────────────────────────────────
        content.child(sectionHeader("▶ 설정 관리"));
        content.child(halfBtnRow(
                "초기화", b -> {
                    EditorState state = EditorState.get();
                    state.previewEnabled = true;
                    state.autoSave = true;
                    state.speedTenths = 10;
                    persistSettings();
                    refreshOrReopen(new OwoSettingsScreen(null));
                },
                "설정 저장", b -> {
                    persistSettings();
                    RenderingModule.showToast("설정이 저장되었습니다", "success");
                }
        ));

        // ── 미러 모드 ────────────────────────────
        content.child(sectionHeader("▶ 미러 모드 (대칭 빌딩)"));
        EditorState f = EditorState.get();
        content.child(infoLabel("§8Alt+X/Y/Z 또는 버튼으로 토글"));
        FlowLayout mirrorRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        mirrorRow.gap(4).padding(Insets.of(0, 0, 4, 0));
        mirrorRow.child(ws(Components.button(Text.literal(f.mirrorX ? "§aX 켜짐" : "§8X 꺼짐"), b -> {
            MirrorModeManager.toggleX();
            persistSettings();
            refreshOrReopen(new OwoSettingsScreen(null));
        }), Sizing.fixed(60), Sizing.fixed(20)));
        mirrorRow.child(ws(Components.button(Text.literal(f.mirrorY ? "§aY 켜짐" : "§8Y 꺼짐"), b -> {
            MirrorModeManager.toggleY();
            persistSettings();
            refreshOrReopen(new OwoSettingsScreen(null));
        }), Sizing.fixed(60), Sizing.fixed(20)));
        mirrorRow.child(ws(Components.button(Text.literal(f.mirrorZ ? "§aZ 켜짐" : "§8Z 꺼짐"), b -> {
            MirrorModeManager.toggleZ();
            persistSettings();
            refreshOrReopen(new OwoSettingsScreen(null));
        }), Sizing.fixed(60), Sizing.fixed(20)));
        content.child(mirrorRow);
        content.child(fullWidthBtn("모두 해제", b -> {
            MirrorModeManager.clearAll();
            persistSettings();
            refreshOrReopen(new OwoSettingsScreen(null));
        }));

        // ── 모듈 상태 ─────────────────────────────────────
        content.child(sectionHeader("▶ 모듈 상태"));
        content.child(infoLabel("§8필수 종속은 항상 ✅"));
        content.child(buildModuleStatusRow("Core (편집/선택/도형) — 필수", true)); // 항상 로드
        content.child(buildModuleStatusRow("AI 어시스턴트 — 선택", ModuleAvailabilityRegistry.isAiLoaded()));
        content.child(buildModuleStatusRow("지형 편집 — 선택", ModuleAvailabilityRegistry.isTerrainLoaded()));
        content.child(buildModuleStatusRow("3D I/O (스키매틱) — 선택", ModuleAvailabilityRegistry.is3dioLoaded()));

        // ── 정보 ─────────────────────────────────────────
        content.child(sectionHeader("▶ BuildPali 정보"));
        content.child(infoLabel("§fBuildPali §7— Minecraft 건축 어시스턴트"));
        content.child(infoLabel("§7owo-lib 마이그레이션: 완료"));
        content.child(infoLabel("§7모듈 감지: " + ModuleAvailabilityRegistry.getSummary()));
    }

    private FlowLayout buildToggleRow(String label, boolean enabled,
            java.util.function.Consumer<ButtonComponent> onToggle) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(8).padding(Insets.of(0, 0, 4, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_TEXT)).sizing(Sizing.fill(), Sizing.content()));
        row.child(ws(Components.button(
                Text.literal(enabled ? "§a켜짐" : "§8꺼짐"), onToggle::accept),                 Sizing.fixed(48), Sizing.fixed(18)));
        return row;
    }

    private FlowLayout buildSpeedRow() {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 6, 0));
        col.child(infoLabel(String.format("§7현재: %.1f배", EditorState.get().speedTenths / 10.0)));

        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(4);
        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), 1, 30)
                .setFromDiscreteValue(EditorState.get().speedTenths)
                .decimalPlaces(0);
        slider.message(v -> Text.literal(String.format("%.1f×", Double.parseDouble(v) / 10.0)));
        slider.onChanged().subscribe(v -> {
            EditorState.get().speedTenths = (int) Math.round(v);
            persistSettings();
        });
        row.child(w(slider));
        col.child(row);
        return col;
    }

    private void persistSettings() {
        PanelConfig.SettingsData settings = PanelConfig.loadSettings();
        settings.theme = UIThemeManager.getTheme().name();
        settings.previewEnabled = EditorState.get().previewEnabled;
        settings.autoSave = EditorState.get().autoSave;
        settings.speedTenths = Math.max(1, Math.min(30, EditorState.get().speedTenths));
        settings.gizmoRenderStyle = EditorState.get().gizmoRenderStyle.name();
        settings.mirrorX = EditorState.get().mirrorX;
        settings.mirrorY = EditorState.get().mirrorY;
        settings.mirrorZ = EditorState.get().mirrorZ;
        settings.overlapResolutionPolicy = EditorState.get().overlapResolutionPolicy.name();
        PanelConfig.saveSettings(settings);
    }

    private FlowLayout buildModuleStatusRow(String label, boolean loaded) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        String status = loaded ? "§a✅" : "§c❌";
        row.child(Components.label(Text.literal(status + " §7" + label))
                .sizing(Sizing.fill(), Sizing.content()));
        return row;
    }
}
