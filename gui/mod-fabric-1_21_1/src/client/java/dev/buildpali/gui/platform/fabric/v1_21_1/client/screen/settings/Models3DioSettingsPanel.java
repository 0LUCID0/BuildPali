package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 📦 Category 5: 3D 모델 및 스키매틱 I/O 복셀화 설정 패널 (:3dio 모듈전용)
 */
public final class Models3DioSettingsPanel implements SettingsCategoryPanel {

    private int selectedFormat = 0; // 0: .schem, 1: .nbt, 2: .litematica, 3: .obj
    private int selectedVoxelAlgo = 0; // 0: Surface Shell, 1: Solid Fill, 2: Wireframe Outline

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: 스키매틱 포맷 & I/O ──
        AccordionSection accFormat = new AccordionSection("스키매틱 포맷 & I/O 엔진 코덱", true);
        FlowLayout bodyFormat = accFormat.getBody();

        // 1-1. 스키매틱 포맷 선택
        bodyFormat.child(Components.label(Text.literal("• 기본 저장/불러오기 스키매틱 포맷")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout formatRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        formatRow.gap(4);
        formatRow.child(w(fmtBtn("📦 .schem", 0)));
        formatRow.child(w(fmtBtn("🧊 .nbt", 1)));
        formatRow.child(w(fmtBtn("📜 .litematica", 2)));
        formatRow.child(w(fmtBtn("📐 .obj 3D", 3)));
        bodyFormat.child(formatRow);

        // 1-2. 옵션 토글
        bodyFormat.child(Components.label(Text.literal("• 에어(Air) 공기 블록 포함: 비활성화 (OFF)")).color(Color.ofArgb(0xFFCCCCCC)));
        bodyFormat.child(Components.label(Text.literal("• 엔티티(Entities NBT) 포함: 활성화 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));

        panel.child(accFormat.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 3D 모델 메시 변환 & 복셀화 ──
        AccordionSection accVoxel = new AccordionSection("3D OBJ/GLTF 메시 복셀화 알고리즘", true);
        FlowLayout bodyVoxel = accVoxel.getBody();

        // 2-1. 복셀화 알고리즘
        bodyVoxel.child(Components.label(Text.literal("• 3D 메시 복셀화(Voxelization) 알고리즘")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout voxelRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        voxelRow.gap(4);
        voxelRow.child(w(voxelBtn("🐚 표면 껍질 (Shell)", 0)));
        voxelRow.child(w(voxelBtn("🧱 내부 채움 (Solid)", 1)));
        voxelRow.child(w(voxelBtn("🖼️ 외각선 (Wireframe)", 2)));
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
        bodyDir.child(Components.label(Text.literal("• 비동기 백그라운드 I/O 쓰레드: 활성화 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(accDir.getContainer());

        return panel;
    }

    private ButtonComponent fmtBtn(String title, int index) {
        boolean active = selectedFormat == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedFormat = index;
        });
        size(btn, Sizing.fixed(75), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }

    private ButtonComponent voxelBtn(String title, int index) {
        boolean active = selectedVoxelAlgo == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedVoxelAlgo = index;
        });
        size(btn, Sizing.fixed(100), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF55FF55 : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }
}
