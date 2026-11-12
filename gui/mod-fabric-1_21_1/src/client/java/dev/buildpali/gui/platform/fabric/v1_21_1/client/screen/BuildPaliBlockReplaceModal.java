package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 *  시각적 블록 치환 & 마스크 스튜디오 모달 (BuildPaliBlockReplaceModal)
 *
 * <p>명령어 직접 타이핑 없이, 원본 블록(마스크 필터)과 대체할 블록 패턴을
 * 조준점(Crosshair Target) 기반 반경 치환 또는 선택 영역 전체 치환 모드로
 * 시각적으로 지정하고 안전하게 실행하는 인스크린 모달입니다.</p>
 */
public final class BuildPaliBlockReplaceModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private TextBoxComponent fromBox;
    private TextBoxComponent toBox;
    private TextBoxComponent radiusBox;
    private boolean isRadiusMode = false;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliBlockReplaceModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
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
        overlay.surface(Surface.BLANK); // ScreenDimRenderer handles dimming
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        // 적응형 다이얼로그 카드 (640~820px 너비, 440~580px 높이)
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 640, 820);
        int innerW = Math.max(120, cardW - 24);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 640, 820, 440, 580);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(12));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (아이콘 + 타이틀 + ✗ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 20 + 8, 60, 92);
        var titleLbl = Components.label(Text.literal("" + Text.translatable("gui.replace_modal.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> closeModal()));
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 섹션들
        // ── 2-1. 원본 블록 / 마스크 필터 (From) ──
        FlowLayout fromSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fromSection.surface(Surface.flat(0xFF1E1E24));
        fromSection.padding(Insets.of(8));
        fromSection.gap(5);

        var fromLbl = Components.label(Text.translatable("gui.replace_modal.from_label"));
        fromLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        fromSection.child(w(fromLbl));

        fromBox = Components.textBox(Sizing.fill(100), "");
        fromBox.setSuggestion(Text.translatable("gui.replace_modal.from_suggestion").getString());
        fromSection.child(w(fromBox));

        // 퀵 프리셋 버튼들
        FlowLayout fromBtns = BPViewBuilder.iconGrid(4);
        addQuickIconButton(fromBtns, GuiIconResources.CUBE, "replace.from.all", Text.translatable("gui.replace_modal.all"), "");
        addQuickIconButton(fromBtns, GuiIconResources.AIR, "replace.from.air", Text.translatable("gui.replace_modal.air_only"), "#air");
        addQuickIconButton(fromBtns, GuiIconResources.MATERIAL, "replace.from.solid", Text.translatable("gui.replace_modal.non_air"), "!#air");
        addQuickIconButton(fromBtns, GuiIconResources.BIOME, "replace.from.terrain", Text.translatable("gui.replace_modal.natural_terrains"), "stone,dirt,grass_block");
        fromSection.child(fromBtns);
        card.child(fromSection);

        // ── 2-2. 대체할 블록 / 패턴 (To) ──
        FlowLayout toSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        toSection.surface(Surface.flat(0xFF1E1E24));
        toSection.padding(Insets.of(8));
        toSection.gap(5);

        var toLbl = Components.label(Text.translatable("gui.replace_modal.to_label"));
        toLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        toSection.child(w(toLbl));

        toBox = Components.textBox(Sizing.fill(100), "stone");
        toBox.setSuggestion("e.g. stone or 50%stone,50%andesite");
        toSection.child(w(toBox));

        // 퀵 프리셋 버튼들
        FlowLayout toBtns = BPViewBuilder.iconGrid(4);
        addQuickToItemButton(toBtns, net.minecraft.item.Items.AIR.getDefaultStack(), "replace.to.air", "Air (Delete)", "air");
        addQuickToItemButton(toBtns, net.minecraft.item.Items.STONE.getDefaultStack(), "replace.to.stone", "Stone", "stone");
        addQuickToItemButton(toBtns, net.minecraft.item.Items.GLASS.getDefaultStack(), "replace.to.glass", "Glass", "glass");
        addQuickToItemButton(toBtns, net.minecraft.item.Items.OAK_PLANKS.getDefaultStack(), "replace.to.oak_planks", "Oak Planks", "oak_planks");

        var currentPatBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PALETTE, 22, "replace.to.pattern",
                Text.translatable("gui.replace_modal.use_current_pattern"), b -> {
            playClickSound();
            var state = WorldEditorPanelState.get();
            if (state != null) {
                String pat = state.buildPatternExpr();
                if (pat != null && !pat.isBlank()) toBox.setText(pat);
            }
        });
        toBtns.child(w(currentPatBtn));

        toSection.child(toBtns);
        card.child(toSection);

        // ── 2-3. 치환 범위 및 타겟 모드 ──
        FlowLayout scopeSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        scopeSection.surface(Surface.flat(0xFF1E1E24));
        scopeSection.padding(Insets.of(8));
        scopeSection.gap(6);

        var scopeLbl = Components.label(Text.translatable("gui.replace_modal.scope_label"));
        scopeLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        scopeSection.child(w(scopeLbl));

        FlowLayout modeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        modeRow.gap(6);
        modeRow.verticalAlignment(VerticalAlignment.CENTER);

        var selBoxModeBtn = BPViewBuilder.squareToggleBtn(GuiIconResources.REGION, 22, "replace.scope.selection",
                Text.translatable("gui.replace_modal.scope_selection"), () -> !isRadiusMode, b -> {
            playClickSound();
            isRadiusMode = false;
        });
        modeRow.child(w(selBoxModeBtn));

        var radiusModeBtn = BPViewBuilder.squareToggleBtn(GuiIconResources.SPHERE, 22, "replace.scope.radius",
                Text.translatable("gui.replace_modal.scope_radius"), () -> isRadiusMode, b -> {
            playClickSound();
            isRadiusMode = true;
        });
        modeRow.child(w(radiusModeBtn));

        scopeSection.child(modeRow);

        FlowLayout radiusInputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        radiusInputRow.verticalAlignment(VerticalAlignment.CENTER);
        radiusInputRow.gap(6);

        var radLbl = Components.label(Text.translatable("gui.replace_modal.radius_label"));
        radLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        radiusInputRow.child(w(radLbl));

        radiusBox = Components.textBox(Sizing.fixed(60), "10");
        radiusInputRow.child(w(radiusBox));

        var targetHint = Components.label(Text.translatable("gui.replace_modal.crosshair_hint"));
        radiusInputRow.child(w(targetHint));

        scopeSection.child(radiusInputRow);
        card.child(scopeSection);

        // 엔터 키 입력 시 즉시 치환 실행
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                executeReplace();
                return true;
            }
            return false;
        });
        ((Component) (Object) fromBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                executeReplace();
                return true;
            }
            return false;
        });
        ((Component) (Object) toBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                executeReplace();
                return true;
            }
            return false;
        });
        ((Component) (Object) radiusBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                executeReplace();
                return true;
            }
            return false;
        });

        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(26));
        actions.horizontalAlignment(HorizontalAlignment.RIGHT);
        actions.gap(6);
        actions.verticalAlignment(VerticalAlignment.CENTER);

        var cancelBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLOSE, 22, "replace.cancel",
                Text.translatable("gui.modal.cancel"), b -> closeModal());
        actions.child(w(cancelBtn));

        var executeBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.REPLACE, 22, "replace.execute",
                Text.translatable("gui.replace_modal.execute"),
                0xFF2563EB, 0xFF3B82F6, 0xFF60A5FA, b -> executeReplace());
        actions.child(w(executeBtn));

        card.child(actions);
        AdaptiveContainer.scrollMiddle(card);   // on a small screen the footer's buttons went off the bottom
        overlay.child(card);

        return overlay;
    }

    private void addQuickIconButton(FlowLayout parent, net.minecraft.util.Identifier icon, String id,
                                    Text tip, String value) {
        var btn = BPViewBuilder.squareIconBtn(icon, 22, id, tip, b -> {
            playClickSound();
            if (fromBox != null) fromBox.setText(value);
        });
        parent.child(w(btn));
    }

    private void addQuickToItemButton(FlowLayout parent, net.minecraft.item.ItemStack stack, String id,
                                      String label, String value) {
        var btn = Components.button(Text.empty(), b -> {
            playClickSound();
            if (toBox != null) toBox.setText(value);
        });
        size(btn, Sizing.fixed(22), Sizing.fixed(22));
        GuiIconResources.styleItemSquareButton(btn, stack);
        w(btn).id(id);
        tooltip(btn, Text.literal(label));
        parent.child(w(btn));
    }

    private void executeReplace() {
        playClickSound();
        String from = fromBox != null ? fromBox.getText().trim() : "";
        String to = toBox != null ? toBox.getText().trim() : "stone";
        if (to.isEmpty()) to = "air";

        if (isRadiusMode) {
            int radius = 10;
            try {
                if (radiusBox != null) radius = Math.max(1, Math.min(128, Integer.parseInt(radiusBox.getText().trim())));
            } catch (Exception ignored) {}

            EditCommandHelper.sendReplaceNearCommand(radius, from, to);
            EditorState.get().showToast(GuiText.tr("gui.replace_modal.toast.radius", radius).getString(), false);
            closeModal();
        } else {
            // 선택 영역 내 치환
            if (!EditorState.get().hasSelection) {
                EditorState.get().showToast(Text.translatable("gui.replace_modal.toast.no_selection").getString(), true);
                return;
            }

            GuiEditorPackets.op("replace", to, 1, "", from);
            EditorState.get().showToast(Text.translatable("gui.replace_modal.toast.selection").getString(), false);
            closeModal();
        }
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
