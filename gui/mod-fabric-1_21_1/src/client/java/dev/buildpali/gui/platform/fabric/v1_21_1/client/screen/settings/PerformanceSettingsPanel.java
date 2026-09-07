package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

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

    private final String[] GPU_ACCEL_OPTIONS = {
            "OpenGL Instanced Arrays (최고 성능 GPU 가속)",
            "⚡ VBO Direct Buffer (표준 VBO 렌더링)",
            "Compatibility Safe Mode (안전 호환 모드)"
    };

    private final String[] FPS_LIMIT_OPTIONS = {
            "⚡ 무제한 (Unlimited FPS)",
            "144 FPS (고주사율 모니터)",
            "60 FPS (표준 저전력 모드)"
    };

    private final String[] THREAD_OPTIONS = {
            "Auto (시스템 CPU 코어 자동 감지)",
            "⚡ 8 Worker Threads (고성능 권장)",
            "4 Worker Threads (표준 쿼드코어)",
            "1 Thread (단일 쓰레드)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: GPU 3D 렌더링 가속 ──
        AccordionSection accGpu = new AccordionSection("GPU 3D 인스턴싱 가속 & 렌더 프레임", true);
        FlowLayout bodyGpu = accGpu.getBody();

        // 1-1. GPU 가속 방식 (콤보박스)
        FlowLayout gpuRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        gpuRow.verticalAlignment(VerticalAlignment.CENTER);
        gpuRow.gap(6);
        var gpuLbl = Components.label(Text.literal("• GPU 3D 인스턴싱 가속: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(gpuLbl, Text.literal("기즈모 및 가상 프리뷰 복셀 렌더링 하드웨어 가속 방식"));
        gpuRow.child(gpuLbl);
        var gpuCombo = createCombobox(GPU_ACCEL_OPTIONS, state.selectedGpuAccel, idx -> state.selectedGpuAccel = idx);
        tooltip(gpuCombo, Text.literal("OpenGL Instanced Arrays는 단일 드로우콜로 수만 개 블록을 프레임 드랍 없이 렌더링합니다."));
        gpuRow.child(w(gpuCombo));
        bodyGpu.child(gpuRow);

        // 1-2. 3D 기즈모 FPS 한도 (콤보박스)
        FlowLayout fpsRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fpsRow.verticalAlignment(VerticalAlignment.CENTER);
        fpsRow.gap(6);
        var fpsLbl = Components.label(Text.literal("• 3D 기즈모 렌더 FPS 한도: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(fpsLbl, Text.literal("3D 뷰포트 오버레이의 최대 렌더 프레임 한도"));
        fpsRow.child(fpsLbl);
        var fpsCombo = createCombobox(FPS_LIMIT_OPTIONS, state.selectedFpsLimit, idx -> state.selectedFpsLimit = idx);
        tooltip(fpsCombo, Text.literal("프레임을 제한하면 백그라운드 GPU 전력 소모와 발열을 크게 줄일 수 있습니다."));
        fpsRow.child(w(fpsCombo));
        bodyGpu.child(fpsRow);

        // 1-3. 시야 가림 숨김 렌더링 체크박스
        FlowLayout cullRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        cullRow.verticalAlignment(VerticalAlignment.CENTER);
        cullRow.gap(6);
        var cullCheck = Components.checkbox(Text.literal("3D 가상 청사진 Occlusion Culling (시야 가림 숨김)"));
        cullCheck.checked(state.occlusionCulling);
        cullCheck.onChanged(val -> state.occlusionCulling = val);
        tooltip(cullCheck, Text.literal("플레이어 시야 뒤편이나 다른 블록에 가려진 내부 복셀을 렌더링 파이프라인에서 제외합니다."));
        cullRow.child(w(cullCheck));
        bodyGpu.child(cullRow);

        panel.child(accGpu.getContainer());

        // ── 아코디언 섹션 2: 멀티스레드 블록 작업 큐 & 메모리 ──
        AccordionSection accThreads = new AccordionSection("멀티스레드 작업 큐 & 메모리 정돈", true);
        FlowLayout bodyThreads = accThreads.getBody();

        // 2-1. Worker 쓰레드 수 (콤보박스)
        FlowLayout threadRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        threadRow.verticalAlignment(VerticalAlignment.CENTER);
        threadRow.gap(6);
        var threadLbl = Components.label(Text.literal("• 백그라운드 Worker 쓰레드: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(threadLbl, Text.literal("대규모 블록 복사, 붙여넣기, 회전 연산을 처리할 병렬 CPU 스레드 수"));
        threadRow.child(threadLbl);
        var threadCombo = createCombobox(THREAD_OPTIONS, state.selectedThreads, idx -> state.selectedThreads = idx);
        tooltip(threadCombo, Text.literal("Auto는 시스템의 유휴 CPU 논리 코어 수를 자동 감지하여 최적 할당합니다."));
        threadRow.child(w(threadCombo));
        bodyThreads.child(threadRow);

        // 2-2. 1회 최대 메모리 락 용량 스텝 슬라이더 (512MB ~ 4096MB)
        var memSlider = buildPow2SliderRow("메모리 락 한도:", 8, 12, state.memoryLockMb, "MB", v -> state.memoryLockMb = v);
        tooltip(memSlider, Text.literal("대용량 3D 지형/구조체 연산 시 사용할 최대 임시 힙 버퍼 크기 (256MB ~ 4096MB)"));
        bodyThreads.child(memSlider);

        // 2-3. 자동 GC 정돈 체크박스
        FlowLayout gcRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        gcRow.verticalAlignment(VerticalAlignment.CENTER);
        gcRow.gap(6);
        var gcCheck = Components.checkbox(Text.literal("대형 3D 작업 완료 후 자동 JVM GC 메모리 정돈"));
        gcCheck.checked(state.autoGcCleanup);
        gcCheck.onChanged(val -> state.autoGcCleanup = val);
        tooltip(gcCheck, Text.literal("수십만 블록 작업 직후 JVM 메모리 회수를 유도하여 메모리 누수를 방지합니다."));
        gcRow.child(w(gcCheck));
        bodyThreads.child(gcRow);

        panel.child(accThreads.getContainer());

        // ── 아코디언 섹션 3: 시스템 로그 & 디버그 모드 ──
        AccordionSection accLog = new AccordionSection("시스템 로그 & 백엔드 디버그", false);
        FlowLayout bodyLog = accLog.getBody();

        FlowLayout logRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        logRow.verticalAlignment(VerticalAlignment.CENTER);
        logRow.gap(6);
        var logCheck = Components.checkbox(Text.literal("상세 백엔드 I/O 렌더링 디버그 로그 출력 (Verbose)"));
        logCheck.checked(state.verboseLogging);
        logCheck.onChanged(val -> state.verboseLogging = val);
        tooltip(logCheck, Text.literal("개발 및 문제 진단을 위해 콘솔/로그 파일에 상세 트레이스 정보를 기록합니다."));
        logRow.child(w(logCheck));
        bodyLog.child(logRow);

        panel.child(accLog.getContainer());

        return panel;
    }

    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
