package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⚙ BuildPali 2열 IDE 표준 모달 설정창 (Settings Modal Coordinator)
 * SRP 원칙에 따라 카테고리 패널 개별 파일(KeybindingsSettingsPanel 등)로 렌더링을 위임한다.
 */
public final class BuildPaliSettingsModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;
    private FlowLayout modalOverlay;
    private FlowLayout detailPanel;
    private boolean ignoreFirstBackdropClick;
    private int selectedCategory = 0; // 0: 단축키, 1: UI테마, 2: 카메라, 3: 건축, 4: AI, 5: 모듈정보

    private final SettingsCategoryPanel keybindingsPanel = new KeybindingsSettingsPanel();
    private final SettingsCategoryPanel uiThemePanel = new UiThemeSettingsPanel();
    private final SettingsCategoryPanel cameraPanel = new CameraSettingsPanel();
    private final SettingsCategoryPanel buildingPanel = new BuildingSettingsPanel();
    private final SettingsCategoryPanel terrainPanel = new TerrainSettingsPanel();
    private final SettingsCategoryPanel models3DioPanel = new Models3DioSettingsPanel();
    private final SettingsCategoryPanel aiAgentPanel = new AiAgentSettingsPanel();
    private final SettingsCategoryPanel performancePanel = new PerformanceSettingsPanel();
    private final SettingsCategoryPanel moduleInfoPanel = new ModuleInfoSettingsPanel();

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen) {
        this(mainScreen, null);
    }

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        modalOverlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        modalOverlay.surface(Surface.flat(0x88000000));
        modalOverlay.horizontalAlignment(HorizontalAlignment.CENTER);
        modalOverlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        modalOverlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        FlowLayout card = Containers.verticalFlow(Sizing.fixed(520), Sizing.fixed(320));
        card.surface(Surface.flat(0xF1141416));
        card.padding(Insets.of(12));
        card.gap(10);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);

        var titleLabel = Components.label(Text.literal("⚙ BuildPali 환경 설정 & 단축키 커스텀"));
        titleLabel.color(Color.ofArgb(0xFF4A9EFF));
        header.child(titleLabel);

        header.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        header.child(w(closeBtn));

        card.child(header);

        FlowLayout sepHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sepHeader.surface(Surface.flat(0xFF2A2A2D));
        card.child(sepHeader);

        // 2. 바디 2열 분할 레이아웃
        FlowLayout bodySplit = Containers.horizontalFlow(Sizing.fill(100), Sizing.fill());
        bodySplit.gap(8);

        FlowLayout catPanel = Containers.verticalFlow(Sizing.fixed(130), Sizing.fill(100));
        catPanel.gap(2);

        catPanel.child(w(catBtn("⌨️ 단축키 설정", 0)));
        catPanel.child(w(catBtn("🎨 UI & 테마", 1)));
        catPanel.child(w(catBtn("🎥 카메라 & 뷰포트", 2)));
        catPanel.child(w(catBtn("🛠️ 건축 & 브러시", 3)));
        catPanel.child(w(catBtn("⛰️ 지형 & 노이즈", 4)));
        catPanel.child(w(catBtn("📦 3D 모델 & 스키매틱", 5)));
        catPanel.child(w(catBtn("🤖 AI 에이전트", 6)));
        catPanel.child(w(catBtn("⚡ 시스템 & 성능", 7)));
        catPanel.child(w(catBtn("ℹ️ 모듈 정보 & 버전", 8)));

        bodySplit.child(catPanel);

        FlowLayout sepVer = Containers.verticalFlow(Sizing.fixed(1), Sizing.fill(100));
        sepVer.surface(Surface.flat(0xFF2A2A2D));
        bodySplit.child(sepVer);

        detailPanel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        rebuildDetailPanel();

        bodySplit.child(detailPanel);
        card.child(bodySplit);

        // 3. 푸터
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.horizontalAlignment(HorizontalAlignment.RIGHT);

        var resetBtn = Components.button(Text.literal("기본값 복원"), b -> {
            FlowLayout confirmContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            confirmContent.gap(8);
            confirmContent.child(Components.label(Text.literal("⚠️ 정말로 모든 단축키 및 테마 설정을 기본값으로 복원하시겠습니까?")).color(Color.ofArgb(0xFFCCCCCC)));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
            btnRow.gap(6);

            var cancelBtn = Components.button(Text.literal("취소"), subB -> subModalHelper.closeSubModal());
            size(cancelBtn, Sizing.fixed(60), Sizing.fixed(18));
            cancelBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
            btnRow.child(w(cancelBtn));

            var doResetBtn = Components.button(Text.literal("복원 실행"), subB -> {
                EditorState.get().resetDefaults();
                BuildPaliKeybindingManager.get().resetAllDefaults();
                rebuildDetailPanel();
                subModalHelper.closeSubModal();
            });
            size(doResetBtn, Sizing.fixed(70), Sizing.fixed(18));
            doResetBtn.renderer(ButtonComponent.Renderer.flat(0xFFFF5555, 0xFFCC3333, 0xFF141416));
            btnRow.child(w(doResetBtn));

            confirmContent.child(btnRow);

            openSubModal("기본값 복원 확인", confirmContent);
        });
        size(resetBtn, Sizing.fixed(90), Sizing.fixed(20));
        resetBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        footer.child(w(resetBtn));

        footer.child(Components.label(Text.literal(" ")).sizing(Sizing.fixed(8), Sizing.content()));

        var okBtn = Components.button(Text.literal("저장 및 완료"), b -> closeModal());
        size(okBtn, Sizing.fixed(85), Sizing.fixed(20));
        okBtn.renderer(ButtonComponent.Renderer.flat(0xFF4A9EFF, 0xFF357ABD, 0xFF222224));
        footer.child(w(okBtn));

        card.child(footer);
        modalOverlay.child(card);
        UIButtonStyler.apply(modalOverlay);

        return modalOverlay;
    }

    private final BuildPaliSubModal subModalHelper = new BuildPaliSubModal();

    public void openSubModal(String titleText, FlowLayout content) {
        if (modalOverlay != null) {
            modalOverlay.child(subModalHelper.createSubModal(titleText, content, null));
            UIButtonStyler.apply(modalOverlay);
        }
    }

    private ButtonComponent catBtn(String title, int catIndex) {
        boolean active = selectedCategory == catIndex;
        var btn = Components.button(Text.literal(title), b -> {
            selectedCategory = catIndex;
            rebuildDetailPanel();
        });
        size(btn, Sizing.fixed(125), Sizing.fixed(20));
        btn.renderer(ButtonComponent.Renderer.flat(
                active ? 0xFF3A3A3C : 0xFF1E1E20,
                0xFF2A2A2D,
                0xFF141416
        ));
        return btn;
    }

    private void rebuildDetailPanel() {
        if (detailPanel == null) return;
        detailPanel.clearChildren();

        switch (selectedCategory) {
            case 0 -> detailPanel.child(keybindingsPanel.buildPanel(mainScreen));
            case 1 -> detailPanel.child(uiThemePanel.buildPanel(mainScreen));
            case 2 -> detailPanel.child(cameraPanel.buildPanel(mainScreen));
            case 3 -> detailPanel.child(buildingPanel.buildPanel(mainScreen));
            case 4 -> detailPanel.child(terrainPanel.buildPanel(mainScreen));
            case 5 -> detailPanel.child(models3DioPanel.buildPanel(mainScreen));
            case 6 -> detailPanel.child(aiAgentPanel.buildPanel(mainScreen));
            case 7 -> detailPanel.child(performancePanel.buildPanel(mainScreen));
            case 8 -> detailPanel.child(moduleInfoPanel.buildPanel(mainScreen));
        }
    }

    public void closeModal() {
        if (modalOverlay != null && modalOverlay.parent() != null) {
            modalOverlay.parent().removeChild(modalOverlay);
        }
        if (onClose != null) {
            onClose.run();
        }
    }
}
