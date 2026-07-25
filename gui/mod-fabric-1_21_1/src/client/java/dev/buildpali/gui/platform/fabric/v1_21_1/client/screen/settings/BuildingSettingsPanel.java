package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

/**
 * 🛠️ Category 3: 블록 배치 스타일 & 그리드 스냅 전담 패널 (아코디언 구조)
 */
public final class BuildingSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        AccordionSection accPlace = new AccordionSection("블록 설치 & 배치 거리 규격", true);
        FlowLayout bodyPlace = accPlace.getBody();

        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row1.verticalAlignment(VerticalAlignment.CENTER);
        row1.child(Components.label(Text.literal("• 고정 설치 거리: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var distSlider = Components.discreteSlider(Sizing.fixed(130), 1, 50);
        distSlider.setFromDiscreteValue((int) Math.round(state.fixedPlaceDistance));
        distSlider.onChanged().subscribe(v -> state.fixedPlaceDistance = v);
        row1.child((io.wispforest.owo.ui.core.Component) distSlider);
        bodyPlace.child(row1);

        panel.child(accPlace.getContainer());

        AccordionSection accGrid = new AccordionSection("3D 그리드 스냅 & 바운딩 박스", true);
        FlowLayout bodyGrid = accGrid.getBody();
        bodyGrid.child(Components.label(Text.literal("• 3D 그리드 스냅 단위: 1 Block")).color(Color.ofArgb(0xFFCCCCCC)));
        bodyGrid.child(Components.label(Text.literal("• 선택 바운딩 박스 라인: Aqua Blue 1.5px")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(accGrid.getContainer());

        return panel;
    }
}
