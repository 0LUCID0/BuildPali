package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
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
 *  다단계 컬러 램프 그라디언트 믹서 모달 (BuildPaliMultiGradientModal)
 */
public final class BuildPaliMultiGradientModal {

    public enum AxisMode {
        Y("gui.multi_gradient.axis.y", "y"),
        X("gui.multi_gradient.axis.x", "x"),
        Z("gui.multi_gradient.axis.z", "z"),
        SPHERE("gui.multi_gradient.axis.sphere", "radial");

        private final String translationKey;
        private final String commandArg;

        AxisMode(String translationKey, String commandArg) {
            this.translationKey = translationKey;
            this.commandArg = commandArg;
        }

        public String getTranslationKey() {
            return translationKey;
        }

        public String getCommandArg() {
            return commandArg;
        }

    }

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
    private AxisMode selectedAxis = AxisMode.Y;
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

        overlay = AdaptiveContainer.screenOverlay();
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

        // 반응형 적응형 카드 레이아웃 적용
        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 520, 700, 360, 520);
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.translatable("gui.multi_gradient.title"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.translatable("gui.multi_gradient.status.default"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        ButtonComponent closeBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), btn -> {
                if (onClose != null) onClose.run();
            })
        );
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

        LabelComponent previewHeader = Components.label(Text.translatable("gui.multi_gradient.preview.header"));
        previewHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        previewHeader.margins(Insets.bottom(4));
        previewSection.child(w(previewHeader));

        previewBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        previewBarContainer.surface(Surface.flat(0x50000000));
        previewSection.child(previewBarContainer);

        root.child(previewSection);

        // 본문: 스탑 목록 및 슬라이더 (스크롤: 반응형 확장)
        stopListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        stopListContainer.gap(4);

        ScrollContainer<FlowLayout> stopScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), stopListContainer);
        stopScroll.surface(Surface.flat(0x20000000));
        stopScroll.padding(Insets.of(6));
        root.child(w(stopScroll));

        // 스탑 조작 및 프리셋 바
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.margins(Insets.top(6));
        presetBar.gap(4);

        ButtonComponent addStopBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PLUS, 20, "gradient.add_stop",
                Text.translatable("gui.multi_gradient.stops.add"), b -> {
            if (stops.size() < 8) {
                stops.add(new GradientStop("stone", 50));
                refreshStops();
                refreshPreview();
            }
        });
        presetBar.child(w(addStopBtn));

        LabelComponent presetLbl = Components.label(Text.translatable("gui.multi_gradient.presets.label"));
        presetLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(presetLbl));

        var pCastle = Components.button(Text.empty(), b -> loadPresetCastle());
        size(pCastle, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pCastle, net.minecraft.item.Items.STONE_BRICKS.getDefaultStack());
        w(pCastle).id("gradient.preset.castle");
        tooltip(pCastle, Text.translatable("gui.multi_gradient.preset.castle"));
        presetBar.child(w(pCastle));

        var pNether = Components.button(Text.empty(), b -> loadPresetNether());
        size(pNether, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pNether, net.minecraft.item.Items.NETHERRACK.getDefaultStack());
        w(pNether).id("gradient.preset.nether");
        tooltip(pNether, Text.translatable("gui.multi_gradient.preset.nether"));
        presetBar.child(w(pNether));

        var pDesert = Components.button(Text.empty(), b -> loadPresetDesert());
        size(pDesert, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pDesert, net.minecraft.item.Items.SANDSTONE.getDefaultStack());
        w(pDesert).id("gradient.preset.desert");
        tooltip(pDesert, Text.translatable("gui.multi_gradient.preset.desert"));
        presetBar.child(w(pDesert));

        var pForest = Components.button(Text.empty(), b -> loadPresetForest());
        size(pForest, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pForest, net.minecraft.item.Items.MOSS_BLOCK.getDefaultStack());
        w(pForest).id("gradient.preset.forest");
        tooltip(pForest, Text.translatable("gui.multi_gradient.preset.forest"));
        presetBar.child(w(pForest));

        root.child(presetBar);

        // 축 방향 및 디더링 설정
        FlowLayout optionsBar = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        optionsBar.verticalAlignment(VerticalAlignment.CENTER);
        optionsBar.margins(Insets.top(6));
        optionsBar.gap(6);

        LabelComponent axisLbl = Components.label(Text.translatable("gui.multi_gradient.axis.label"));
        axisLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        optionsBar.child(w(axisLbl));

        net.minecraft.util.Identifier[] axisIcons = {
            GuiIconResources.AXIS_Y, GuiIconResources.AXIS_X, GuiIconResources.AXIS_Z, GuiIconResources.SPHERE
        };
        for (AxisMode ax : AxisMode.values()) {
            var axBtn = BPViewBuilder.squareToggleBtn(axisIcons[ax.ordinal()], 20,
                    "gradient.axis." + ax.name().toLowerCase(java.util.Locale.ROOT),
                    Text.translatable(ax.getTranslationKey()), () -> selectedAxis == ax,
                    b -> selectedAxis = ax);
            optionsBar.child(w(axBtn));
        }

        optionsBar.child(BPViewBuilder.fitLever(
            Text.translatable("gui.multi_gradient.dither").getString(), () -> useNoiseDithering, v -> useNoiseDithering = v));

        root.child(optionsBar);

        // 하단 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent applyBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.CHECK, 22, "gradient.apply",
                Text.translatable("gui.multi_gradient.apply"),
                Semantic.SUCCESS, Semantic.SUCCESS_HOVER, Semantic.SUCCESS_HOVER, b -> {
            applyGradient();
            playClickSound();
        });
        footer.child(w(applyBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLOSE, 22, "gradient.close",
                Text.translatable("gui.multi_gradient.close"), b -> {
            if (onClose != null) onClose.run();
        });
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

            LabelComponent posLbl = Components.label(Text.translatable("gui.multi_gradient.position"));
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

            FlowLayout rowSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
            row.child(w(rowSpacer));

            if (stops.size() > 2) {
                ButtonComponent delBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.styleCloseButton(
                    Components.button(Text.empty(), b -> {
                        stops.remove(index);
                        refreshStops();
                        refreshPreview();
                    })
                );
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

            // a twentieth of the bar each (20 fixed 28px segments were 560 wide, past a small modal)
            FlowLayout seg = Containers.horizontalFlow(Sizing.fill(100 / totalSegments), Sizing.fill(100));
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
        showStatus(Text.translatable("gui.multi_gradient.status.preset_castle"), 0x55FF55);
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
        showStatus(Text.translatable("gui.multi_gradient.status.preset_nether"), 0xFF5555);
    }

    private void loadPresetDesert() {
        stops.clear();
        stops.add(new GradientStop("terracotta", 0));
        stops.add(new GradientStop("red_sandstone", 35));
        stops.add(new GradientStop("sandstone", 70));
        stops.add(new GradientStop("sand", 100));
        refreshStops();
        refreshPreview();
        showStatus(Text.translatable("gui.multi_gradient.status.preset_desert"), 0xFFFF55);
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
        showStatus(Text.translatable("gui.multi_gradient.status.preset_forest"), 0x55FF55);
    }

    private void applyGradient() {
        if (stops.isEmpty()) return;
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (GradientStop stop : stops) ids.add(stop.blockId);
        // the selection's blocks repainted along the axis (Axiom's Gradient Painter), as #gradient
        dev.buildpali.gui.integration.EditCommandHelper.sendGradientCommand(
            selectedAxis.getCommandArg(), ids, useNoiseDithering, false);
        showStatus(Text.translatable("gui.multi_gradient.status.applied", String.join(",", ids)), 0x55FF55);
    }

    private void showStatus(Text text, int colorRgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("  ").append(text));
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

