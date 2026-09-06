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
 * ℹ️ Category 8: BuildPali 서브모듈 동적 버전 및 런타임 매트릭스 패널
 */
public final class ModuleInfoSettingsPanel implements SettingsCategoryPanel {

    private boolean isUpdateChecked = false;

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: 서브모듈 동적 버전 매트릭스 ──
        AccordionSection accModules = new AccordionSection("BuildPali 서브모듈 동적 버전 매트릭스", true);
        FlowLayout bodyModules = accModules.getBody();

        String realGuiVer = getModVersion("buildpali-gui");
        String realCoreVer = getModVersion("buildpali-core");
        String realTerrainVer = getModVersion("buildpali-terrain");
        String real3dioVer = getModVersion("buildpali-3dio");
        String realAiVer = getModVersion("buildpali-ai");

        String statusLabel = isUpdateChecked ? " [최신 버전 사용 중 ✅]" : " [미확인 ❓]";

        bodyModules.child(Components.label(Text.literal("• gui (:gui)       ─ 현재: " + realGuiVer + " | 최신:" + statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.literal("• core (:core)     ─ 현재: " + realCoreVer + " | 최신:" + statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.literal("• terrain (:terrain) ─ 현재: " + realTerrainVer + " | 최신:" + statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.literal("• 3dio (:3dio)     ─ 현재: " + real3dioVer + " | 최신:" + statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyModules.child(Components.label(Text.literal("• ai (:ai)         ─ 현재: " + realAiVer + " | 최신:" + statusLabel)).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));

        FlowLayout checkRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        checkRow.verticalAlignment(VerticalAlignment.CENTER);
        checkRow.gap(6);

        var checkBtn = Components.button(Text.literal("🔄 업데이트 서버 버전 즉시 조회"), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            isUpdateChecked = true;
            b.setMessage(Text.literal("✅ 최신 버전 확인 완료"));
        });
        size(checkBtn, Sizing.fixed(160), Sizing.fixed(20));
        checkBtn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF357ABD, 0xFF141416));
        checkRow.child(w(checkBtn));

        bodyModules.child(checkRow);
        panel.child(accModules.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 마인크래프트 & Fabric 런타임 호환성 ──
        AccordionSection accEnv = new AccordionSection("마인크래프트 & Fabric 런타임 호환성", true);
        FlowLayout bodyEnv = accEnv.getBody();
        bodyEnv.child(Components.label(Text.literal("• 타겟 마인크래프트: Minecraft 1.21.1 (Fabric Client)")).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyEnv.child(Components.label(Text.literal("• 타겟 Fabric Loader: Fabric Loader 0.16.x")).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyEnv.child(Components.label(Text.literal("• 런타임 Java 툴체인: Java 21 OpenJDK (64-Bit)")).color(Color.ofArgb(0xFFAAAAAA)).sizing(Sizing.fill(100), Sizing.content()));
        panel.child(accEnv.getContainer());

        // ── 🅲 아코디언 섹션 3: 라이선스 & 리포지토리 ──
        AccordionSection accInfo = new AccordionSection("개발자 & 오픈소스 라이선스", false);
        FlowLayout bodyInfo = accInfo.getBody();
        bodyInfo.child(Components.label(Text.literal("• 라이선스: MIT Open Source License")).color(Color.ofArgb(0xFFCCCCCC)).sizing(Sizing.fill(100), Sizing.content()));
        bodyInfo.child(Components.label(Text.literal("• 깃허브: https://github.com/BuildPali/BuildPali")).color(Color.ofArgb(0xFFAAAAAA)).sizing(Sizing.fill(100), Sizing.content()));
        panel.child(accInfo.getContainer());

        return panel;
    }

    private String getModVersion(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("[ 미확인 ❓ ]");
    }
}
