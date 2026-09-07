package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.CheckboxComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Category 5: 3D 모델, 스키매틱 변환 & I/O 입출력 설정 패널 (EditorState 영구 바인딩)
 */
public final class Models3DioSettingsPanel implements SettingsCategoryPanel {

    private final String[] SCHEM_FORMAT_OPTIONS = {
            ".schem (Sponge Schematic - 1.13+ 표준)",
            ".nbt (Minecraft Structure Block)",
            ".litematica (Litematica Blueprint)",
            ".obj 3D (Wavefront 3D Mesh Voxelizer)"
    };

    private final String[] VOXEL_OPTIONS = {
            "Shell (표면 껍질 복셀화 - Thin Wall Filter)",
            "Solid (내부 밀폐 솔리드 채움)",
            "Wireframe Outline (3D 외각선 복셀화)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 스키매틱 포맷 & I/O ──
        AccordionSection accFormat = new AccordionSection("3D 스키매틱 내보내기/불러오기 포맷", true);
        FlowLayout bodyFormat = accFormat.getBody();

        // 1-1. 스키매틱 포맷 (콤보박스)
        FlowLayout fmtRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fmtRow.verticalAlignment(VerticalAlignment.CENTER);
        fmtRow.gap(6);
        var fmtLbl = Components.label(Text.literal("• 스키매틱 포맷 규격: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(fmtLbl, Text.literal("내보내기/불러오기에 사용할 3D 구조체 표준 파일 형식"));
        fmtRow.child(fmtLbl);
        var fmtCombo = createCombobox(SCHEM_FORMAT_OPTIONS, state.selectedSchemFormat, idx -> state.selectedSchemFormat = idx);
        tooltip(fmtCombo, Text.literal("최신 마인크래프트 빌드는 .schem 표준 규격을 권장합니다."));
        fmtRow.child(w(fmtCombo));
        bodyFormat.child(fmtRow);

        // 1-2. 옵션 체크박스
        FlowLayout airRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        airRow.verticalAlignment(VerticalAlignment.CENTER);
        airRow.gap(6);
        var airCheck = Components.checkbox(Text.literal("에어(Air) 공기 블록 포함 저장"));
        airCheck.checked(state.includeAir);
        airCheck.onChanged(val -> state.includeAir = val);
        tooltip(airCheck, Text.literal("구조체 바운딩 박스 내부의 공기 블록 데이터를 함께 저장/붙여넣기합니다."));
        airRow.child(w(airCheck));
        bodyFormat.child(airRow);

        FlowLayout entityRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        entityRow.verticalAlignment(VerticalAlignment.CENTER);
        entityRow.gap(6);
        var entityCheck = Components.checkbox(Text.literal("엔티티(Entities NBT) 데이터 포함"));
        entityCheck.checked(state.includeEntities);
        entityCheck.onChanged(val -> state.includeEntities = val);
        tooltip(entityCheck, Text.literal("액자, 아머스탠드, 몹 등 NBT 엔티티 데이터를 스키매틱에 함께 포함합니다."));
        entityRow.child(w(entityCheck));
        bodyFormat.child(entityRow);

        panel.child(accFormat.getContainer());

        // ── 아코디언 섹션 2: 3D 모델 메시 변환 & 복셀화 ──
        AccordionSection accVoxel = new AccordionSection("3D OBJ/GLTF 메시 복셀화 알고리즘", true);
        FlowLayout bodyVoxel = accVoxel.getBody();

        // 2-1. 복셀화 알고리즘 (콤보박스)
        FlowLayout voxelRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        voxelRow.verticalAlignment(VerticalAlignment.CENTER);
        voxelRow.gap(6);
        var voxelLbl = Components.label(Text.literal("• 3D 메시 복셀화 알고리즘: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(voxelLbl, Text.literal("3D 삼각 폴리곤 메시를 복셀 블록으로 변환하는 수학적 알고리즘"));
        voxelRow.child(voxelLbl);
        var voxelCombo = createCombobox(VOXEL_OPTIONS, state.selectedVoxelAlgo, idx -> state.selectedVoxelAlgo = idx);
        tooltip(voxelCombo, Text.literal("Shell: 겉표면만 생성, Solid: 내부 밀폐 채움, Wireframe: 모서리 외각선만 생성"));
        voxelRow.child(w(voxelCombo));
        bodyVoxel.child(voxelRow);

        // 2-2. 복셀 그리드 해상도 한도 (실제 maxVoxelResolution 바인딩)
        int initialVoxelRes = state.maxVoxelResolution > 0 ? state.maxVoxelResolution : 128;
        var resSlider = buildSliderRow("최대 복셀 해상도 한도:", 16, 256, initialVoxelRes, "vox", v -> state.maxVoxelResolution = v);
        tooltip(resSlider, Text.literal("3D 모델 복셀화 시 최대 바운딩 격자 해상도(16~256 vox). 높을수록 정밀하지만 메모리가 증가합니다."));
        bodyVoxel.child(resSlider);

        panel.child(accVoxel.getContainer());

        // ── 아코디언 섹션 3: 라이브러리 저장 경로 ──
        AccordionSection accDir = new AccordionSection("스키매틱 라이브러리 저장 경로", false);
        FlowLayout bodyDir = accDir.getBody();
        var dirLbl = Components.label(Text.literal("• 저장 디렉토리: .minecraft/buildpali/schematics/")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(dirLbl, Text.literal("BuildPali 스키매틱 및 모델 파일이 저장되는 클라이언트 로컬 폴더"));
        bodyDir.child(dirLbl);
        
        FlowLayout ioRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ioRow.verticalAlignment(VerticalAlignment.CENTER);
        ioRow.gap(6);
        var ioCheck = Components.checkbox(Text.literal("비동기 백그라운드 I/O 쓰레드 처리"));
        ioCheck.checked(state.asyncIo);
        ioCheck.onChanged(val -> state.asyncIo = val);
        tooltip(ioCheck, Text.literal("대형 스키매틱 로드/세이브 시 게임 틱 멈춤을 방지하기 위해 백그라운드 비동기 워커를 사용합니다."));
        ioRow.child(w(ioCheck));
        bodyDir.child(ioRow);

        panel.child(accDir.getContainer());

        return panel;
    }

    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
