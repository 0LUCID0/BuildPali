package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.integration.SystemCommandHelper;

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

        // -- the external editor bridge (WebSocket) --
        AccordionSection accBridge = new AccordionSection(Text.translatable("gui.settings.perf.sec.bridge").getString(), true);
        FlowLayout bodyBridge = accBridge.getBody();

        var urlBox = Components.textBox(Sizing.expand(), "ws://localhost:3000");
        urlBox.setMaxLength(200);
        String currentUrl = getBridgeUrlReflect();   // the bridge's own URL while it runs
        if (currentUrl != null && !currentUrl.isBlank()) {
            urlBox.setText(currentUrl);
        }
        size(urlBox, Sizing.expand(), Sizing.fixed(20));

        var connectBtn = BPViewBuilder.squarePrimaryBtn(GuiIconResources.CONNECT, 20, "bridge.connect",
                Text.translatable("gui.settings.perf.bridge.connect.tip"), b -> {
            SystemCommandHelper.sendBridgeConnectCommand(urlBox.getText());
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });
        var disconnectBtn = BPViewBuilder.squareIconBtn(GuiIconResources.DISCONNECT, 20, "bridge.disconnect",
                Text.translatable("gui.settings.perf.bridge.disconnect.tip"), b -> {
            SystemCommandHelper.sendBridgeDisconnectCommand();
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        });

        // the URL and the two buttons that act on it in one row, the connection state under it
        FlowLayout urlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        urlRow.gap(4);
        urlRow.verticalAlignment(VerticalAlignment.CENTER);
        urlRow.child(w(urlBox)).child(w(connectBtn)).child(w(disconnectBtn));

        var urlLbl = Components.label(Text.translatable("gui.settings.perf.bridge.url.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(urlLbl, Text.translatable("gui.settings.perf.bridge.url.tip"));

        boolean bridgeConnected = isBridgeConnected();
        var statusLabel = Components.label(Text.translatable(
            bridgeConnected ? "gui.settings.perf.bridge.status.on" : "gui.settings.perf.bridge.status.off"));
        statusLabel.color(Color.ofArgb(bridgeConnected ? EditorStyle.semanticSuccessText() : EditorStyle.semanticDangerText()));

        FlowLayout bridgeGroup = SettingsLayout.group();
        bridgeGroup.child(urlLbl).child(urlRow).child(statusLabel);
        bodyBridge.child(bridgeGroup);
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
}
