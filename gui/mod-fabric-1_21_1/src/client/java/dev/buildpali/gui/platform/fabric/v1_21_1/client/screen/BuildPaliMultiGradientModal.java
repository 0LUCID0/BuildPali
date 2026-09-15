package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🌈 다단계 컬러 램프 그라디언트 믹서 모달 (BuildPaliMultiGradientModal)
 */
public final class BuildPaliMultiGradientModal {

    public static class GradientStop {
        public String blockId;
        public int positionPercent; // 0 ~ 100

        public GradientStop(String blockId, int positionPercent) {
            this.blockId = blockId;
            this.positionPercent = positionPercent;
        }
    }

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout stopListContainer;
    private FlowLayout previewBarContainer;
    private LabelComponent statusLabel;

    private final List<GradientStop> stops = new ArrayList<>();
    private String selectedAxis = "Y (수직 축)";
    private boolean useNoiseDithering = true;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliMultiGradientModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

        // 기본 성벽 그라디언트 프리셋
        stops.add(new GradientStop("deepslate_tiles", 0));
        stops.add(new GradientStop("deepslate", 25));
        stops.add(new GradientStop("tuff", 50));
        stops.add(new GradientStop("stone", 75));
        stops.add(new GradientStop("smooth_stone", 100));
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = Containers.verticalFlow(Sizing.fixed(sw), Sizing.fixed(sh));
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            if (btn == 0 && onClose != null) {
                onClose.run();
                return true;
            }
            return false;
        });

        int modalW = Math.min(680, sw - 30);
        int modalH = Math.min(460, sh - 30);

        FlowLayout root = Containers.verticalFlow(Sizing.fixed(modalW), Sizing.fixed(modalH));
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.literal("🌈 다단계 컬러 램프 그라디언트 믹서"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [멀티스탑 블록 램프]"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        ButtonComponent closeBtn = Components.button(Text.literal("✕"), btn -> {
            if (onClose != null) onClose.run();
        });
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));

        header.child(w(title));
        header.child(w(statusLabel));
        header.child(w(spacer));
        header.child(w(closeBtn));
        root.child(header);

        // 상단 실시간 그라디언트 미리보기 바
        FlowLayout previewSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        previewSection.surface(Surface.flat(0x30000000));
        previewSection.padding(Insets.of(6));
        previewSection.margins(Insets.bottom(8));

        LabelComponent previewHeader = Components.label(Text.literal("실시간 컬러 램프 스펙트럼 미리보기:"));
        previewHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        previewHeader.margins(Insets.bottom(4));
        previewSection.child(w(previewHeader));

        previewBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        previewBarContainer.surface(Surface.flat(0x50000000));
        previewSection.child(previewBarContainer);

        root.child(previewSection);

        // 본문: 스탑 목록 및 슬라이더 (스크롤)
        stopListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        stopListContainer.gap(4);

        ScrollContainer<FlowLayout> stopScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fixed(modalH - 240), stopListContainer);
        stopScroll.surface(Surface.flat(0x20000000));
        stopScroll.padding(Insets.of(6));
        root.child(w(stopScroll));

        // 스탑 조작 및 프리셋 바
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.margins(Insets.top(6));
        presetBar.gap(4);

        ButtonComponent addStopBtn = Components.button(Text.literal("+ 스탑 추가"), b -> {
            if (stops.size() < 8) {
                stops.add(new GradientStop("stone", 50));
                refreshStops();
                refreshPreview();
            }
        });
        size(addStopBtn, Sizing.fixed(80), Sizing.fixed(18));
        presetBar.child(w(addStopBtn));

        LabelComponent presetLbl = Components.label(Text.literal("프리셋: "));
        presetLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(presetLbl));

        ButtonComponent pCastle = Components.button(Text.literal("🏰 성벽"), b -> loadPresetCastle());
        size(pCastle, Sizing.fixed(55), Sizing.fixed(18));
        presetBar.child(w(pCastle));

        ButtonComponent pNether = Components.button(Text.literal("🔥 네더"), b -> loadPresetNether());
        size(pNether, Sizing.fixed(55), Sizing.fixed(18));
        presetBar.child(w(pNether));

        ButtonComponent pDesert = Components.button(Text.literal("🏜️ 사막"), b -> loadPresetDesert());
        size(pDesert, Sizing.fixed(55), Sizing.fixed(18));
        presetBar.child(w(pDesert));

        ButtonComponent pForest = Components.button(Text.literal("🌲 숲절벽"), b -> loadPresetForest());
        size(pForest, Sizing.fixed(60), Sizing.fixed(18));
        presetBar.child(w(pForest));

        root.child(presetBar);

        // 축 방향 및 디더링 설정
        FlowLayout optionsBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        optionsBar.verticalAlignment(VerticalAlignment.CENTER);
        optionsBar.margins(Insets.top(6));
        optionsBar.gap(8);

        LabelComponent axisLbl = Components.label(Text.literal("적용 축:"));
        axisLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        optionsBar.child(w(axisLbl));

        ButtonComponent axisBtn = Components.button(Text.literal(selectedAxis), b -> {
            if (selectedAxis.startsWith("Y")) selectedAxis = "X (수평 동서)";
            else if (selectedAxis.startsWith("X")) selectedAxis = "Z (수평 남북)";
            else if (selectedAxis.startsWith("Z")) selectedAxis = "Sphere (구형 방사)";
            else selectedAxis = "Y (수직 축)";
            b.setMessage(Text.literal(selectedAxis));
        });
        size(axisBtn, Sizing.fixed(120), Sizing.fixed(20));
        optionsBar.child(w(axisBtn));

        ButtonComponent ditherBtn = Components.button(Text.literal(useNoiseDithering ? "☑ 노이즈 디더링 혼합" : "☐ 직선 밴드"), b -> {
            useNoiseDithering = !useNoiseDithering;
            b.setMessage(Text.literal(useNoiseDithering ? "☑ 노이즈 디더링 혼합" : "☐ 직선 밴드"));
        });
        size(ditherBtn, Sizing.fixed(140), Sizing.fixed(20));
        optionsBar.child(w(ditherBtn));

        root.child(optionsBar);

        // 하단 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent applyBtn = Components.button(Text.literal("🚀 선택 영역에 그라디언트 채우기"), b -> {
            applyGradient();
            playClickSound();
        });
        size(applyBtn, Sizing.fixed(200), Sizing.fixed(22));
        footer.child(w(applyBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = Components.button(Text.literal("닫기"), b -> {
            if (onClose != null) onClose.run();
        });
        size(closeBottomBtn, Sizing.fixed(60), Sizing.fixed(22));
        footer.child(w(closeBottomBtn));

        root.child(footer);

        refreshStops();
        refreshPreview();

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void refreshStops() {
        if (stopListContainer == null) return;
        stopListContainer.clearChildren();

        for (int i = 0; i < stops.size(); i++) {
            final int index = i;
            GradientStop stop = stops.get(i);

            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(26));
            row.surface(Surface.flat(0x30101520));
            row.padding(Insets.of(2, 2, 6, 6));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(6);

            LabelComponent idxLbl = Components.label(Text.literal("#" + (index + 1)));
            idxLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            size(idxLbl, Sizing.fixed(25), Sizing.fixed(16));
            row.child(w(idxLbl));

            TextBoxComponent blockBox = Components.textBox(Sizing.fixed(180));
            blockBox.text(stop.blockId);
            blockBox.onChanged().subscribe(val -> {
                stop.blockId = val.trim();
                refreshPreview();
            });
            size(blockBox, Sizing.fixed(180), Sizing.fixed(18));
            row.child(w(blockBox));

            LabelComponent posLbl = Components.label(Text.literal("위치:"));
            posLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row.child(w(posLbl));

            TextBoxComponent posBox = Components.textBox(Sizing.fixed(45));
            posBox.text(String.valueOf(stop.positionPercent));
            posBox.onChanged().subscribe(val -> {
                try {
                    stop.positionPercent = Math.max(0, Math.min(100, Integer.parseInt(val.trim())));
                    refreshPreview();
                } catch (Exception ignored) {}
            });
            size(posBox, Sizing.fixed(45), Sizing.fixed(18));
            row.child(w(posBox));

            LabelComponent pct = Components.label(Text.literal("%"));
            pct.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row.child(w(pct));

            FlowLayout rowSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
            row.child(w(rowSpacer));

            if (stops.size() > 2) {
                ButtonComponent delBtn = Components.button(Text.literal("✕"), b -> {
                    stops.remove(index);
                    refreshStops();
                    refreshPreview();
                });
                size(delBtn, Sizing.fixed(18), Sizing.fixed(18));
                row.child(w(delBtn));
            }

            stopListContainer.child(row);
        }
    }

    private void refreshPreview() {
        if (previewBarContainer == null) return;
        previewBarContainer.clearChildren();

        int totalSegments = 20;
        for (int s = 0; s < totalSegments; s++) {
            int pct = (s * 100) / totalSegments;
            String nearestBlock = getBlockAtPercent(pct);

            FlowLayout seg = Containers.horizontalFlow(Sizing.fixed(28), Sizing.fill(100));
            int hash = Math.abs(nearestBlock.hashCode());
            int color = 0xFF000000 | (hash & 0x00FFFFFF);
            seg.surface(Surface.flat(color));

            tooltip(seg, Text.literal(pct + "%: " + nearestBlock));
            previewBarContainer.child(seg);
        }
    }

    private String getBlockAtPercent(int pct) {
        if (stops.isEmpty()) return "stone";
        if (stops.size() == 1) return stops.get(0).blockId;

        GradientStop best = stops.get(0);
        int bestDiff = Math.abs(stops.get(0).positionPercent - pct);
        for (int i = 1; i < stops.size(); i++) {
            int diff = Math.abs(stops.get(i).positionPercent - pct);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = stops.get(i);
            }
        }
        return best.blockId;
    }

    private void loadPresetCastle() {
        stops.clear();
        stops.add(new GradientStop("deepslate_tiles", 0));
        stops.add(new GradientStop("deepslate", 25));
        stops.add(new GradientStop("tuff", 50));
        stops.add(new GradientStop("stone", 75));
        stops.add(new GradientStop("smooth_stone", 100));
        refreshStops();
        refreshPreview();
        showStatus("🏰 성벽 프리셋 로드됨", 0x55FF55);
    }

    private void loadPresetNether() {
        stops.clear();
        stops.add(new GradientStop("blackstone", 0));
        stops.add(new GradientStop("polished_blackstone", 30));
        stops.add(new GradientStop("basalt", 60));
        stops.add(new GradientStop("netherrack", 85));
        stops.add(new GradientStop("magma_block", 100));
        refreshStops();
        refreshPreview();
        showStatus("🔥 네더 프리셋 로드됨", 0xFF5555);
    }

    private void loadPresetDesert() {
        stops.clear();
        stops.add(new GradientStop("terracotta", 0));
        stops.add(new GradientStop("red_sandstone", 35));
        stops.add(new GradientStop("sandstone", 70));
        stops.add(new GradientStop("sand", 100));
        refreshStops();
        refreshPreview();
        showStatus("🏜️ 사막 협곡 프리셋 로드됨", 0xFFFF55);
    }

    private void loadPresetForest() {
        stops.clear();
        stops.add(new GradientStop("rooted_dirt", 0));
        stops.add(new GradientStop("coarse_dirt", 30));
        stops.add(new GradientStop("dirt", 60));
        stops.add(new GradientStop("moss_block", 85));
        stops.add(new GradientStop("grass_block", 100));
        refreshStops();
        refreshPreview();
        showStatus("🌲 숲 절벽 프리셋 로드됨", 0x55FF55);
    }

    private void applyGradient() {
        if (stops.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < stops.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(stops.get(i).blockId);
        }
        String axisFlag = selectedAxis.startsWith("Y") ? "y" : selectedAxis.startsWith("X") ? "x" : selectedAxis.startsWith("Z") ? "z" : "radial";
        String cmd = "/bp edit gradient " + axisFlag + " " + sb + (useNoiseDithering ? " -d" : "");
        mainScreen.sendPaletteCommand(cmd);
        showStatus("그라디언트 적용 명령 전송됨: " + sb, 0x55FF55);
    }

    private void showStatus(String msg, int colorRgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("  " + msg));
            statusLabel.color(Color.ofRgb(colorRgb));
        }
    }

    private void playClickSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
