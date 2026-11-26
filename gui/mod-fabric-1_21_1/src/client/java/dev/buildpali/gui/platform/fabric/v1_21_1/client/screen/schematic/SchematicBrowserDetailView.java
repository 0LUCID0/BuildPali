package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.schematic;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ModalChrome;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BlueprintInteractivePreviewComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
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
    private FlowLayout actionRow;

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
        rightCol.surface(EditorStyle.modalSectionSurface());
        rightCol.padding(Insets.of(10));
        rightCol.gap(6);

        detailContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        detailContainer.gap(4);

        var detailScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), detailContainer);
        detailScroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        rightCol.child(detailScroll);

        actionRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        actionRow.horizontalAlignment(HorizontalAlignment.RIGHT);
        actionRow.gap(6);
        actionRow.verticalAlignment(VerticalAlignment.CENTER);
        rightCol.child(actionRow);

        return rightCol;
    }

    public void rebuildDetail() {
        if (detailContainer == null) return;
        detailContainer.clearChildren();
        if (actionRow != null) actionRow.clearChildren();

        String selected = SchematicListStore.getSelected();
        if (selected == null || selected.isEmpty()) {
            detailContainer.horizontalAlignment(HorizontalAlignment.CENTER);
            detailContainer.verticalAlignment(VerticalAlignment.CENTER);

            var placeholder = Components.label(Text.translatable("gui.schematic_browser.no_selection"));
            placeholder.horizontalSizing(Sizing.fill(100));   // wraps in the details column
            placeholder.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            detailContainer.child(w(placeholder));

            var subtext = Components.label(Text.translatable("gui.schematic_browser.no_selection_hint"));
            subtext.horizontalSizing(Sizing.fill(100));   // wraps in the details column
            subtext.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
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

        // 2. 인터랙티브 3D / 고해상도 썸네일 프리뷰 영역
        BlueprintThumbnailTexture.ensureRegistered();
        var mc = MinecraftClient.getInstance();
        int sh = (mc != null && mc.getWindow() != null) ? mc.getWindow().getScaledHeight() : 480;
        int thumbH = Math.max(84, Math.min(200, sh / 3));
        FlowLayout thumbCard = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(thumbH));
        thumbCard.surface(EditorStyle.modalInsetSurface());
        thumbCard.horizontalAlignment(HorizontalAlignment.CENTER);
        thumbCard.verticalAlignment(VerticalAlignment.CENTER);

        var previewWidget = new BlueprintInteractivePreviewComponent();
        size(previewWidget, Sizing.fill(100), Sizing.fill(100));
        thumbCard.child(previewWidget);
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

        var pathInfoLbl = Components.label(
            Text.translatable("gui.schematic_browser.location",
                Text.literal(selected).styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.TEXT)))));
        pathInfoLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        pathInfoLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
        metaBox.child(w(pathInfoLbl));

        if (!sizeInfo.isEmpty()) {
            var sizeLbl = Components.label(
                Text.translatable("gui.schematic_browser.size",
                    Text.literal(sizeInfo).styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.TEXT)))));
            sizeLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            sizeLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
            metaBox.child(w(sizeLbl));
        }

        var modeLbl = Components.label(Text.translatable("gui.schematic_browser.paste_tooltip"));
        modeLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        modeLbl.horizontalSizing(Sizing.fill(100));   // wraps in the details column
        metaBox.child(w(modeLbl));
        detailContainer.child(metaBox);

        // 4. 고정 액션 버튼 행 (삭제 좌측 / 조준점 배치 우측)
        if (actionRow != null) {
            var deleteBtn = ModalChrome.dangerButton(
                    Text.translatable("gui.panel.io.delete"), "schem.delete",
                    b -> {
                        if (onPlayClickSound != null) onPlayClickSound.run();
                        if (mainScreen != null) {
                            mainScreen.modals().openDecisionModal(
                                    Text.translatable("gui.schematic_browser.delete_title").getString(),
                                    Text.translatable("gui.schematic_browser.delete_headline", selected).getString(),
                                    Text.translatable("gui.schematic_browser.delete_detail1").getString(),
                                    Text.translatable("gui.schematic_browser.delete_detail2").getString(),
                                    Text.translatable("gui.panel.io.delete").getString(),
                                    Text.translatable("gui.modal.cancel").getString(),
                                    0,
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
            actionRow.child(w(deleteBtn));

            var pasteBtn = ModalChrome.primaryButton(
                    Text.translatable("gui.schematic_browser.paste_btn"), "schem.paste",
                    b -> {
                        if (onPlayClickSound != null) onPlayClickSound.run();
                        ClipboardCommandHelper.sendPasteCommand();
                        if (onCloseModal != null) onCloseModal.run();
                    });
            tooltip(pasteBtn, Text.translatable("gui.schematic_browser.paste_tooltip"));
            actionRow.child(w(pasteBtn));
            UIButtonStyler.apply(actionRow);
        }
    }
}
