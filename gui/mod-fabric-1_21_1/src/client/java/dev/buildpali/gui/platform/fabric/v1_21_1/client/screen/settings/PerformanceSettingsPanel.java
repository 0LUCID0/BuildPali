package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Settings: the external editor bridge (WebSocket). The GPU, FPS, culling, thread, memory, GC
 * and logging rows that were here set nothing and are gone.
 */
public final class PerformanceSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 아코디언 섹션 4: 외부 에디터 브릿지 (WebSocket) ──
        AccordionSection accBridge = new AccordionSection(Text.translatable("gui.settings.perf.sec.bridge").getString(), true);
        FlowLayout bodyBridge = accBridge.getBody();

        // 4-1. 연결 상태 표시
        boolean bridgeConnected = isBridgeConnected();
        var statusLabel = Components.label(Text.translatable(
            bridgeConnected ? "gui.settings.perf.bridge.status.on" : "gui.settings.perf.bridge.status.off"));
        statusLabel.color(Color.ofArgb(bridgeConnected ? 0xFF55FF55 : 0xFFFF5555));
        bodyBridge.child(statusLabel);

        // 4-2. URL 입력
        FlowLayout urlRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        urlRow.gap(4);
        var urlLbl = Components.label(Text.translatable("gui.settings.perf.bridge.url.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(urlLbl, Text.translatable("gui.settings.perf.bridge.url.tip"));
        urlRow.child(urlLbl);

        var urlBox = Components.textBox(Sizing.fill(100), "ws://localhost:3000");
        urlBox.setMaxLength(200);
        // Try to show current URL if bridge is active
        String currentUrl = getBridgeUrlReflect();
        if (currentUrl != null && !currentUrl.isBlank()) {
            urlBox.setText(currentUrl);
        }
        bodyBridge.child(urlRow);
        bodyBridge.child(w(urlBox));

        // 4-3. Connect / Disconnect 버튼
        FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        btnRow.gap(6);
        btnRow.verticalAlignment(VerticalAlignment.CENTER);

        var connectBtn = Components.button(Text.translatable("gui.settings.perf.bridge.connect"), b -> {
            dev.buildpali.gui.integration.SystemCommandHelper.sendBridgeConnectCommand(urlBox.getText());
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        size(connectBtn, Sizing.fixed(70), Sizing.fixed(18));
        connectBtn.renderer(ButtonComponent.Renderer.flat(0xFF4A9EFF, 0xFF357ABD, 0xFF222224));
        tooltip(connectBtn, Text.translatable("gui.settings.perf.bridge.connect.tip"));
        btnRow.child(w(connectBtn));

        var disconnectBtn = Components.button(Text.translatable("gui.settings.perf.bridge.disconnect"), b -> {
            dev.buildpali.gui.integration.SystemCommandHelper.sendBridgeDisconnectCommand();
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        size(disconnectBtn, Sizing.fixed(80), Sizing.fixed(18));
        disconnectBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(disconnectBtn, Text.translatable("gui.settings.perf.bridge.disconnect.tip"));
        btnRow.child(w(disconnectBtn));

        bodyBridge.child(btnRow);
        panel.child(accBridge.getContainer());

        return panel;
    }

    /** Reflection helper: query bridge connection status from the core module. */
    private static boolean isBridgeConnected() {
        try {
            Class<?> c = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            return Boolean.TRUE.equals(c.getMethod("isBridgeConnected").invoke(null));
        } catch (Throwable t) {
            return false;
        }
    }

    /** Reflection helper: get current bridge URL from the core module. */
    private static String getBridgeUrlReflect() {
        try {
            Class<?> c = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object url = c.getMethod("getBridgeUrl").invoke(null);
            return url instanceof String ? (String) url : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
