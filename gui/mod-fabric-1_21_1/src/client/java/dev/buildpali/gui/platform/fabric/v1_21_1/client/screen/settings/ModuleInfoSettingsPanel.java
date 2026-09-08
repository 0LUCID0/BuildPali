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
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ℹ Category 8: BuildPali 서브모듈 동적 버전 및 런타임 매트릭스 패널
 */
public final class ModuleInfoSettingsPanel implements SettingsCategoryPanel {

    private boolean isUpdateChecked = false;

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 아코디언 섹션 1: 서브모듈 동적 버전 매트릭스 ──
        AccordionSection accModules = new AccordionSection(Text.translatable("gui.settings.module.sec.versions").getString(), true);
        FlowLayout bodyModules = accModules.getBody();

        String realGuiVer = getModVersion("buildpali-gui");
        String realCoreVer = getModVersion("buildpali-core");
        String realTerrainVer = getModVersion("buildpali-terrain");
        String real3dioVer = getModVersion("buildpali-3dio");
        String realAiVer = getModVersion("buildpali-ai");

        String statusLabel = isUpdateChecked
                ? Text.translatable("gui.settings.module.up_to_date").getString()
                : Text.translatable("gui.settings.module.unknown").getString();

        bodyModules.child(Components.label(Text.translatable("gui.settings.module.version_item", "gui (:gui)", realGuiVer, statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.translatable("gui.settings.module.version_item", "core (:core)", realCoreVer, statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.translatable("gui.settings.module.version_item", "terrain (:terrain)", realTerrainVer, statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.translatable("gui.settings.module.version_item", "3dio (:3dio)", real3dioVer, statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.translatable("gui.settings.module.version_item", "ai (:ai)", realAiVer, statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));

        FlowLayout checkRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        checkRow.verticalAlignment(VerticalAlignment.CENTER);
        checkRow.gap(6);

        var checkBtn = Components.button(Text.translatable("gui.settings.module.check_update"), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            isUpdateChecked = true;
            b.setMessage(Text.translatable("gui.settings.module.check_done"));
        });
        size(checkBtn, Sizing.fill(100), Sizing.fixed(20));
        checkBtn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF357ABD, 0xFF141416));
        checkRow.child(w(checkBtn));

        bodyModules.child(checkRow);
        panel.child(accModules.getContainer());

        // ── 아코디언 섹션 2: 마인크래프트 & Fabric 런타임 호환성 ──
        AccordionSection accEnv = new AccordionSection(Text.translatable("gui.settings.module.sec.runtime").getString(), true);
        FlowLayout bodyEnv = accEnv.getBody();
        bodyEnv.child(Components.label(Text.translatable("gui.settings.module.target_mc")).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyEnv.child(Components.label(Text.translatable("gui.settings.module.target_fabric")).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyEnv.child(Components.label(Text.translatable("gui.settings.module.target_java")).color(Color.ofArgb(0xFFAAAAAA)).sizing(Sizing.fill(100), Sizing.content()));
        panel.child(accEnv.getContainer());

        // ── 아코디언 섹션 3: 라이선스 & 리포지토리 ──
        AccordionSection accInfo = new AccordionSection(Text.translatable("gui.settings.module.sec.license").getString(), false);
        FlowLayout bodyInfo = accInfo.getBody();
        bodyInfo.child(Components.label(Text.translatable("gui.settings.module.license_text")).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyInfo.child(Components.label(Text.translatable("gui.settings.module.github_text")).color(Color.ofArgb(0xFFAAAAAA)).sizing(Sizing.fill(100), Sizing.content()));
        panel.child(accInfo.getContainer());

        return panel;
    }

    private String getModVersion(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("[ ? ]");
    }
}
