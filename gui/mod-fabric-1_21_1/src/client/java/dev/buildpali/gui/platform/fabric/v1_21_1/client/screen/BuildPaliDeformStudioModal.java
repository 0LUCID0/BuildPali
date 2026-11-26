package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.EditCommandHelper;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

import dev.buildpali.core.logic.expression.ExpressionParser;
import dev.buildpali.gui.common.math.DeformFormulaValidator;
import dev.buildpali.gui.common.math.DeformMathConverter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformMeshCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformPresetStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import org.lwjgl.glfw.GLFW;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 *  기하 수식 변형 & 메쉬 디폼 스튜디오 모달 (BuildPaliDeformStudioModal)
 */
public final class BuildPaliDeformStudioModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private TextBoxComponent xBox;
    private TextBoxComponent yBox;
    private TextBoxComponent zBox;
    private DeformMeshCanvas canvas;
    private LabelComponent latexPreview;
    private LabelComponent syntaxStatusLabel;
    private LabelComponent statusLabel;
    private boolean formulasValid = true;
    private int selectedLod = 9;

    private final AtomicInteger debounceSeq = new AtomicInteger();
    private static final ScheduledExecutorService DEBOUNCER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "buildpali-deform-modal-debounce");
        t.setDaemon(true);
        return t;
    });

    public BuildPaliDeformStudioModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(onClose);

        FlowLayout root = AdaptiveContainer.autoCard(0.72, 0.85, 320, 620, 160, 440);
        ModalChrome.styleCard(root);
        ModalChrome.bindEscape(root, onClose);

        statusLabel = Components.label(Text.translatable("gui.deform_studio.status_idle"));
        root.child(ModalChrome.headerBlock(
                Text.translatable("gui.deform_studio.title"),
                statusLabel,
                "deform.close_top",
                onClose
        ));

        // 수식 안내 도움말 박스
        FlowLayout helpBox = ModalChrome.insetBox();

        LabelComponent help1 = Components.label(Text.translatable("gui.deform_studio.help_vars"));
        help1.horizontalSizing(Sizing.fill(100));   // wraps
        help1.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        LabelComponent help2 = Components.label(Text.translatable("gui.deform_studio.help_result"));
        help2.horizontalSizing(Sizing.fill(100));
        help2.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        helpBox.child(w(help1));
        helpBox.child(w(help2));
        root.child(helpBox);

        // X, Y, Z 수식 입력 행
        FlowLayout formulaCard = ModalChrome.sectionCard();

        // X 수식
        FlowLayout xRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        xRow.verticalAlignment(VerticalAlignment.CENTER);
        xRow.gap(6);
        LabelComponent xLbl = Components.label(Text.literal("X' = "));
        xLbl.color(Color.ofArgb(EditorStyle.axisColor('X')));
        size(xLbl, Sizing.fixed(30), Sizing.fixed(16));
        xBox = Components.textBox(Sizing.fill(100));
        xBox.text("x");
        xBox.onChanged().subscribe(val -> validateFormulas());
        bindEnter(xBox);
        size(xBox, Sizing.expand(100), Sizing.fixed(20));   // beside its label: what the label leaves
        xRow.child(w(xLbl));
        xRow.child(w(xBox));
        formulaCard.child(xRow);

        // Y 수식
        FlowLayout yRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        yRow.verticalAlignment(VerticalAlignment.CENTER);
        yRow.gap(6);
        LabelComponent yLbl = Components.label(Text.literal("Y' = "));
        yLbl.color(Color.ofArgb(EditorStyle.axisColor('Y')));
        size(yLbl, Sizing.fixed(30), Sizing.fixed(16));
        yBox = Components.textBox(Sizing.fill(100));
        yBox.text("y");
        yBox.onChanged().subscribe(val -> validateFormulas());
        bindEnter(yBox);
        size(yBox, Sizing.expand(100), Sizing.fixed(20));
        yRow.child(w(yLbl));
        yRow.child(w(yBox));
        formulaCard.child(yRow);

        // Z 수식
        FlowLayout zRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        zRow.verticalAlignment(VerticalAlignment.CENTER);
        zRow.gap(6);
        LabelComponent zLbl = Components.label(Text.literal("Z' = "));
        zLbl.color(Color.ofArgb(EditorStyle.axisColor('Z')));
        size(zLbl, Sizing.fixed(30), Sizing.fixed(16));
        zBox = Components.textBox(Sizing.fill(100));
        zBox.text("z");
        zBox.onChanged().subscribe(val -> validateFormulas());
        bindEnter(zBox);
        size(zBox, Sizing.expand(100), Sizing.fixed(20));
        zRow.child(w(zLbl));
        zRow.child(w(zBox));
        formulaCard.child(zRow);

        root.child(formulaCard);

        // 3D 실시간 변형 메쉬 뷰 캔버스
        canvas = new DeformMeshCanvas(120);
        canvas.updateFormulas("x", "y", "z");
        root.child(w(canvas.getContainer()));

        // 메쉬 LOD 및 뷰 각도 리셋 바
        FlowLayout canvasBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        canvasBar.verticalAlignment(VerticalAlignment.CENTER);
        canvasBar.gap(4);
        LabelComponent lodLbl = Components.label(Text.translatable("gui.deform.lod"));
        lodLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        ButtonComponent lod7Btn = Components.button(Text.literal("7²"), b -> {});
        ButtonComponent lod9Btn = Components.button(Text.literal("9²"), b -> {});
        ButtonComponent lod13Btn = Components.button(Text.literal("13²"), b -> {});
        Runnable syncLodChips = () -> {
            styleLodChip(lod7Btn, "7²", selectedLod == 7);
            styleLodChip(lod9Btn, "9²", selectedLod == 9);
            styleLodChip(lod13Btn, "13²", selectedLod == 13);
        };
        lod7Btn.onPress(b -> { selectedLod = 7; canvas.setGridSize(7); syncLodChips.run(); });
        lod9Btn.onPress(b -> { selectedLod = 9; canvas.setGridSize(9); syncLodChips.run(); });
        lod13Btn.onPress(b -> { selectedLod = 13; canvas.setGridSize(13); syncLodChips.run(); });
        size(lod7Btn, Sizing.fixed(24), Sizing.fixed(16));
        size(lod9Btn, Sizing.fixed(24), Sizing.fixed(16));
        size(lod13Btn, Sizing.fixed(28), Sizing.fixed(16));
        tooltip(lod7Btn, Text.translatable("gui.deform.lod.low"));
        tooltip(lod9Btn, Text.translatable("gui.deform.lod.standard"));
        tooltip(lod13Btn, Text.translatable("gui.deform.lod.high"));
        syncLodChips.run();
        ButtonComponent resetAngleBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.REFRESH, 18, "deform.reset_view",
                Text.translatable("gui.deform.reset_view.tooltip"),
                b -> canvas.resetView());
        canvasBar.child(w(lodLbl));
        canvasBar.child(w(lod7Btn));
        canvasBar.child(w(lod9Btn));
        canvasBar.child(w(lod13Btn));
        FlowLayout spCanvas = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));   // what the row leaves
        canvasBar.child(spCanvas);
        canvasBar.child(w(resetAngleBtn));
        root.child(canvasBar);

        // 문법 검증 상태 및 LaTeX 뷰 카드
        FlowLayout latexCard = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        latexCard.surface(EditorStyle.modalInsetSurface());
        latexCard.padding(Insets.of(4, 4, 6, 6));
        latexCard.verticalAlignment(VerticalAlignment.CENTER);
        latexCard.gap(6);

        latexPreview = Components.label(Text.literal(
            DeformMathConverter.toInlineLatex(xBox.getText(), yBox.getText(), zBox.getText())
        ));
        latexPreview.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        latexPreview.horizontalSizing(Sizing.expand(100));

        ButtonComponent copyLatexBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.CLIPBOARD, 18, "deform.copy_latex",
                Text.translatable("gui.deform.latex.copy.tooltip"),
                b -> {
                    String fullLatex = DeformMathConverter.toSystemLatex(xBox.getText(), yBox.getText(), zBox.getText());
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc != null && mc.keyboard != null) {
                        mc.keyboard.setClipboard(fullLatex);
                    }
                    showStatus(Text.translatable("gui.deform.latex.copied_toast").getString(), EditorStyle.semanticSuccessText());
                });

        latexCard.child(w(latexPreview));
        latexCard.child(w(copyLatexBtn));
        root.child(latexCard);

        // 문법 검증 상태
        syntaxStatusLabel = Components.label(Text.translatable("gui.deform.syntax.valid"));
        syntaxStatusLabel.horizontalSizing(Sizing.fill(100));
        syntaxStatusLabel.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
        syntaxStatusLabel.margins(Insets.of(2, 2, 2, 2));
        root.child(w(syntaxStatusLabel));

        // 사용자 커스텀 프리셋 툴바
        FlowLayout presetBar = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.gap(4);

        LabelComponent presetLbl = Components.label(Text.translatable("gui.deform.presets"));
        presetLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(presetLbl));

        TextBoxComponent presetNameInput = Components.textBox(Sizing.fixed(90));
        presetNameInput.setPlaceholder(Text.translatable("gui.deform.presets.default_name"));
        size(presetNameInput, Sizing.fixed(90), Sizing.fixed(18));
        presetBar.child(w(presetNameInput));

        FlowLayout userPresetChips = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        userPresetChips.gap(3);

        Runnable refreshPresets = new Runnable() {
            @Override
            public void run() {
                userPresetChips.clearChildren();
                var list = DeformPresetStore.getPresets();
                if (list.isEmpty()) {
                    LabelComponent emptyLbl = Components.label(Text.translatable("gui.deform.presets.empty"));
                    emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                    userPresetChips.child(w(emptyLbl));
                } else {
                    for (var p : list) {
                        FlowLayout chip = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(18));
                        chip.gap(1);
                        ButtonComponent loadB = Components.button(Text.literal(p.name()), b -> {
                            setPreset(p.name(), p.xExpr(), p.yExpr(), p.zExpr());
                        });
                        size(loadB, Sizing.content(), Sizing.fixed(18));
                        ButtonComponent delB = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
                            DeformPresetStore.deletePreset(p.id());
                            this.run();
                        }));
                        size(delB, Sizing.fixed(16), Sizing.fixed(18));
                        tooltip(delB, Text.translatable("gui.deform.presets.delete"));
                        chip.child(w(loadB));
                        chip.child(w(delB));
                        userPresetChips.child(chip);
                    }
                    UIButtonStyler.apply(userPresetChips);
                }
            }
        };

        ButtonComponent savePresetBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.SAVE, 18, "deform.save_preset",
                Text.translatable("gui.deform.presets.save.tooltip"),
                b -> {
                    String name = presetNameInput.getText().trim();
                    if (name.isEmpty()) name = Text.translatable("gui.deform.presets.default_name").getString() + " #" + (DeformPresetStore.count() + 1);
                    DeformPresetStore.savePreset(name, xBox.getText(), yBox.getText(), zBox.getText());
                    showStatus(Text.translatable("gui.deform.presets.saved_toast", name).getString(), EditorStyle.semanticSuccessText());
                    presetNameInput.setText("");
                    refreshPresets.run();
                });
        presetBar.child(w(savePresetBtn));

        root.child(presetBar);
        refreshPresets.run();
        root.child(w(userPresetChips));

        // 하단 제어 버튼
        FlowLayout footer = ModalChrome.footer();

        ButtonComponent closeBottomBtn = ModalChrome.neutralButton(
                Text.translatable("gui.deform.close"), "deform.close",
                b -> {
                    if (onClose != null) onClose.run();
                });
        footer.child(w(closeBottomBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent applyBtn = ModalChrome.primaryButton(
                Text.translatable("gui.deform.apply"), "deform.apply",
                b -> {
                    applyDeform();
                    playClickSound();
                });
        footer.child(w(applyBtn));

        root.child(footer);

        AdaptiveContainer.scrollMiddle(root);
        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void bindEnter(TextBoxComponent box) {
        ((Component) (Object) box).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                applyDeform();
                playClickSound();
                return true;
            }
            return false;
        });
    }

    private static void styleLodChip(ButtonComponent btn, String label, boolean active) {
        btn.setMessage(EditorStyle.styledButtonText(Text.literal(label), active));
        btn.renderer(EditorStyle.chip(active));
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
    }

    private void setPreset(String label, String xExpr, String yExpr, String zExpr) {
        if (xBox != null) xBox.text(xExpr);
        if (yBox != null) yBox.text(yExpr);
        if (zBox != null) zBox.text(zExpr);
        validateFormulas();
        showStatus(Text.translatable("gui.deform.presets.loaded_toast", label).getString(), EditorStyle.semanticSuccessText());
        playClickSound();
    }

    private void validateFormulas() {
        if (syntaxStatusLabel == null) return;
        String x = xBox != null ? xBox.getText().trim() : "";
        String y = yBox != null ? yBox.getText().trim() : "";
        String z = zBox != null ? zBox.getText().trim() : "";

        DeformFormulaValidator.Result result = DeformFormulaValidator.validate(x, y, z);
        if (!result.isValid()) {
            formulasValid = false;
            syntaxStatusLabel.text(Text.translatable(result.messageKey()));
            syntaxStatusLabel.color(Color.ofArgb(
                    result.status() == DeformFormulaValidator.Status.EMPTY
                            ? EditorStyle.semanticWarningText()
                            : EditorStyle.semanticDangerText()));
            return;
        }
        if (ExpressionParser.validateError(x) != null
                || ExpressionParser.validateError(y) != null
                || ExpressionParser.validateError(z) != null) {
            formulasValid = false;
            syntaxStatusLabel.text(Text.translatable("gui.deform_studio.syntax_error"));
            syntaxStatusLabel.color(Color.ofArgb(EditorStyle.semanticDangerText()));
            return;
        }

        formulasValid = true;
        syntaxStatusLabel.text(Text.translatable(result.messageKey()));
        syntaxStatusLabel.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
        if (latexPreview != null) {
            latexPreview.text(Text.literal(DeformMathConverter.toInlineLatex(x, y, z)));
        }

        if (canvas != null) {
            int currentSeq = debounceSeq.incrementAndGet();
            DEBOUNCER.schedule(() -> {
                if (debounceSeq.get() == currentSeq) {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc != null) {
                        mc.execute(() -> {
                            if (debounceSeq.get() == currentSeq && canvas != null) {
                                canvas.updateFormulas(x, y, z);
                            }
                        });
                    }
                }
            }, 100, TimeUnit.MILLISECONDS);
        }
    }

    private void applyDeform() {
        validateFormulas();
        if (!formulasValid) {
            showStatus(Text.translatable("gui.deform_studio.syntax_error").getString(), EditorStyle.semanticDangerText());
            return;
        }
        String x = xBox != null ? xBox.getText().trim() : "x";
        String y = yBox != null ? yBox.getText().trim() : "y";
        String z = zBox != null ? zBox.getText().trim() : "z";

        String combinedExpr = "x=" + x + "; y=" + y + "; z=" + z;
        EditCommandHelper.sendDeformCommand(combinedExpr);
        showStatus(GuiText.tr("gui.deform_studio.sent", combinedExpr).getString(), EditorStyle.semanticSuccessText());
    }

    private void showStatus(String msg, int colorArgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("[" + msg + "]"));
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
