package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.schematic;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ModalChrome;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 *  전문 스키매틱 & 블루프린트 브라우저 모달 (BuildPaliSchematicBrowserModal)
 */
public final class BuildPaliSchematicBrowserModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private final SchematicBrowserListView listView;
    private final SchematicBrowserDetailView detailView;

    private FlowLayout overlay;
    private TextBoxComponent saveNameBox;
    private long shownVersion = -1L;

    public BuildPaliSchematicBrowserModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

        this.listView = new SchematicBrowserListView(this::playClickSound, this::rebuildDetail);
        this.detailView = new SchematicBrowserDetailView(
                mainScreen,
                this::playClickSound,
                this::closeModal,
                () -> {
                    rebuildList();
                    rebuildDetail();
                }
        );

        GuiEditorPackets.schemList();
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(this::closeModal);

        // 반응형 다이얼로그 카드
        FlowLayout card = ModalChrome.styleCardWithHook(
                AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640),
                this::pollListUpdates);
        ModalChrome.bindEscape(card, this::closeModal);

        // 1. 헤더 (타이틀 + 새로고침 + 닫기)
        var refreshBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.REFRESH, ModalChrome.CLOSE_SIZE, "schem.refresh",
                Text.translatable("gui.panel.io.refresh"),
                b -> {
                    playClickSound();
                    GuiEditorPackets.schemList();
                    rebuildList();
                    rebuildDetail();
                });
        card.child(ModalChrome.headerBlock(
                Text.translatable("gui.schematic_browser.title"), null, "schem.close", this::closeModal, w(refreshBtn)));

        // 2. 바디 2열 레이아웃 (좌: 파일/폴더 트리 목록, 우: 상세 정보 및 3D 썸네일)
        FlowLayout bodyColumns = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        bodyColumns.gap(8);
        bodyColumns.child(listView.buildLeftColumn());
        bodyColumns.child(detailView.buildRightColumn());
        card.child(bodyColumns);

        // 3. 하단 저장 바 (선택 영역을 블루프린트로 즉시 저장)
        card.child(ModalChrome.separator());
        FlowLayout saveBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        saveBar.verticalAlignment(VerticalAlignment.CENTER);
        saveBar.gap(6);

        var saveLbl = Components.label(Text.literal(Text.translatable("gui.schematic_browser.save_label").getString() + ":"));
        saveLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        saveBar.child(w(saveLbl));

        saveNameBox = Components.textBox(Sizing.expand(), "");
        saveNameBox.setSuggestion("my_blueprint");
        saveNameBox.onChanged().subscribe(val -> saveNameBox.setSuggestion(val.isEmpty() ? "my_blueprint" : null));
        Runnable saveAction = () -> {
            if (!EditorState.get().hasSelection) {
                playClickSound();
                EditorState.get().showToast(Text.translatable("gui.export_modal.toast.select_first").getString(), true);
                return;
            }
            String name = saveNameBox.getText();
            if (name == null || name.isBlank()) {
                playClickSound();
                EditorState.get().showToast(Text.translatable("gui.schematic_browser.toast.enter_name").getString(), true);
                return;
            }
            playClickSound();
            String fullPath = SchematicListStore.getFolder() + name.trim();
            GuiEditorPackets.schemSaveSelection(fullPath);
            EditorState.get().showToast(Text.translatable("gui.toast.clip_saved", fullPath).getString(), false);
            saveNameBox.setText("");
            GuiEditorPackets.schemList();
            rebuildList();
        };
        ((Component) (Object) saveNameBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                saveAction.run();
                return true;
            }
            return false;
        });
        saveBar.child(w(saveNameBox));

        var saveBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.SAVE, 20, "schem.save",
                Text.translatable("gui.panel.io.save"),
                b -> saveAction.run());
        saveBar.child(w(saveBtn));

        card.child(saveBar);
        overlay.child(card);

        shownVersion = SchematicListStore.version();
        rebuildList();
        rebuildDetail();

        return overlay;
    }

    private void pollListUpdates() {
        long v = SchematicListStore.version();
        if (v == shownVersion) return;
        shownVersion = v;
        var mc = MinecraftClient.getInstance();
        if (mc != null) {
            mc.send(() -> {
                rebuildList();
                rebuildDetail();
            });
        }
    }

    private void rebuildList() {
        listView.rebuildList();
    }

    private void rebuildDetail() {
        detailView.rebuildDetail();
    }

    public void closeModal() {
        playClickSound();
        if (onClose != null) onClose.run();
    }

    private void playClickSound() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }
}
