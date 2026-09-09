package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Category 5: 3D 모델, 스키매틱 변환 & I/O 입출력 설정 패널 (EditorState 영구 바인딩)
 */
public final class Models3DioSettingsPanel implements SettingsCategoryPanel {

    private String[] getSchemFormatOptions() {
        return new String[] {
            Text.translatable("gui.settings.models.format.opt1").getString(),
            Text.translatable("gui.settings.models.format.opt2").getString(),
            Text.translatable("gui.settings.models.format.opt3").getString(),
            Text.translatable("gui.settings.models.format.opt4").getString()
        };
    }

    private String[] getVoxelOptions() {
        return new String[] {
            Text.translatable("gui.settings.models.voxel.opt1").getString(),
            Text.translatable("gui.settings.models.voxel.opt2").getString(),
            Text.translatable("gui.settings.models.voxel.opt3").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 스키매틱 포맷 & I/O ──
        AccordionSection accFormat = new AccordionSection(Text.translatable("gui.settings.models.sec.format").getString(), true);
        FlowLayout bodyFormat = accFormat.getBody();

        // 1-1. 스키매틱 포맷 (콤보박스)
        FlowLayout fmtRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fmtRow.verticalAlignment(VerticalAlignment.CENTER);
        fmtRow.gap(6);
        var fmtLbl = Components.label(Text.translatable("gui.settings.models.format.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(fmtLbl, Text.translatable("gui.settings.models.format.tip"));
        fmtRow.child(fmtLbl);
        var fmtCombo = createCombobox(getSchemFormatOptions(), state.selectedSchemFormat, idx -> state.selectedSchemFormat = idx);
        tooltip(fmtCombo, Text.translatable("gui.settings.models.format.combo_tip"));
        fmtRow.child(w(fmtCombo));
        bodyFormat.child(fmtRow);

        // 1-2. 옵션 체크박스
        FlowLayout airRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        airRow.verticalAlignment(VerticalAlignment.CENTER);
        airRow.gap(6);
        var airCheck = Components.checkbox(Text.translatable("gui.settings.models.air.check"));
        airCheck.checked(state.includeAir);
        airCheck.onChanged(val -> state.includeAir = val);
        tooltip(airCheck, Text.translatable("gui.settings.models.air.tip"));
        airRow.child(w(airCheck));
        bodyFormat.child(airRow);

        FlowLayout entityRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        entityRow.verticalAlignment(VerticalAlignment.CENTER);
        entityRow.gap(6);
        var entityCheck = Components.checkbox(Text.translatable("gui.settings.models.entity.check"));
        entityCheck.checked(state.includeEntities);
        entityCheck.onChanged(val -> state.includeEntities = val);
        tooltip(entityCheck, Text.translatable("gui.settings.models.entity.tip"));
        entityRow.child(w(entityCheck));
        bodyFormat.child(entityRow);

        panel.child(accFormat.getContainer());

        // ── 아코디언 섹션 2: 3D 모델 메시 변환 & 복셀화 ──
        AccordionSection accVoxel = new AccordionSection(Text.translatable("gui.settings.models.sec.voxel").getString(), true);
        FlowLayout bodyVoxel = accVoxel.getBody();

        // 2-1. 복셀화 알고리즘 (콤보박스)
        FlowLayout voxelRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        voxelRow.verticalAlignment(VerticalAlignment.CENTER);
        voxelRow.gap(6);
        var voxelLbl = Components.label(Text.translatable("gui.settings.models.voxel.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(voxelLbl, Text.translatable("gui.settings.models.voxel.tip"));
        voxelRow.child(voxelLbl);
        var voxelCombo = createCombobox(getVoxelOptions(), state.selectedVoxelAlgo, idx -> state.selectedVoxelAlgo = idx);
        tooltip(voxelCombo, Text.translatable("gui.settings.models.voxel.combo_tip"));
        voxelRow.child(w(voxelCombo));
        bodyVoxel.child(voxelRow);

        // 2-2. 복셀 그리드 해상도 한도 (실제 maxVoxelResolution 바인딩)
        int initialVoxelRes = state.maxVoxelResolution > 0 ? state.maxVoxelResolution : 128;
        var resSlider = buildSliderRow(Text.translatable("gui.settings.models.res.label").getString(), 16, 256, initialVoxelRes, Text.translatable("gui.settings.models.res.unit").getString(), v -> state.maxVoxelResolution = v);
        tooltip(resSlider, Text.translatable("gui.settings.models.res.tip"));
        bodyVoxel.child(resSlider);

        panel.child(accVoxel.getContainer());

        // ── 아코디언 섹션 3: 라이브러리 저장 경로 & I/O ──
        AccordionSection accDir = new AccordionSection(Text.translatable("gui.settings.models.sec.dir").getString(), true);
        FlowLayout bodyDir = accDir.getBody();
        var dirLbl = Components.label(Text.translatable("gui.settings.models.schem_dir.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(dirLbl, Text.translatable("gui.settings.models.schem_dir.tip"));
        bodyDir.child(dirLbl);

        var dirInput = Components.textBox(Sizing.fill(100), state.schematicDirectory != null ? state.schematicDirectory : "config/buildpali/schematics");
        dirInput.onChanged().subscribe(val -> state.schematicDirectory = val.trim());
        size(dirInput, Sizing.fill(100), Sizing.fixed(18));
        bodyDir.child(w(dirInput));

        FlowLayout ioRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ioRow.verticalAlignment(VerticalAlignment.CENTER);
        ioRow.gap(6);
        var ioCheck = Components.checkbox(Text.translatable("gui.settings.models.async.check"));
        ioCheck.checked(state.asyncIo);
        ioCheck.onChanged(val -> state.asyncIo = val);
        tooltip(ioCheck, Text.translatable("gui.settings.models.async.tip"));
        ioRow.child(w(ioCheck));

        var prettyCheck = Components.checkbox(Text.translatable("gui.settings.models.pretty_json.check"));
        prettyCheck.checked(state.exportPrettyJson);
        prettyCheck.onChanged(val -> state.exportPrettyJson = val);
        tooltip(prettyCheck, Text.translatable("gui.settings.models.pretty_json.tip"));
        ioRow.child(w(prettyCheck));

        bodyDir.child(ioRow);
        panel.child(accDir.getContainer());

        return panel;
    }

    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
