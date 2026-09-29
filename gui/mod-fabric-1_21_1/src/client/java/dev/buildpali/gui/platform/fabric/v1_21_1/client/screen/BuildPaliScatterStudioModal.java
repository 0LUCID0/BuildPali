package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import org.lwjgl.glfw.GLFW;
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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 🌲 식생 & 절차적 오브젝트 스캐터 스튜디오 모달 (BuildPaliScatterStudioModal)
 */
public final class BuildPaliScatterStudioModal {

    public static class ScatterItem {
        public String blockId;
        public int weight;

        public ScatterItem(String blockId, int weight) {
            this.blockId = blockId;
            this.weight = weight;
        }
    }

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout itemListContainer;
    private TextBoxComponent densityBox;
    private TextBoxComponent maxSlopeBox;
    private TextBoxComponent surfaceMaskBox;
    private LabelComponent statusLabel;

    private final List<ScatterItem> items = new ArrayList<>();
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliScatterStudioModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

        items.add(new ScatterItem("short_grass", 50));
        items.add(new ScatterItem("poppy", 20));
        items.add(new ScatterItem("dandelion", 15));
        items.add(new ScatterItem("cornflower", 10));
        items.add(new ScatterItem("oxeye_daisy", 5));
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

        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 540, 720, 380, 500);
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);
        root.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                if (onClose != null) onClose.run();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                applyScatter();
                playClickSound();
                return true;
            }
            return false;
        });

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.literal("🌲 " + Text.translatable("gui.scatter_modal.title").getString()));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [" + Text.translatable("gui.scatter_modal.status_desc").getString() + "]"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        ButtonComponent closeBtn = Components.button(Text.literal("✕"), btn -> {
            if (onClose != null) onClose.run();
        });
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));

        header.child(w(title));
        header.child(w(statusLabel));
        header.child(w(spacer));
        header.child(w(closeBtn));
        root.child(header);

        // 프리셋 바
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.margins(Insets.bottom(8));
        presetBar.gap(4);

        LabelComponent pLbl = Components.label(Text.translatable("gui.scatter_modal.preset_label"));
        pLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(pLbl));

        ButtonComponent pMeadow = Components.button(Text.literal("🌸 " + Text.translatable("gui.panel.world.preset.meadow").getString()), b -> loadPresetMeadow());
        size(pMeadow, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pMeadow));

        ButtonComponent pForest = Components.button(Text.literal("🍂 " + Text.translatable("gui.panel.world.preset.forest_floor").getString()), b -> loadPresetForest());
        size(pForest, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pForest));

        ButtonComponent pRocky = Components.button(Text.literal("🪨 " + Text.translatable("gui.panel.world.preset.rocky").getString()), b -> loadPresetRocky());
        size(pRocky, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pRocky));

        ButtonComponent pDesert = Components.button(Text.literal("🏜️ " + Text.translatable("gui.panel.world.preset.desert").getString()), b -> loadPresetDesert());
        size(pDesert, Sizing.content(), Sizing.fixed(18));
        presetBar.child(w(pDesert));

        root.child(presetBar);

        // 가중치 팔레트 목록 (스크롤)
        itemListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        itemListContainer.gap(3);

        ScrollContainer<FlowLayout> itemScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), itemListContainer);
        itemScroll.surface(Surface.flat(0x20000000));
        itemScroll.padding(Insets.of(6));
        root.child(w(itemScroll));

        // 항목 추가 바
        FlowLayout addBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        addBar.verticalAlignment(VerticalAlignment.CENTER);
        addBar.margins(Insets.top(4));
        addBar.gap(4);

        ButtonComponent addItemBtn = Components.button(Text.literal("+ " + Text.translatable("gui.scatter_modal.add_item").getString()), b -> {
            if (items.size() < 10) {
                items.add(new ScatterItem("fern", 10));
                refreshItems();
            }
        });
        size(addItemBtn, Sizing.content(), Sizing.fixed(18));
        addBar.child(w(addItemBtn));

        root.child(addBar);

        // 파라미터 제어 바
        FlowLayout paramCard = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        paramCard.surface(Surface.flat(0x30000000));
        paramCard.padding(Insets.of(6));
        paramCard.margins(Insets.top(6));
        paramCard.gap(8);
        paramCard.verticalAlignment(VerticalAlignment.CENTER);

        LabelComponent dLbl = Components.label(Text.translatable("gui.scatter_modal.density_label"));
        dLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        paramCard.child(w(dLbl));

        densityBox = Components.textBox(Sizing.fixed(40));
        densityBox.text("25");
        size(densityBox, Sizing.fixed(40), Sizing.fixed(18));
        paramCard.child(w(densityBox));

        LabelComponent sLbl = Components.label(Text.translatable("gui.scatter_modal.max_slope_label"));
        sLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        paramCard.child(w(sLbl));

        maxSlopeBox = Components.textBox(Sizing.fixed(40));
        maxSlopeBox.text("45°");
        size(maxSlopeBox, Sizing.fixed(40), Sizing.fixed(18));
        paramCard.child(w(maxSlopeBox));

        LabelComponent mskLbl = Components.label(Text.translatable("gui.scatter_modal.surface_mask_label"));
        mskLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        paramCard.child(w(mskLbl));

        surfaceMaskBox = Components.textBox(Sizing.fixed(180));
        surfaceMaskBox.text("grass_block,dirt,moss_block");
        size(surfaceMaskBox, Sizing.expand(100), Sizing.fixed(18));   // what its label leaves (a fixed 180 ran off a small screen)
        paramCard.child(w(surfaceMaskBox));

        root.child(paramCard);

        // 하단 실행 및 닫기 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent scatterBtn = Components.button(Text.literal("✨ " + Text.translatable("gui.scatter_modal.btn_scatter").getString()), b -> {
            applyScatter();
            playClickSound();
        });
        size(scatterBtn, Sizing.content(), Sizing.fixed(22));
        footer.child(w(scatterBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = Components.button(Text.literal(Text.translatable("gui.modal.close").getString()), b -> {
            if (onClose != null) onClose.run();
        });
        size(closeBottomBtn, Sizing.fixed(60), Sizing.fixed(22));
        footer.child(w(closeBottomBtn));

        root.child(footer);

        refreshItems();

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void refreshItems() {
        if (itemListContainer == null) return;
        itemListContainer.clearChildren();

        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            ScatterItem item = items.get(i);

            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
            row.surface(Surface.flat(0x35101520));
            row.padding(Insets.of(2, 2, 6, 6));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(6);

            LabelComponent idxLbl = Components.label(Text.literal("#" + (index + 1)));
            idxLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            size(idxLbl, Sizing.fixed(25), Sizing.fixed(16));
            row.child(w(idxLbl));

            TextBoxComponent blockBox = Components.textBox(Sizing.fixed(200));
            blockBox.text(item.blockId);
            blockBox.onChanged().subscribe(val -> item.blockId = val.trim());
            size(blockBox, Sizing.fixed(200), Sizing.fixed(18));
            row.child(w(blockBox));

            LabelComponent wLbl = Components.label(Text.translatable("gui.scatter_modal.weight_label"));
            wLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row.child(w(wLbl));

            TextBoxComponent weightBox = Components.textBox(Sizing.fixed(45));
            weightBox.text(String.valueOf(item.weight));
            weightBox.onChanged().subscribe(val -> {
                try {
                    item.weight = Math.max(1, Integer.parseInt(val.trim()));
                } catch (Exception ignored) {}
            });
            size(weightBox, Sizing.fixed(45), Sizing.fixed(18));
            row.child(w(weightBox));

            FlowLayout rowSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
            row.child(w(rowSpacer));

            if (items.size() > 1) {
                ButtonComponent delBtn = Components.button(Text.literal("✕"), b -> {
                    items.remove(index);
                    refreshItems();
                });
                size(delBtn, Sizing.fixed(18), Sizing.fixed(18));
                row.child(w(delBtn));
            }

            itemListContainer.child(row);
        }
    }

    private void loadPresetMeadow() {
        items.clear();
        items.add(new ScatterItem("short_grass", 50));
        items.add(new ScatterItem("poppy", 20));
        items.add(new ScatterItem("dandelion", 15));
        items.add(new ScatterItem("cornflower", 10));
        items.add(new ScatterItem("oxeye_daisy", 5));
        surfaceMaskBox.text("grass_block,dirt,moss_block");
        refreshItems();
        showStatus("🌸 " + Text.translatable("gui.scatter_modal.preset_loaded.meadow").getString(), 0x55FF55);
    }

    private void loadPresetForest() {
        items.clear();
        items.add(new ScatterItem("fern", 40));
        items.add(new ScatterItem("large_fern", 20));
        items.add(new ScatterItem("red_mushroom", 15));
        items.add(new ScatterItem("brown_mushroom", 15));
        items.add(new ScatterItem("sweet_berry_bush", 10));
        surfaceMaskBox.text("podzol,coarse_dirt,dirt");
        refreshItems();
        showStatus("🍂 " + Text.translatable("gui.scatter_modal.preset_loaded.forest").getString(), 0x55FF55);
    }

    private void loadPresetRocky() {
        items.clear();
        items.add(new ScatterItem("stone_button", 40));
        items.add(new ScatterItem("cobblestone", 30));
        items.add(new ScatterItem("andesite", 20));
        items.add(new ScatterItem("gravel", 10));
        surfaceMaskBox.text("stone,cobblestone,gravel");
        refreshItems();
        showStatus("🪨 " + Text.translatable("gui.scatter_modal.preset_loaded.rocky").getString(), 0xAAAAAA);
    }

    private void loadPresetDesert() {
        items.clear();
        items.add(new ScatterItem("dead_bush", 60));
        items.add(new ScatterItem("cactus", 30));
        items.add(new ScatterItem("sandstone_slab", 10));
        surfaceMaskBox.text("sand,red_sand");
        refreshItems();
        showStatus("🏜️ " + Text.translatable("gui.scatter_modal.preset_loaded.desert").getString(), 0xFFFF55);
    }

    private void applyScatter() {
        if (items.isEmpty()) return;

        java.util.List<String> blocks = new java.util.ArrayList<>();
        java.util.List<Integer> weights = new java.util.ArrayList<>();
        for (var item : items) {
            blocks.add(item.blockId);
            weights.add(item.weight);
        }
        dev.buildpali.gui.integration.EditCommandHelper.sendScatterCommand(blocks, weights,
            surfaceMaskBox == null ? "" : surfaceMaskBox.getText());
        showStatus(GuiText.tr("gui.scatter_modal.status.applied", items.size()).getString(), 0x55FF55);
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
