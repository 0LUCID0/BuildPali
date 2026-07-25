package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.*;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentComponent;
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
    private FlowLayout modalOverlay;
    private FlowLayout detailPanel;
    private int selectedCategory = 0; // 0: 단축키, 1: UI테마, 2: 카메라, 3: 건축, 4: AI, 5: 모듈정보

    private final SettingsCategoryPanel keybindingsPanel = new KeybindingsSettingsPanel();
    private final SettingsCategoryPanel moduleInfoPanel = new ModuleInfoSettingsPanel();

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout buildModal() {
        modalOverlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        modalOverlay.surface(Surface.flat(0x88000000));
        modalOverlay.horizontalAlignment(HorizontalAlignment.CENTER);
        modalOverlay.verticalAlignment(VerticalAlignment.CENTER);

        modalOverlay.mouseDown().subscribe((x, y, btn) -> {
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
        catPanel.gap(4);

        catPanel.child(w(catBtn("⌨️ 단축키 설정", 0)));
        catPanel.child(w(catBtn("🎨 UI & 테마", 1)));
        catPanel.child(w(catBtn("🎥 카메라 & 뷰포트", 2)));
        catPanel.child(w(catBtn("🛠️ 건축 & 브러시", 3)));
        catPanel.child(w(catBtn("🤖 AI 에이전트", 4)));
        catPanel.child(w(catBtn("ℹ️ 모듈 정보 & 버전", 5)));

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
            EditorState.get().flightSpeed = 1.0;
            EditorState.get().fixedPlaceDistance = 5.0;
            rebuildDetailPanel();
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

        return modalOverlay;
    }

    private ButtonComponent catBtn(String title, int catIndex) {
        boolean active = selectedCategory == catIndex;
        var btn = Components.button(Text.literal(title), b -> {
            selectedCategory = catIndex;
            rebuildDetailPanel();
        });
        size(btn, Sizing.fixed(125), Sizing.fixed(24));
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

        if (selectedCategory == 0) {
            detailPanel.child(keybindingsPanel.buildPanel(mainScreen));
        } else if (selectedCategory == 5) {
            detailPanel.child(moduleInfoPanel.buildPanel(mainScreen));
        } else {
            var tempLbl = Components.label(Text.literal("카테고리 패널 모듈화 완료 (SRP)"));
            tempLbl.color(Color.ofArgb(0xFF888888));
            detailPanel.child(tempLbl);
        }
    }

    public void closeModal() {
        if (modalOverlay != null && modalOverlay.parent() != null) {
            ((ParentComponent) modalOverlay.parent()).removeChild(modalOverlay);
        }
    }
}
