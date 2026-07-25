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
 * ⚡ Category 7: GPU 가속, 멀티스레드 큐 & 성능 시스템 정밀 패널 (Combobox & Checkbox)
 */
public final class PerformanceSettingsPanel implements SettingsCategoryPanel {

    private int selectedGpuAccel = 0; // 0: Instanced Arrays, 1: VBO Direct, 2: Compatibility
    private int selectedFpsLimit = 0; // 0: Unlimited, 1: 144 FPS, 2: 60 FPS
    private int selectedThreads = 0; // 0: Auto (CPU Cores), 1: 8 Threads, 2: 4 Threads

    private boolean occlusionCulling = true;
    private boolean autoGcCleanup = true;
    private boolean verboseLogging = false;

    private final String[] GPU_ACCEL_OPTIONS = {
            "🚀 OpenGL Instanced Arrays (최고 성능 GPU 가속)",
            "⚡ VBO Direct Buffer (표준 VBO 렌더링)",
            "🛡️ Compatibility Safe Mode (안전 호환 모드)"
    };

    private final String[] FPS_LIMIT_OPTIONS = {
            "⚡ 무제한 (Unlimited FPS)",
            "🎯 144 FPS (고주사율 모니터)",
            "💻 60 FPS (표준 저전력 모드)"
    };

    private final String[] THREAD_OPTIONS = {
            "🔥 Auto (시스템 CPU 코어 자동 감지)",
            "⚡ 8 Worker Threads (고성능 권장)",
            "💻 4 Worker Threads (표준 쿼드코어)",
            "🐢 1 Thread (단일 쓰레드)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: GPU 3D 렌더링 가속 ──
        AccordionSection accGpu = new AccordionSection("GPU 3D 인스턴싱 가속 & 렌더 프레임", true);
        FlowLayout bodyGpu = accGpu.getBody();

        // 1-1. GPU 가속 방식 (콤보박스)
        FlowLayout gpuRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        gpuRow.verticalAlignment(VerticalAlignment.CENTER);
        gpuRow.gap(6);
        gpuRow.child(Components.label(Text.literal("• GPU 3D 인스턴싱 가속: ")).color(Color.ofArgb(0xFFCCCCCC)));
        gpuRow.child(w(createCombobox(GPU_ACCEL_OPTIONS, selectedGpuAccel, idx -> selectedGpuAccel = idx)));
        bodyGpu.child(gpuRow);

        // 1-2. 3D 기즈모 FPS 한도 (콤보박스)
        FlowLayout fpsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fpsRow.verticalAlignment(VerticalAlignment.CENTER);
        fpsRow.gap(6);
        fpsRow.child(Components.label(Text.literal("• 3D 기즈모 렌더 FPS 한도: ")).color(Color.ofArgb(0xFFCCCCCC)));
        fpsRow.child(w(createCombobox(FPS_LIMIT_OPTIONS, selectedFpsLimit, idx -> selectedFpsLimit = idx)));
        bodyGpu.child(fpsRow);

        // 1-3. 시야 가림 숨김 렌더링 체크박스
        FlowLayout cullRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        cullRow.verticalAlignment(VerticalAlignment.CENTER);
        cullRow.gap(6);
        var cullCheck = Components.checkbox(Text.literal("3D 가상 청사진 Occlusion Culling (시야 가림 숨김)"));
        cullCheck.checked(occlusionCulling);
        cullCheck.onChanged(val -> occlusionCulling = val);
        cullRow.child((io.wispforest.owo.ui.core.Component) cullCheck);
        bodyGpu.child(cullRow);

        panel.child(accGpu.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 멀티스레드 블록 작업 큐 & 메모리 ──
        AccordionSection accThreads = new AccordionSection("멀티스레드 작업 큐 & 메모리 정돈", true);
        FlowLayout bodyThreads = accThreads.getBody();

        // 2-1. Worker 쓰레드 수 (콤보박스)
        FlowLayout threadRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        threadRow.verticalAlignment(VerticalAlignment.CENTER);
        threadRow.gap(6);
        threadRow.child(Components.label(Text.literal("• 백그라운드 Worker 쓰레드: ")).color(Color.ofArgb(0xFFCCCCCC)));
        threadRow.child(w(createCombobox(THREAD_OPTIONS, selectedThreads, idx -> selectedThreads = idx)));
        bodyThreads.child(threadRow);

        // 2-2. 1회 최대 메모리 락 용량 스텝 슬라이더 (512MB ~ 4096MB)
        FlowLayout memRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        memRow.verticalAlignment(VerticalAlignment.CENTER);
        memRow.gap(6);
        
        var memLabel = Components.label(Text.literal("• 메모리 락 한도: 1024 MB")).color(Color.ofArgb(0xFFCCCCCC));
        memRow.child(memLabel);

        var memSlider = Components.discreteSlider(Sizing.fixed(120), 256, 4096);
        memSlider.setFromDiscreteValue(1024);
        memSlider.onChanged().subscribe(v -> {
            int stepMb = (int) (Math.round(v / 256.0) * 256);
            memLabel.text(Text.literal("• 메모리 락 한도: " + stepMb + " MB"));
        });
        memRow.child((io.wispforest.owo.ui.core.Component) memSlider);
        bodyThreads.child(memRow);

        // 2-3. 자동 GC 정돈 체크박스
        FlowLayout gcRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        gcRow.verticalAlignment(VerticalAlignment.CENTER);
        gcRow.gap(6);
        var gcCheck = Components.checkbox(Text.literal("대형 3D 작업 완료 후 자동 JVM GC 메모리 정돈"));
        gcCheck.checked(autoGcCleanup);
        gcCheck.onChanged(val -> autoGcCleanup = val);
        gcRow.child((io.wispforest.owo.ui.core.Component) gcCheck);
        bodyThreads.child(gcRow);

        panel.child(accThreads.getContainer());

        // ── 🅲 아코디언 섹션 3: 시스템 로그 & 디버그 모드 ──
        AccordionSection accLog = new AccordionSection("시스템 로그 & 백엔드 디버그", false);
        FlowLayout bodyLog = accLog.getBody();

        FlowLayout logRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        logRow.verticalAlignment(VerticalAlignment.CENTER);
        logRow.gap(6);
        var logCheck = Components.checkbox(Text.literal("상세 백엔드 I/O 렌더링 디버그 로그 출력 (Verbose)"));
        logCheck.checked(verboseLogging);
        logCheck.onChanged(val -> verboseLogging = val);
        logRow.child((io.wispforest.owo.ui.core.Component) logCheck);
        bodyLog.child(logRow);

        panel.child(accLog.getContainer());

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
