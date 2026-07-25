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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ℹ️ 모듈 실제 버전 동적 매트릭스 & 업데이트 확인 전담 패널
 */
public final class ModuleInfoSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(6);

        panel.child(Components.label(Text.literal("ℹ️ BuildPali 동적 시스템 & 모듈 상태")).color(Color.ofArgb(0xFF4A9EFF)));

        net.fabricmc.loader.api.FabricLoader loader = net.fabricmc.loader.api.FabricLoader.getInstance();

        String mcVer = net.minecraft.SharedConstants.getGameVersion().getName();
        String javaVer = System.getProperty("java.version");
        String loaderVer = loader.getModContainer("fabricloader")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.16.x");

        String fallbackVer = "미확인 (Unknown)";
        String guiVer = loader.getModContainer("buildpali")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(fallbackVer);
        String terrainVer = loader.getModContainer("buildpali-terrain")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(fallbackVer);
        String aiVer = loader.getModContainer("buildpali-ai")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(fallbackVer);
        String io3dVer = loader.getModContainer("buildpali-3dio")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(fallbackVer);

        panel.child(Components.label(Text.literal("🚀 BuildPali Overall  | 현재: v" + guiVer + " | 최신: [ 미확인 ❓ ]")).color(Color.ofArgb(0xFF55FF55)));
        panel.child(Components.label(Text.literal("• :gui (Client)      | 현재: v" + guiVer + " | 최신: [ 미확인 ❓ ]")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• :terrain (Engine)  | 현재: v" + terrainVer + " | 최신: [ 미확인 ❓ ]")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• :ai (LLM Agent)    | 현재: v" + aiVer + " | 최신: [ 미확인 ❓ ]")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• :3dio (3D Mesh)    | 현재: v" + io3dVer + " | 최신: [ 미확인 ❓ ]")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 런타임: 마인크래프트 v" + mcVer + " | Fabric Loader v" + loaderVer + " | Java v" + javaVer)).color(Color.ofArgb(0xFFAAAAAA)));

        FlowLayout updateRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        updateRow.verticalAlignment(VerticalAlignment.CENTER);

        var updateBtn = Components.button(Text.literal("🔄 최신 버전 업데이트 확인"), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        size(updateBtn, Sizing.fixed(160), Sizing.fixed(20));
        updateBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
        tooltip(updateBtn, Text.literal("BuildPali 최신 릴리스 및 모듈 버전 확인"));
        updateRow.child(w(updateBtn));

        panel.child(updateRow);
        return panel;
    }
}
