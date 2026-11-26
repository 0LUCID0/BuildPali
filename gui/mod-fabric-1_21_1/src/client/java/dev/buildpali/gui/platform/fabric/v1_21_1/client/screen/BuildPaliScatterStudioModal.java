package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import org.lwjgl.glfw.GLFW;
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
import java.util.List;
import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 *  식생 & 절차적 오브젝트 스캐터 스튜디오 모달 (BuildPaliScatterStudioModal)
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
    private TextBoxComponent surfaceMaskBox;
    private LabelComponent statusLabel;
    private LabelComponent totalWeightLabel;

    public record ScatterPreset(String id, String name, List<ScatterItem> items, String mask) {}
    private static final List<ScatterPreset> USER_SCATTER_PRESETS = new ArrayList<>();

    private final List<ScatterItem> items = new ArrayList<>();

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
        overlay = ModalChrome.backdrop(onClose);

        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 540, 720, 380, 500);
        ModalChrome.styleCard(root);
        ModalChrome.bindEscape(root, onClose);

        // 상단 헤더
        statusLabel = Components.label(Text.literal("[" + Text.translatable("gui.scatter_modal.status_desc").getString() + "]"));
        root.child(ModalChrome.headerBlock(
                Text.translatable("gui.scatter_modal.title"),
                statusLabel,
                "scatter.close_top",
                onClose
        ));

        // 사용자 맞춤형 분산 프리셋 바 & 편의 도구
        FlowLayout presetSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetSection.gap(3);

        FlowLayout presetBar = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.gap(3);

        LabelComponent pLbl = Components.label(Text.translatable("gui.scatter_modal.preset_label"));
        pLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(pLbl));

        var pNameBox = Components.textBox(Sizing.fixed(84), "");
        String presetPlaceholder = Text.translatable("gui.scatter_modal.preset_placeholder").getString();
        pNameBox.setSuggestion(presetPlaceholder);
        pNameBox.onChanged().subscribe(val -> pNameBox.setSuggestion(val.isEmpty() ? presetPlaceholder : null));
        size(pNameBox, Sizing.fixed(84), Sizing.fixed(18));
        presetBar.child(w(pNameBox));

        FlowLayout chipsContainer = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        chipsContainer.gap(2);
        chipsContainer.verticalAlignment(VerticalAlignment.CENTER);

        Runnable rebuildChips = new Runnable() {
            @Override
            public void run() {
                chipsContainer.clearChildren();
                for (ScatterPreset sp : new ArrayList<>(USER_SCATTER_PRESETS)) {
                    var loadBtn = Components.button(Text.literal(sp.name()), b -> {
                        playClickSound();
                        items.clear();
                        for (ScatterItem it : sp.items()) items.add(new ScatterItem(it.blockId, it.weight));
                        if (surfaceMaskBox != null && sp.mask() != null) surfaceMaskBox.text(sp.mask());
                        refreshItems();
                        showStatus(GuiText.tr("gui.scatter_modal.loaded_toast", sp.name()).getString(), EditorStyle.semanticSuccessText());
                    });
                    size(loadBtn, Sizing.content(), Sizing.fixed(16));
                    var delBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
                        playClickSound();
                        USER_SCATTER_PRESETS.removeIf(item -> item.id().equals(sp.id()));
                        this.run();
                    }));
                    size(delBtn, Sizing.fixed(16), Sizing.fixed(16));
                    tooltip(delBtn, Text.translatable("gui.panel.io.delete"));
                    chipsContainer.child(w(loadBtn));
                    chipsContainer.child(w(delBtn));
                }
                UIButtonStyler.apply(chipsContainer);
            }
        };

        ButtonComponent savePresetBtn = BPViewBuilder.squareIconBtn(GuiIconResources.SAVE, 20, "scatter.save_preset",
                Text.translatable("gui.scatter_modal.save_preset"), b -> {
            playClickSound();
            String pName = pNameBox.getText().trim();
            if (pName.isEmpty()) pName = "Scatter #" + (USER_SCATTER_PRESETS.size() + 1);
            List<ScatterItem> cloned = new ArrayList<>();
            for (ScatterItem it : items) cloned.add(new ScatterItem(it.blockId, it.weight));
            String mask = surfaceMaskBox == null ? "" : surfaceMaskBox.getText();
            USER_SCATTER_PRESETS.add(new ScatterPreset(UUID.randomUUID().toString(), pName, cloned, mask));
            showStatus(GuiText.tr("gui.scatter_modal.saved_toast", pName).getString(), EditorStyle.semanticSuccessText());
            pNameBox.setText("");
            rebuildChips.run();
        });
        presetBar.child(w(savePresetBtn));

        ButtonComponent eqBtn = BPViewBuilder.squareIconBtn(GuiIconResources.EQUALIZE, 20, "scatter.equalize",
                Text.translatable("gui.scatter_modal.equalize"), b -> {
            playClickSound();
            if (!items.isEmpty()) {
                int eq = Math.max(1, 100 / items.size());
                for (ScatterItem it : items) it.weight = eq;
                refreshItems();
            }
        });
        presetBar.child(w(eqBtn));

        ButtonComponent clrBtn = BPViewBuilder.squareDangerBtn(GuiIconResources.CLEAR, 20, "scatter.clear",
                Text.translatable("gui.scatter_modal.clear"), b -> {
            playClickSound();
            if (items.isEmpty()) return;
            Runnable doClear = () -> {
                items.clear();
                refreshItems();
                showStatus(Text.translatable("gui.scatter_modal.status.empty").getString(), EditorStyle.semanticWarningText());
            };
            if (mainScreen != null) {
                mainScreen.modals().openDecisionModal(
                        Text.translatable("gui.scatter_modal.clear_confirm_title").getString(),
                        Text.translatable("gui.scatter_modal.clear_confirm_headline").getString(),
                        Text.translatable("gui.scatter_modal.clear_confirm_detail").getString(),
                        "",
                        Text.translatable("gui.scatter_modal.clear").getString(),
                        Text.translatable("gui.modal.cancel").getString(),
                        0,
                        doClear,
                        null
                );
            } else {
                doClear.run();
            }
        });
        presetBar.child(w(clrBtn));

        rebuildChips.run();
        presetSection.child(presetBar);
        presetSection.child(chipsContainer);
        root.child(presetSection);

        // 가중치 팔레트 목록
        FlowLayout listBox = ModalChrome.insetBox();
        itemListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        itemListContainer.gap(3);
        listBox.child(itemListContainer);
        root.child(listBox);

        // 항목 추가 바 + 총 가중치 표시
        FlowLayout addBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        addBar.verticalAlignment(VerticalAlignment.CENTER);
        addBar.gap(6);

        ButtonComponent addItemBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PLUS, 20, "scatter.add_item",
                Text.translatable("gui.scatter_modal.add_item"), b -> {
            playClickSound();
            if (items.size() < 10) {
                items.add(new ScatterItem("fern", 10));
                refreshItems();
            } else {
                showStatus(Text.translatable("gui.toast.pattern_too_long").getString(), EditorStyle.semanticWarningText());
            }
        });
        addBar.child(w(addItemBtn));

        totalWeightLabel = Components.label(Text.empty());
        totalWeightLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        addBar.child(w(totalWeightLabel));

        root.child(addBar);

        // 표면 마스크 제어 바
        FlowLayout paramCard = ModalChrome.sectionCard();
        FlowLayout maskRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        maskRow.verticalAlignment(VerticalAlignment.CENTER);
        maskRow.gap(6);

        LabelComponent mskLbl = Components.label(Text.translatable("gui.scatter_modal.surface_mask_label"));
        mskLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        maskRow.child(w(mskLbl));

        surfaceMaskBox = Components.textBox(Sizing.expand(), "grass_block,dirt,moss_block");
        size(surfaceMaskBox, Sizing.expand(), Sizing.fixed(18));
        ((Component) (Object) surfaceMaskBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                playClickSound();
                applyScatter();
                return true;
            }
            return false;
        });
        maskRow.child(w(surfaceMaskBox));
        paramCard.child(maskRow);
        root.child(paramCard);

        // 하단 실행 및 닫기 버튼
        FlowLayout footer = ModalChrome.footer();

        ButtonComponent closeBottomBtn = ModalChrome.neutralButton(
                Text.translatable("gui.modal.cancel"), "scatter.close", b -> {
            playClickSound();
            if (onClose != null) onClose.run();
        });
        footer.child(w(closeBottomBtn));

        ButtonComponent scatterBtn = ModalChrome.primaryButton(
                Text.translatable("gui.scatter_modal.btn_scatter"), "scatter.apply", b -> {
            playClickSound();
            applyScatter();
        });
        footer.child(w(scatterBtn));

        root.child(footer);

        refreshItems();
        AdaptiveContainer.scrollMiddle(root);

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void refreshItems() {
        if (itemListContainer == null) return;
        itemListContainer.clearChildren();

        int totalWeight = 0;
        for (ScatterItem it : items) totalWeight += Math.max(1, it.weight);
        if (totalWeightLabel != null) {
            totalWeightLabel.text(GuiText.tr("gui.scatter_modal.total_weight", totalWeight));
        }

        if (items.isEmpty()) {
            LabelComponent empty = Components.label(Text.translatable("gui.scatter_modal.status.empty"));
            empty.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            empty.horizontalSizing(Sizing.fill(100));
            itemListContainer.child(w(empty));
            return;
        }

        final int denominator = Math.max(1, totalWeight);
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            ScatterItem item = items.get(i);

            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
            row.surface(EditorStyle.surface(EditorStyle.Token.PANEL_HEADER_BG));
            row.padding(Insets.of(2, 2, 6, 6));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(6);

            LabelComponent idxLbl = Components.label(Text.literal("#" + (index + 1)));
            idxLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            size(idxLbl, Sizing.fixed(25), Sizing.fixed(16));
            row.child(w(idxLbl));

            TextBoxComponent blockBox = Components.textBox(Sizing.expand(100));
            blockBox.text(item.blockId);
            blockBox.onChanged().subscribe(val -> item.blockId = val.trim());
            ((Component) (Object) blockBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
                if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                    playClickSound();
                    applyScatter();
                    return true;
                }
                return false;
            });
            size(blockBox, Sizing.expand(100), Sizing.fixed(18));
            row.child(w(blockBox));

            LabelComponent wLbl = Components.label(Text.translatable("gui.scatter_modal.weight_label"));
            wLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row.child(w(wLbl));

            int sharePct = Math.round((Math.max(1, item.weight) * 100f) / denominator);
            LabelComponent pctLbl = Components.label(Text.literal(sharePct + "%"));
            pctLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

            TextBoxComponent weightBox = Components.textBox(Sizing.fixed(40));
            weightBox.text(String.valueOf(item.weight));
            weightBox.onChanged().subscribe(val -> {
                try {
                    item.weight = Math.max(1, Integer.parseInt(val.trim()));
                    int newSum = 0;
                    for (ScatterItem it : items) newSum += Math.max(1, it.weight);
                    if (totalWeightLabel != null) {
                        totalWeightLabel.text(GuiText.tr("gui.scatter_modal.total_weight", newSum));
                    }
                    pctLbl.text(Text.literal(Math.round((item.weight * 100f) / Math.max(1, newSum)) + "%"));
                } catch (Exception ignored) {}
            });
            size(weightBox, Sizing.fixed(40), Sizing.fixed(18));
            row.child(w(weightBox));
            row.child(w(pctLbl));

            if (items.size() > 1) {
                ButtonComponent delBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
                    playClickSound();
                    items.remove(index);
                    refreshItems();
                }));
                size(delBtn, Sizing.fixed(18), Sizing.fixed(18));
                tooltip(delBtn, Text.translatable("gui.panel.io.delete"));
                row.child(w(delBtn));
            }

            itemListContainer.child(row);
        }
        UIButtonStyler.apply(itemListContainer);
    }


    private void applyScatter() {
        if (items.isEmpty()) {
            showStatus(Text.translatable("gui.scatter_modal.status.empty").getString(), EditorStyle.semanticWarningText());
            return;
        }
        if (!EditorState.get().hasSelection) {
            EditorState.get().showToast(Text.translatable("gui.replace_modal.toast.no_selection").getString(), true);
            showStatus(Text.translatable("gui.replace_modal.toast.no_selection").getString(), EditorStyle.semanticDangerText());
            return;
        }

        List<String> blocks = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        for (var item : items) {
            if (item.blockId != null && !item.blockId.isBlank()) {
                blocks.add(item.blockId);
                weights.add(item.weight);
            }
        }
        if (blocks.isEmpty()) {
            showStatus(Text.translatable("gui.scatter_modal.status.empty").getString(), EditorStyle.semanticWarningText());
            return;
        }
        boolean sent = EditCommandHelper.sendScatterCommand(blocks, weights,
            surfaceMaskBox == null ? "" : surfaceMaskBox.getText());
        if (sent) {
            showStatus(GuiText.tr("gui.scatter_modal.status.applied", blocks.size()).getString(), EditorStyle.semanticSuccessText());
        } else {
            showStatus(Text.translatable("gui.toast.pattern_too_long").getString(), EditorStyle.semanticDangerText());
        }
    }

    private void showStatus(String msg, int colorArgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("  " + msg));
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
