package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ModalChrome;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.integration.EditCommandHelper;
import java.util.Locale;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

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
        overlay = ModalChrome.backdrop(onClose);

        // 반응형 적응형 카드 레이아웃 적용
        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 520, 700, 360, 520);
        ModalChrome.styleCard(root);
        ModalChrome.bindEscape(root, onClose);

        statusLabel = Components.label(Text.translatable("gui.multi_gradient.status.default"));
        root.child(ModalChrome.headerBlock(
                Text.translatable("gui.multi_gradient.title"),
                statusLabel,
                "gradient.close_top",
                onClose
        ));

        // 상단 실시간 그라디언트 미리보기 바
        FlowLayout previewSection = ModalChrome.sectionCard();

        LabelComponent previewHeader = Components.label(Text.translatable("gui.multi_gradient.preview.header"));
        previewHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        previewSection.child(w(previewHeader));

        previewBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        previewBarContainer.surface(EditorStyle.modalInsetSurface());
        previewSection.child(previewBarContainer);

        root.child(previewSection);

        // 본문: 스탑 목록
        FlowLayout stopBox = ModalChrome.insetBox();
        stopListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        stopListContainer.gap(4);
        stopBox.child(stopListContainer);
        root.child(stopBox);

        // 스탑 조작 및 프리셋 바
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.gap(4);

        ButtonComponent addStopBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PLUS, 20, "gradient.add_stop",
                Text.translatable("gui.multi_gradient.stops.add"), b -> {
            playClickSound();
            if (stops.size() < 8) {
                stops.add(new GradientStop("stone", 50));
                refreshStops();
                refreshPreview();
            } else {
                showStatus(Text.translatable("gui.toast.gradient_too_long"), EditorStyle.semanticWarningText());
            }
        });
        presetBar.child(w(addStopBtn));

        LabelComponent presetLbl = Components.label(Text.translatable("gui.multi_gradient.presets.label"));
        presetLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(presetLbl));

        var pCastle = Components.button(Text.empty(), b -> { playClickSound(); loadPresetCastle(); });
        size(pCastle, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pCastle, Items.STONE_BRICKS.getDefaultStack());
        w(pCastle).id("gradient.preset.castle");
        tooltip(pCastle, Text.translatable("gui.multi_gradient.preset.castle"));
        presetBar.child(w(pCastle));

        var pNether = Components.button(Text.empty(), b -> { playClickSound(); loadPresetNether(); });
        size(pNether, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pNether, Items.NETHERRACK.getDefaultStack());
        w(pNether).id("gradient.preset.nether");
        tooltip(pNether, Text.translatable("gui.multi_gradient.preset.nether"));
        presetBar.child(w(pNether));

        var pDesert = Components.button(Text.empty(), b -> { playClickSound(); loadPresetDesert(); });
        size(pDesert, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pDesert, Items.SANDSTONE.getDefaultStack());
        w(pDesert).id("gradient.preset.desert");
        tooltip(pDesert, Text.translatable("gui.multi_gradient.preset.desert"));
        presetBar.child(w(pDesert));

        var pForest = Components.button(Text.empty(), b -> { playClickSound(); loadPresetForest(); });
        size(pForest, Sizing.fixed(20), Sizing.fixed(20));
        GuiIconResources.styleItemSquareButton(pForest, Items.MOSS_BLOCK.getDefaultStack());
        w(pForest).id("gradient.preset.forest");
        tooltip(pForest, Text.translatable("gui.multi_gradient.preset.forest"));
        presetBar.child(w(pForest));

        root.child(presetBar);

        // 축 방향 및 디더링 설정
        FlowLayout optionsBar = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        optionsBar.verticalAlignment(VerticalAlignment.CENTER);
        optionsBar.gap(6);

        LabelComponent axisLbl = Components.label(Text.translatable("gui.multi_gradient.axis.label"));
        axisLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        optionsBar.child(w(axisLbl));

        Identifier[] axisIcons = {
            GuiIconResources.AXIS_Y, GuiIconResources.AXIS_X, GuiIconResources.AXIS_Z, GuiIconResources.SPHERE
        };
        for (AxisMode ax : AxisMode.values()) {
            var axBtn = BPViewBuilder.squareToggleBtn(axisIcons[ax.ordinal()], 20,
                    "gradient.axis." + ax.name().toLowerCase(Locale.ROOT),
                    Text.translatable(ax.getTranslationKey()), () -> selectedAxis == ax,
                    b -> { playClickSound(); selectedAxis = ax; });
            optionsBar.child(w(axBtn));
        }

        optionsBar.child(BPViewBuilder.fitLever(
            Text.translatable("gui.multi_gradient.dither").getString(), () -> useNoiseDithering, v -> useNoiseDithering = v));

        root.child(optionsBar);

        // 하단 버튼 (Cancel 좌측 / Apply 우측)
        FlowLayout footer = ModalChrome.footer();

        ButtonComponent closeBottomBtn = ModalChrome.neutralButton(
                Text.translatable("gui.multi_gradient.close"), "gradient.close", b -> {
            playClickSound();
            if (onClose != null) onClose.run();
        });
        footer.child(w(closeBottomBtn));

        ButtonComponent applyBtn = ModalChrome.primaryButton(
                Text.translatable("gui.multi_gradient.apply"), "gradient.apply", b -> {
            playClickSound();
            applyGradient();
        });
        footer.child(w(applyBtn));

        root.child(footer);

        refreshStops();
        refreshPreview();
        AdaptiveContainer.scrollMiddle(root);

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
            row.surface(EditorStyle.surface(EditorStyle.Token.PANEL_HEADER_BG));
            row.padding(Insets.of(2, 2, 6, 6));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(6);

            LabelComponent idxLbl = Components.label(Text.literal("#" + (index + 1)));
            idxLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            size(idxLbl, Sizing.fixed(25), Sizing.fixed(16));
            row.child(w(idxLbl));

            TextBoxComponent blockBox = Components.textBox(Sizing.expand(100));
            blockBox.text(stop.blockId);
            blockBox.onChanged().subscribe(val -> {
                stop.blockId = val.trim();
                refreshPreview();
            });
            size(blockBox, Sizing.expand(100), Sizing.fixed(18));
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

            if (stops.size() > 2) {
                ButtonComponent delBtn = GuiIconResources.styleCloseButton(
                    Components.button(Text.empty(), b -> {
                        playClickSound();
                        stops.remove(index);
                        refreshStops();
                        refreshPreview();
                    })
                );
                size(delBtn, Sizing.fixed(18), Sizing.fixed(18));
                tooltip(delBtn, Text.translatable("gui.panel.io.delete"));
                row.child(w(delBtn));
            }

            stopListContainer.child(row);
        }
        UIButtonStyler.apply(stopListContainer);
    }

    private void refreshPreview() {
        if (previewBarContainer == null) return;
        previewBarContainer.clearChildren();

        int totalSegments = 20;
        for (int s = 0; s < totalSegments; s++) {
            int pct = totalSegments <= 1 ? 0 : (s * 100) / (totalSegments - 1);
            String nearestBlock = getBlockAtPercent(pct);

            // a twentieth of the bar each (20 fixed 28px segments were 560 wide, past a small modal)
            FlowLayout seg = Containers.horizontalFlow(Sizing.fill(100 / totalSegments), Sizing.fill(100));
            int color = BlockColorHelper.getColor(nearestBlock);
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
        showStatus(Text.translatable("gui.multi_gradient.status.preset_castle"), EditorStyle.semanticSuccessText());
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
        showStatus(Text.translatable("gui.multi_gradient.status.preset_nether"), EditorStyle.semanticSuccessText());
    }

    private void loadPresetDesert() {
        stops.clear();
        stops.add(new GradientStop("terracotta", 0));
        stops.add(new GradientStop("red_sandstone", 35));
        stops.add(new GradientStop("sandstone", 70));
        stops.add(new GradientStop("sand", 100));
        refreshStops();
        refreshPreview();
        showStatus(Text.translatable("gui.multi_gradient.status.preset_desert"), EditorStyle.semanticSuccessText());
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
        showStatus(Text.translatable("gui.multi_gradient.status.preset_forest"), EditorStyle.semanticSuccessText());
    }

    public static List<String> buildOrderedStopIds(List<GradientStop> stops) {
        if (stops == null || stops.isEmpty()) return List.of();
        List<GradientStop> filtered = new ArrayList<>();
        for (GradientStop s : stops) {
            if (s != null && s.blockId != null && !s.blockId.isBlank()) {
                filtered.add(s);
            }
        }
        filtered.sort(Comparator.comparingInt(s -> s.positionPercent));
        List<String> ids = new ArrayList<>(filtered.size());
        for (GradientStop s : filtered) ids.add(s.blockId.trim());
        return ids;
    }

    private void applyGradient() {
        if (!EditorState.get().hasSelection) {
            Text msg = Text.translatable("gui.replace_modal.toast.no_selection");
            EditorState.get().showToast(msg.getString(), true);
            showStatus(msg, EditorStyle.semanticDangerText());
            return;
        }
        List<String> ids = buildOrderedStopIds(stops);
        if (ids.size() < 2) {
            Text msg = Text.translatable("gui.toast.gradient_too_few");
            EditorState.get().showToast(msg.getString(), true);
            showStatus(msg, EditorStyle.semanticDangerText());
            return;
        }
        boolean sent = EditCommandHelper.sendGradientCommand(
            selectedAxis.getCommandArg(), ids, useNoiseDithering, false);
        if (sent) {
            showStatus(Text.translatable("gui.multi_gradient.status.applied", String.join(",", ids)), EditorStyle.semanticSuccessText());
        } else {
            showStatus(Text.translatable("gui.toast.gradient_too_long"), EditorStyle.semanticDangerText());
        }
    }

    private void showStatus(Text text, int colorArgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("  ").append(text));
            statusLabel.color(Color.ofArgb(colorArgb));
        }
    }

    private void playClickSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}

