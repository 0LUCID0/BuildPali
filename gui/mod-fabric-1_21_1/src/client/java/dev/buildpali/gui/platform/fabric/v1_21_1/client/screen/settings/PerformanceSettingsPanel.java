package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildPow2SliderRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSteppedSliderRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
 * ⚡ Category 7: GPU 가속, 멀티스레드 큐 & 성능 시스템 정밀 패널 (EditorState 영구 바인딩)
 */
public final class PerformanceSettingsPanel implements SettingsCategoryPanel {

    private String[] getGpuAccelOptions() {
        return new String[] {
            Text.translatable("gui.settings.perf.gpu.opt1").getString(),
            Text.translatable("gui.settings.perf.gpu.opt2").getString(),
            Text.translatable("gui.settings.perf.gpu.opt3").getString()
        };
    }

    private String[] getFpsLimitOptions() {
        return new String[] {
            Text.translatable("gui.settings.perf.fps.opt1").getString(),
            Text.translatable("gui.settings.perf.fps.opt2").getString(),
            Text.translatable("gui.settings.perf.fps.opt3").getString()
        };
    }

    private String[] getThreadOptions() {
        return new String[] {
            Text.translatable("gui.settings.perf.threads.opt1").getString(),
            Text.translatable("gui.settings.perf.threads.opt2").getString(),
            Text.translatable("gui.settings.perf.threads.opt3").getString(),
            Text.translatable("gui.settings.perf.threads.opt4").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: GPU 3D 렌더링 가속 ──
        AccordionSection accGpu = new AccordionSection(Text.translatable("gui.settings.perf.sec.gpu").getString(), true);
        FlowLayout bodyGpu = accGpu.getBody();

        // 1-1. GPU 가속 방식 (콤보박스)
        FlowLayout gpuRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        gpuRow.verticalAlignment(VerticalAlignment.CENTER);
        gpuRow.gap(6);
        var gpuLbl = Components.label(Text.translatable("gui.settings.perf.gpu.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(gpuLbl, Text.translatable("gui.settings.perf.gpu.tip"));
        gpuRow.child(gpuLbl);
        var gpuCombo = createCombobox(getGpuAccelOptions(), state.selectedGpuAccel, idx -> state.selectedGpuAccel = idx);
        tooltip(gpuCombo, Text.translatable("gui.settings.perf.gpu.combo_tip"));
        gpuRow.child(w(gpuCombo));
        bodyGpu.child(gpuRow);

        // 1-2. 3D 기즈모 FPS 한도 (콤보박스)
        FlowLayout fpsRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fpsRow.verticalAlignment(VerticalAlignment.CENTER);
        fpsRow.gap(6);
        var fpsLbl = Components.label(Text.translatable("gui.settings.perf.fps.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(fpsLbl, Text.translatable("gui.settings.perf.fps.tip"));
        fpsRow.child(fpsLbl);
        var fpsCombo = createCombobox(getFpsLimitOptions(), state.selectedFpsLimit, idx -> state.selectedFpsLimit = idx);
        tooltip(fpsCombo, Text.translatable("gui.settings.perf.fps.combo_tip"));
        fpsRow.child(w(fpsCombo));
        bodyGpu.child(fpsRow);

        // 1-3. 시야 가림 숨김 렌더링 체크박스
        FlowLayout cullRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        cullRow.verticalAlignment(VerticalAlignment.CENTER);
        cullRow.gap(6);
        var cullCheck = Components.checkbox(Text.translatable("gui.settings.perf.cull.check"));
        cullCheck.checked(state.occlusionCulling);
        cullCheck.onChanged(val -> state.occlusionCulling = val);
        tooltip(cullCheck, Text.translatable("gui.settings.perf.cull.tip"));
        cullRow.child(w(cullCheck));
        bodyGpu.child(cullRow);

        panel.child(accGpu.getContainer());

        // ── 아코디언 섹션 2: 멀티스레드 블록 작업 큐 & 메모리 ──
        AccordionSection accThreads = new AccordionSection(Text.translatable("gui.settings.perf.sec.threads").getString(), true);
        FlowLayout bodyThreads = accThreads.getBody();

        // 2-1. Worker 쓰레드 수 (콤보박스)
        FlowLayout threadRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        threadRow.verticalAlignment(VerticalAlignment.CENTER);
        threadRow.gap(6);
        var threadLbl = Components.label(Text.translatable("gui.settings.perf.threads.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(threadLbl, Text.translatable("gui.settings.perf.threads.tip"));
        threadRow.child(threadLbl);
        var threadCombo = createCombobox(getThreadOptions(), state.selectedThreads, idx -> state.selectedThreads = idx);
        tooltip(threadCombo, Text.translatable("gui.settings.perf.threads.combo_tip"));
        threadRow.child(w(threadCombo));
        bodyThreads.child(threadRow);

        // 2-2. 1회 최대 메모리 락 용량 스텝 슬라이더 (512MB ~ 4096MB)
        var memSlider = buildPow2SliderRow(Text.translatable("gui.settings.perf.mem.label").getString(), 8, 12, state.memoryLockMb, Text.translatable("gui.settings.perf.mem.unit").getString(), v -> state.memoryLockMb = v);
        tooltip(memSlider, Text.translatable("gui.settings.perf.mem.tip"));
        bodyThreads.child(memSlider);

        // 2-3. 자동 GC 정돈 체크박스
        FlowLayout gcRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        gcRow.verticalAlignment(VerticalAlignment.CENTER);
        gcRow.gap(6);
        var gcCheck = Components.checkbox(Text.translatable("gui.settings.perf.gc.check"));
        gcCheck.checked(state.autoGcCleanup);
        gcCheck.onChanged(val -> state.autoGcCleanup = val);
        tooltip(gcCheck, Text.translatable("gui.settings.perf.gc.tip"));
        gcRow.child(w(gcCheck));
        bodyThreads.child(gcRow);

        panel.child(accThreads.getContainer());

        // ── 아코디언 섹션 3: 시스템 로그 & 디버그 모드 ──
        AccordionSection accLog = new AccordionSection(Text.translatable("gui.settings.perf.sec.log").getString(), false);
        FlowLayout bodyLog = accLog.getBody();

        FlowLayout logRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        logRow.verticalAlignment(VerticalAlignment.CENTER);
        logRow.gap(6);
        var logCheck = Components.checkbox(Text.translatable("gui.settings.perf.log.check"));
        logCheck.checked(state.verboseLogging);
        logCheck.onChanged(val -> state.verboseLogging = val);
        tooltip(logCheck, Text.translatable("gui.settings.perf.log.tip"));
        logRow.child(w(logCheck));
        bodyLog.child(logRow);

        panel.child(accLog.getContainer());

        // ── 아코디언 섹션 4: 외부 에디터 브릿지 (WebSocket) ──
        AccordionSection accBridge = new AccordionSection(Text.translatable("gui.settings.perf.sec.bridge").getString(), false);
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
            String url = urlBox.getText().trim();
            if (url.isEmpty()) url = "ws://localhost:3000";
            dev.buildpali.gui.integration.GuiEditorPackets.bpCommand("bp sys bridge connect " + url);
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            EditorState.get().showToast("Bridge connecting to " + url, false);
        });
        size(connectBtn, Sizing.fixed(70), Sizing.fixed(18));
        connectBtn.renderer(ButtonComponent.Renderer.flat(0xFF4A9EFF, 0xFF357ABD, 0xFF222224));
        tooltip(connectBtn, Text.translatable("gui.settings.perf.bridge.connect.tip"));
        btnRow.child(w(connectBtn));

        var disconnectBtn = Components.button(Text.translatable("gui.settings.perf.bridge.disconnect"), b -> {
            dev.buildpali.gui.integration.GuiEditorPackets.bpCommand("bp sys bridge disconnect");
            MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            EditorState.get().showToast("Bridge disconnected", false);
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
