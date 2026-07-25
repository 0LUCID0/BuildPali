package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import io.wispforest.owo.ui.component.*;

@Environment(EnvType.CLIENT)
public final class BuildPaliStatusBar {

    private LabelComponent statusHintLabel;
    private LabelComponent statusCameraModeLabel;
    private LabelComponent statusPlaceModeLabel;
    private LabelComponent statusSpeedLabel;
    private LabelComponent statusDistanceLabel;
    private DiscreteSliderComponent statusSpeedSlider;
    private DiscreteSliderComponent statusDistanceSlider;
    private TextBoxComponent statusSpeedTextBox;
    private TextBoxComponent statusDistanceTextBox;

    public BuildPaliStatusBar() {}

    public void build(FlowLayout statusBar) {
        EditorState state = 
            EditorState.get();

        // 0. 단일 에디터 모드 토글 (수동 ↔ AI)
        LabelComponent statusEditorModeLabel = Components.label(Text.literal("🛠️ 수동 모드"));
        statusEditorModeLabel.color(Color.ofArgb(0xFF4A9EFF));
        statusEditorModeLabel.sizing(Sizing.content(), Sizing.content());
        tooltip(statusEditorModeLabel, Text.literal("클릭: [🛠️ 수동 건축 모드] ↔ [🤖 AI 자동 모드] 전환"));
        final boolean[] isAiMode = {false};
        statusEditorModeLabel.mouseDown().subscribe((mouseX, mouseY, button) -> {
            if (button == 0) {
                isAiMode[0] = !isAiMode[0];
                statusEditorModeLabel.text(Text.literal(isAiMode[0] ? "🤖 AI 모드" : "🛠️ 수동 모드"));
                statusEditorModeLabel.color(Color.ofArgb(isAiMode[0] ? 0xFFFF55FF : 0xFF4A9EFF));
                MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
            return false;
        });
        statusBar.child(statusEditorModeLabel);

        FlowLayout sepMode = Containers.verticalFlow(Sizing.fixed(1), Sizing.fixed(8));
        sepMode.surface(Surface.flat(0xFF3A3A3A));
        sepMode.margins(Insets.horizontal(4));
        statusBar.child(sepMode);

        // 1. 좌측 도움말 힌트
        statusHintLabel = Components.label(Text.literal(""));
        statusHintLabel.color(Color.ofArgb(0xFF888888));
        statusHintLabel.sizing(Sizing.content(), Sizing.content());
        statusBar.child(statusHintLabel);

        // 스페이서
        statusBar.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        // 2. 카메라 모드 토글 버튼
        statusCameraModeLabel = Components.label(Text.literal(""));
        statusCameraModeLabel.color(Color.ofArgb(0xFFFFAA00));
        statusCameraModeLabel.sizing(Sizing.content(), Sizing.content());
        tooltip(statusCameraModeLabel, Text.literal("클릭: 카메라 이동/비행 모드 변경"));
        statusCameraModeLabel.mouseDown().subscribe((mouseX, mouseY, button) -> {
            if (button == 0) {
                var cur = state.activeCameraMode;
                if (cur == EditorState.CameraControlMode.SCROLL_SPEED) {
                    state.activeCameraMode = EditorState.CameraControlMode.ORBIT;
                } else if (cur == EditorState.CameraControlMode.ORBIT) {
                    state.activeCameraMode = EditorState.CameraControlMode.STANDARD;
                } else {
                    state.activeCameraMode = EditorState.CameraControlMode.SCROLL_SPEED;
                }
                update();
                MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(
                        SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
            return false;
        });
        statusBar.child(statusCameraModeLabel);

        // 구분선 1
        FlowLayout sep1 = Containers.verticalFlow(Sizing.fixed(1), Sizing.fixed(8));
        sep1.surface(Surface.flat(0xFF3A3A3A));
        sep1.margins(Insets.horizontal(4));
        statusBar.child(sep1);

        // 3. 배치 모드 토글 버튼
        statusPlaceModeLabel = Components.label(Text.literal(""));
        statusPlaceModeLabel.color(Color.ofArgb(0xFF55FF55));
        statusPlaceModeLabel.sizing(Sizing.content(), Sizing.content());
        tooltip(statusPlaceModeLabel, Text.literal("클릭: 블록 배치/설치 스타일 변경"));
        statusPlaceModeLabel.mouseDown().subscribe((mouseX, mouseY, button) -> {
            if (button == 0) {
                var cur = state.activePlaceMode;
                if (cur == EditorState.BlockPlaceMode.STANDARD) {
                    state.activePlaceMode = EditorState.BlockPlaceMode.DISTANCE_LOCKED;
                } else if (cur == EditorState.BlockPlaceMode.DISTANCE_LOCKED) {
                    state.activePlaceMode = EditorState.BlockPlaceMode.DRAG_LINE;
                } else {
                    state.activePlaceMode = EditorState.BlockPlaceMode.STANDARD;
                }
                update();
                MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(
                        SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
            return false;
        });
        statusBar.child(statusPlaceModeLabel);

        // 구분선 2
        FlowLayout sep2 = Containers.verticalFlow(Sizing.fixed(1), Sizing.fixed(8));
        sep2.surface(Surface.flat(0xFF3A3A3A));
        sep2.margins(Insets.horizontal(4));
        statusBar.child(sep2);

        // 4. 속도 라벨 (클릭 시 속도 프리셋 순환)
        statusSpeedLabel = Components.label(Text.literal(""));
        statusSpeedLabel.color(Color.ofArgb(0xFF4A9EFF));
        statusSpeedLabel.sizing(Sizing.content(), Sizing.content());
        tooltip(statusSpeedLabel, Text.literal("클릭: 비행 속도 프리셋 순환 (0.5x ➔ 1.0x ➔ 2.0x ➔ 5.0x ➔ 10.0x)"));
        statusSpeedLabel.mouseDown().subscribe((mouseX, mouseY, button) -> {
            if (button == 0) {
                if (state.flightSpeed < 0.9) state.flightSpeed = 1.0;
                else if (state.flightSpeed < 1.9) state.flightSpeed = 2.0;
                else if (state.flightSpeed < 4.9) state.flightSpeed = 5.0;
                else if (state.flightSpeed < 9.9) state.flightSpeed = 10.0;
                else state.flightSpeed = 0.5;
                update();
                MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
            return false;
        });
        statusBar.child(statusSpeedLabel);

        // 5. 속도 슬라이더 및 입력 인터랙션
        final boolean[] speedUpdating = {false};

        statusSpeedSlider = Components.discreteSlider(Sizing.fixed(45), 1, 160);
        statusSpeedSlider.decimalPlaces(0);
        statusSpeedSlider.message(v -> Text.literal(""));
        size((Component) statusSpeedSlider, Sizing.fixed(45), Sizing.fixed(12));

        statusSpeedTextBox = Components.textBox(Sizing.fixed(24), String.format("%.1f", state.flightSpeed));
        statusSpeedTextBox.setMaxLength(5);
        size((Component) statusSpeedTextBox, Sizing.fixed(24), Sizing.fixed(12));

        var speedMinusBtn = Components.button(Text.literal("-"), b -> {
            double newVal = Math.max(0.1, state.flightSpeed - 0.1);
            state.flightSpeed = newVal;
            update();
        });
        size(speedMinusBtn, Sizing.fixed(18), Sizing.fixed(18));

        var speedPlusBtn = Components.button(Text.literal("+"), b -> {
            double newVal = Math.min(16.0, state.flightSpeed + 0.1);
            state.flightSpeed = newVal;
            update();
        });
        size(speedPlusBtn, Sizing.fixed(18), Sizing.fixed(18));

        statusSpeedSlider.onChanged().subscribe(v -> {
            if (speedUpdating[0]) return;
            speedUpdating[0] = true;
            state.flightSpeed = v / 10.0;
            if (!statusSpeedTextBox.isFocused()) {
                statusSpeedTextBox.setText(String.format("%.1f", state.flightSpeed));
            }
            update();
            speedUpdating[0] = false;
        });

        statusSpeedTextBox.onChanged().subscribe(text -> {
            if (speedUpdating[0]) return;
            try {
                double val = Double.parseDouble(text);
                if (val >= 0.1 && val <= 16.0) {
                    speedUpdating[0] = true;
                    state.flightSpeed = val;
                    statusSpeedSlider.setFromDiscreteValue((int)Math.round(val * 10.0));
                    update();
                    speedUpdating[0] = false;
                }
            } catch (NumberFormatException ignored) {}
        });

        statusBar.child(w(speedMinusBtn));
        statusBar.child((Component) statusSpeedSlider);
        statusBar.child(w(speedPlusBtn));
        statusBar.child((Component) statusSpeedTextBox);

        // 구분선 3
        FlowLayout sep3 = Containers.verticalFlow(Sizing.fixed(1), Sizing.fixed(8));
        sep3.surface(Surface.flat(0xFF3A3A3A));
        sep3.margins(Insets.horizontal(4));
        statusBar.child(sep3);

        // 6. 거리 라벨 (클릭 시 고정 거리 프리셋 순환)
        statusDistanceLabel = Components.label(Text.literal(""));
        statusDistanceLabel.color(Color.ofArgb(0xFF4A9EFF));
        statusDistanceLabel.sizing(Sizing.content(), Sizing.content());
        tooltip(statusDistanceLabel, Text.literal("클릭: 고정 설치 거리 프리셋 순환 (3m ➔ 5m ➔ 10m ➔ 15m ➔ 20m)"));
        statusDistanceLabel.mouseDown().subscribe((mouseX, mouseY, button) -> {
            if (button == 0) {
                if (state.fixedPlaceDistance < 4.0) state.fixedPlaceDistance = 5.0;
                else if (state.fixedPlaceDistance < 9.0) state.fixedPlaceDistance = 10.0;
                else if (state.fixedPlaceDistance < 14.0) state.fixedPlaceDistance = 15.0;
                else if (state.fixedPlaceDistance < 19.0) state.fixedPlaceDistance = 20.0;
                else state.fixedPlaceDistance = 3.0;
                update();
                MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
            return false;
        });
        statusBar.child(statusDistanceLabel);

        // 7. 거리 슬라이더 및 입력 인터랙션 (1 ~ 50)
        final boolean[] distUpdating = {false};

        statusDistanceSlider = Components.discreteSlider(Sizing.fixed(45), 1, 50);
        statusDistanceSlider.decimalPlaces(0);
        statusDistanceSlider.message(v -> Text.literal(""));
        size((Component) statusDistanceSlider, Sizing.fixed(45), Sizing.fixed(12));

        statusDistanceTextBox = Components.textBox(Sizing.fixed(24), String.format("%.0f", state.fixedPlaceDistance));
        statusDistanceTextBox.setMaxLength(4);
        size((Component) statusDistanceTextBox, Sizing.fixed(24), Sizing.fixed(12));

        var distMinusBtn = Components.button(Text.literal("-"), b -> {
            double newVal = Math.max(1.0, state.fixedPlaceDistance - 1.0);
            state.fixedPlaceDistance = newVal;
            update();
        });
        size(distMinusBtn, Sizing.fixed(18), Sizing.fixed(18));

        var distPlusBtn = Components.button(Text.literal("+"), b -> {
            double newVal = Math.min(50.0, state.fixedPlaceDistance + 1.0);
            state.fixedPlaceDistance = newVal;
            update();
        });
        size(distPlusBtn, Sizing.fixed(18), Sizing.fixed(18));

        statusDistanceSlider.onChanged().subscribe(v -> {
            if (distUpdating[0]) return;
            distUpdating[0] = true;
            state.fixedPlaceDistance = v;
            if (!statusDistanceTextBox.isFocused()) {
                statusDistanceTextBox.setText(String.format("%.0f", state.fixedPlaceDistance));
            }
            update();
            distUpdating[0] = false;
        });

        statusDistanceTextBox.onChanged().subscribe(text -> {
            if (distUpdating[0]) return;
            try {
                double val = Double.parseDouble(text);
                if (val >= 1.0 && val <= 50.0) {
                    distUpdating[0] = true;
                    state.fixedPlaceDistance = val;
                    statusDistanceSlider.setFromDiscreteValue((int)Math.round(val));
                    update();
                    distUpdating[0] = false;
                }
            } catch (NumberFormatException ignored) {}
        });

        statusBar.child(w(distMinusBtn));
        statusBar.child((Component) statusDistanceSlider);
        statusBar.child(w(distPlusBtn));
        statusBar.child((Component) statusDistanceTextBox);

        update();
    }

    public void update() {
        if (statusHintLabel == null || statusCameraModeLabel == null || statusPlaceModeLabel == null ||
            statusSpeedLabel == null || statusDistanceLabel == null ||
            statusSpeedSlider == null || statusDistanceSlider == null ||
            statusSpeedTextBox == null || statusDistanceTextBox == null) return;

        EditorState state = 
            EditorState.get();

        String hint = getHint(state);
        statusHintLabel.text(Text.literal(hint));

        String camModeStr = "🎥 ";
        if (state.activeCameraMode == EditorState.CameraControlMode.SCROLL_SPEED) {
            camModeStr += "FREE_CAM";
        } else if (state.activeCameraMode == EditorState.CameraControlMode.ORBIT) {
            camModeStr += "ORBIT";
        } else {
            camModeStr += "ISOMETRIC";
        }

        // 3D 피봇 정밀 계산 수치 노출
        net.minecraft.util.math.Vec3d pivot = dev.buildpali.gui.platform.fabric.v1_21_1.client.util.PivotCalculator.calculateSelectionPivot(
                state.selectionPos1, state.selectionPos2);
        if (pivot != null) {
            camModeStr += String.format(" | 🎯 피봇: (%.1f, %.1f, %.1f)", pivot.x, pivot.y, pivot.z);
        } else {
            camModeStr += " | 🎯 피봇: (크로스헤어)";
        }

        statusCameraModeLabel.text(Text.literal(camModeStr));

        String placeModeStr = "🔨 Build: ";
        if (state.activePlaceMode == EditorState.BlockPlaceMode.STANDARD) {
            placeModeStr += "Standard";
        } else if (state.activePlaceMode == EditorState.BlockPlaceMode.DISTANCE_LOCKED) {
            placeModeStr += "Distance-Lock";
        } else {
            placeModeStr += "Drag-Box";
        }
        statusPlaceModeLabel.text(Text.literal(placeModeStr));

        statusSpeedLabel.text(Text.literal(String.format("✈ Speed: %.1fx", state.flightSpeed)));
        int targetSpeedDisc = (int)Math.round(state.flightSpeed * 10.0);
        statusSpeedSlider.setFromDiscreteValue(targetSpeedDisc);
        if (!statusSpeedTextBox.isFocused()) {
            statusSpeedTextBox.setText(String.format("%.1f", state.flightSpeed));
        }

        statusDistanceLabel.text(Text.literal(String.format("📏 Distance: %.1f", state.fixedPlaceDistance)));
        statusDistanceSlider.setFromDiscreteValue((int)Math.round(state.fixedPlaceDistance));
        if (!statusDistanceTextBox.isFocused()) {
            statusDistanceTextBox.setText(String.format("%.0f", state.fixedPlaceDistance));
        }
    }

    private static @NotNull String getHint(EditorState state) {
        String hint = "도움말: ";
        if (state.activeCameraMode == EditorState.CameraControlMode.SCROLL_SPEED) {
            hint += "WASD(비행) + 마우스 휠 스크롤(실시간 속도 조절)";
        } else if (state.activeCameraMode == EditorState.CameraControlMode.ORBIT) {
            hint += "Alt+좌클릭(중심 회전) | Alt+휠클릭(평행 이동)";
        } else {
            hint += "휠클릭(중심 회전) | Shift+휠클릭(평행 이동)";
        }

        hint += "  ||  배치: ";
        if (state.activePlaceMode == EditorState.BlockPlaceMode.STANDARD) {
            hint += "우클릭(블록 설치) | 좌클릭(블록 파괴)";
        } else if (state.activePlaceMode == EditorState.BlockPlaceMode.DISTANCE_LOCKED) {
            hint += "우클릭(공중 고정거리 설치)";
        } else {
            hint += "우클릭 드래그(블록 라인/박스Extrude 설치)";
        }
        return hint;
    }
}
