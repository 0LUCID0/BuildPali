package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 📦 Category 5: 3D 모델 및 스키매틱 I/O 복셀화 설정 패널 (체크박스 UI 적용)
 */
public final class Models3DioSettingsPanel implements SettingsCategoryPanel {

    private int selectedFormat = 0; // 0: .schem, 1: .nbt, 2: .litematica, 3: .obj
    private int selectedVoxelAlgo = 0; // 0: Surface Shell, 1: Solid Fill, 2: Wireframe Outline
    private boolean includeAir = false;
    private boolean includeEntities = true;
    private boolean asyncIo = true;

    private final String[] FORMAT_OPTIONS = {
            "📦 .schem (Sponge v2/v3 표준)",
            "🧊 .nbt (Minecraft Vanilla)",
            "📜 .litematica (Litematica)",
            "📐 .obj (Wavefront 3D Mesh)"
    };

    private final String[] VOXEL_OPTIONS = {
            "🐚 표면 껍질 (Surface Shell)",
            "🧱 내부 채움 (Solid Fill)",
            "🖼️ 외각선 (Wireframe Outline)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: 스키매틱 포맷 & I/O ──
        AccordionSection accFormat = new AccordionSection("스키매틱 포맷 & I/O 엔진 코덱", true);
        FlowLayout bodyFormat = accFormat.getBody();

        // 1-1. 스키매틱 포맷 선택 (콤보박스)
        FlowLayout fmtRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fmtRow.verticalAlignment(VerticalAlignment.CENTER);
        fmtRow.gap(6);
        fmtRow.child(Components.label(Text.literal("• 기본 스키매틱 포맷: ")).color(Color.ofArgb(0xFFCCCCCC)));
        fmtRow.child(w(createCombobox(FORMAT_OPTIONS, selectedFormat, idx -> selectedFormat = idx)));
        bodyFormat.child(fmtRow);

        // 1-2. 옵션 체크박스
        FlowLayout airRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        airRow.verticalAlignment(VerticalAlignment.CENTER);
        airRow.gap(6);
        var airCheck = Components.checkbox(Text.literal("에어(Air) 공기 블록 포함 저장"));
        airCheck.checked(includeAir);
        airCheck.onChanged(val -> includeAir = val);
        airRow.child((io.wispforest.owo.ui.core.Component) airCheck);
        bodyFormat.child(airRow);

        FlowLayout entityRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        entityRow.verticalAlignment(VerticalAlignment.CENTER);
        entityRow.gap(6);
        var entityCheck = Components.checkbox(Text.literal("엔티티(Entities NBT) 데이터 포함"));
        entityCheck.checked(includeEntities);
        entityCheck.onChanged(val -> includeEntities = val);
        entityRow.child((io.wispforest.owo.ui.core.Component) entityCheck);
        bodyFormat.child(entityRow);

        panel.child(accFormat.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 3D 모델 메시 변환 & 복셀화 ──
        AccordionSection accVoxel = new AccordionSection("3D OBJ/GLTF 메시 복셀화 알고리즘", true);
        FlowLayout bodyVoxel = accVoxel.getBody();

        // 2-1. 복셀화 알고리즘 (콤보박스)
        FlowLayout voxelRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        voxelRow.verticalAlignment(VerticalAlignment.CENTER);
        voxelRow.gap(6);
        voxelRow.child(Components.label(Text.literal("• 3D 메시 복셀화 알고리즘: ")).color(Color.ofArgb(0xFFCCCCCC)));
        voxelRow.child(w(createCombobox(VOXEL_OPTIONS, selectedVoxelAlgo, idx -> selectedVoxelAlgo = idx)));
        bodyVoxel.child(voxelRow);

        // 2-2. 복셀 그리드 해상도 한도
        FlowLayout resRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        resRow.verticalAlignment(VerticalAlignment.CENTER);
        resRow.child(Components.label(Text.literal("• 최대 복셀 해상도 한도: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var resSlider = Components.discreteSlider(Sizing.fixed(130), 16, 256);
        resSlider.setFromDiscreteValue(128);
        resRow.child((io.wispforest.owo.ui.core.Component) resSlider);
        bodyVoxel.child(resRow);

        panel.child(accVoxel.getContainer());

        // ── 🅲 아코디언 섹션 3: 라이브러리 저장 경로 ──
        AccordionSection accDir = new AccordionSection("스키매틱 라이브러리 저장 경로", false);
        FlowLayout bodyDir = accDir.getBody();
        bodyDir.child(Components.label(Text.literal("• 저장 디렉토리: .minecraft/buildpali/schematics/")).color(Color.ofArgb(0xFFCCCCCC)));
        
        FlowLayout ioRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ioRow.verticalAlignment(VerticalAlignment.CENTER);
        ioRow.gap(6);
        var ioCheck = Components.checkbox(Text.literal("비동기 백그라운드 I/O 쓰레드 처리"));
        ioCheck.checked(asyncIo);
        ioCheck.onChanged(val -> asyncIo = val);
        ioRow.child((io.wispforest.owo.ui.core.Component) ioCheck);
        bodyDir.child(ioRow);
        bodyDir.child(ioRow);

        panel.child(accDir.getContainer());

        return panel;
    }

    private ButtonComponent createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        String currentLabel = options[currentIndex] + "  ▼";
        var btn = Components.button(Text.literal(currentLabel), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            int nextIdx = (currentIndex + 1) % options.length;
            onSelect.accept(nextIdx);
            b.setMessage(Text.literal(options[nextIdx] + "  ▼"));
        });
        size(btn, Sizing.fixed(200), Sizing.fixed(20));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        return btn;
    }
}
