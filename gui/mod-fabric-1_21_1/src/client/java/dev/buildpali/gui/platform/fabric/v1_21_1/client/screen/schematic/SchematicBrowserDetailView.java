package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.schematic;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Right column view for Schematic Browser: details, thumbnail preview, metadata,
 * placement trigger and delete action confirmation.
 */
public final class SchematicBrowserDetailView {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onPlayClickSound;
    private final Runnable onCloseModal;
    private final Runnable onListRefreshNeeded;

    private FlowLayout detailContainer;

    public SchematicBrowserDetailView(
            BuildPaliOwoMainScreen mainScreen,
            Runnable onPlayClickSound,
            Runnable onCloseModal,
            Runnable onListRefreshNeeded
    ) {
        this.mainScreen = mainScreen;
        this.onPlayClickSound = onPlayClickSound;
        this.onCloseModal = onCloseModal;
        this.onListRefreshNeeded = onListRefreshNeeded;
    }

    public FlowLayout buildRightColumn() {
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(), Sizing.fill(100));
        rightCol.surface(Surface.flat(0xFF1E1E24));
        rightCol.padding(Insets.of(10));
        rightCol.gap(8);

        detailContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        detailContainer.verticalAlignment(VerticalAlignment.CENTER);
        detailContainer.horizontalAlignment(HorizontalAlignment.CENTER);
        rightCol.child(detailContainer);

        return rightCol;
    }

    public void rebuildDetail() {
        if (detailContainer == null) return;
        detailContainer.clearChildren();

        String selected = SchematicListStore.getSelected();
        if (selected == null || selected.isEmpty()) {
            detailContainer.horizontalAlignment(HorizontalAlignment.CENTER);
            detailContainer.verticalAlignment(VerticalAlignment.CENTER);

            var placeholder = Components.label(Text.literal("" + Text.translatable("gui.schematic_browser.no_selection").getString()));
            placeholder.horizontalSizing(Sizing.fill(100));   // wraps in the details column
            placeholder.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            detailContainer.child(w(placeholder));

            var subtext = Components.label(Text.literal(Text.translatable("gui.schematic_browser.no_selection_hint").getString()));
            subtext.horizontalSizing(Sizing.fill(100));   // wraps in the details column
            subtext.color(Color.ofArgb(0xFF6B7280));
            detailContainer.child(w(subtext));
            return;
        }

        detailContainer.horizontalAlignment(HorizontalAlignment.LEFT);
        detailContainer.verticalAlignment(VerticalAlignment.TOP);

        // 1. 블루프린트 제목 및 위치
        var nameLbl = Components.label(Text.literal("" + selected));
        nameLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
        nameLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        detailContainer.child(w(nameLbl));

        // 2. 썸네일 프리뷰 영역
        BlueprintThumbnailTexture.ensureRegistered();
        FlowLayout thumbCard = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(148));
        thumbCard.surface(Surface.flat(0xFF141418));
        thumbCard.horizontalAlignment(HorizontalAlignment.CENTER);
        thumbCard.verticalAlignment(VerticalAlignment.CENTER);

        var thumbTexture = Components.texture(
                BlueprintThumbnailTexture.ID,
                0, 0, 32, 32, 32, 32
        );
        size(thumbTexture, Sizing.fixed(128), Sizing.fixed(128));
        thumbCard.child(w(thumbTexture));
        detailContainer.child(thumbCard);

        // 3. 메타데이터 카드
        var entries = SchematicListStore.getEntries();
        String sizeInfo = "";
        for (var e : entries) {
            if (e.name().equals(selected)) {
                sizeInfo = e.size();
                break;
            }
        }

        FlowLayout metaBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        metaBox.gap(2);

        var pathInfoLbl = Components.label(Text.literal("§7" + Text.translatable("gui.schematic_browser.location", "§f" + selected).getString()));
        pathInfoLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
        metaBox.child(w(pathInfoLbl));

        if (!sizeInfo.isEmpty()) {
            var sizeLbl = Components.label(Text.literal("§7" + Text.translatable("gui.schematic_browser.size", "§f" + sizeInfo).getString()));
            sizeLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
            metaBox.child(w(sizeLbl));
        }

        var modeLbl = Components.label(Text.literal("§a" + Text.translatable("gui.schematic_browser.paste_tooltip").getString()));
        modeLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
        metaBox.child(w(modeLbl));
        detailContainer.child(metaBox);

        // 4. 액션 버튼 행 (조준점 위치 즉시 배치 / 삭제)
        FlowLayout actionRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actionRow.gap(6);
        actionRow.verticalAlignment(VerticalAlignment.CENTER);

        var pasteBtn = Components.button(Text.literal("" + Text.translatable("gui.panel.io.place").getString()), b -> {
            if (onPlayClickSound != null) onPlayClickSound.run();
            ClipboardCommandHelper.sendPasteCommand();
            if (onCloseModal != null) onCloseModal.run();
        });
        int pasteFill = AdaptiveContainer.fillWeightedPercent(100, 0.60, 6);
        int deleteFill = AdaptiveContainer.fillWeightedPercent(100, 0.40, 6);
        size(pasteBtn, Sizing.fill(pasteFill), Sizing.fixed(22));
        pasteBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF2563EB,
                0xFF3B82F6,
                0xFF1D4ED8
        ));
        UIButtonStyler.markCustomRenderer(pasteBtn);
        tooltip(pasteBtn, Text.translatable("gui.schematic_browser.paste_tooltip"));
        actionRow.child(w(pasteBtn));

        var deleteBtn = Components.button(Text.literal("").append(Text.translatable("gui.panel.io.delete")), b -> {
            if (onPlayClickSound != null) onPlayClickSound.run();
            if (mainScreen != null) {
                mainScreen.modals().openDecisionModal(
                        Text.translatable("gui.schematic_browser.delete_title").getString(),
                        Text.translatable("gui.schematic_browser.delete_headline", selected).getString(),
                        Text.translatable("gui.schematic_browser.delete_detail1").getString(),
                        Text.translatable("gui.schematic_browser.delete_detail2").getString(),
                        Text.translatable("gui.panel.io.delete").getString(),
                        Text.translatable("gui.modal.cancel").getString(),
                        0xFFE11D48,
                        () -> {
                            GuiEditorPackets.schemDelete(selected);
                            SchematicListStore.setSelected("");
                            EditorState.get().deactivateActiveTool();
                            GuiEditorPackets.schemList();
                            if (onListRefreshNeeded != null) onListRefreshNeeded.run();
                        },
                        null
                );
            }
        });
        size(deleteBtn, Sizing.fill(deleteFill), Sizing.fixed(22));
        deleteBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF991B1B,
                0xFFDC2626,
                0xFF7F1D1D
        ));
        UIButtonStyler.markCustomRenderer(deleteBtn);
        tooltip(deleteBtn, Text.translatable("gui.schematic_browser.delete_detail1"));
        actionRow.child(w(deleteBtn));

        detailContainer.child(actionRow);
    }
}
