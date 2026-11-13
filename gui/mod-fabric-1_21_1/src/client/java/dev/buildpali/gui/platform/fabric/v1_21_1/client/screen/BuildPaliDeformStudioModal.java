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

import dev.buildpali.gui.common.layout.ResponsiveLayoutMath;
import dev.buildpali.gui.common.math.DeformFormulaValidator;
import dev.buildpali.gui.common.math.DeformMathConverter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformMeshCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformPresetStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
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
    private boolean ignoreFirstBackdropClick = true;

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

        int modalW = ResponsiveLayoutMath.resolveResponsiveWidth(sw, 0.72, 320, 620);
        // never taller than the screen (a floor of 260 made it so on a 240-high one); the middle scrolls instead
        int modalH = Math.min(420, Math.max(160, sh - 16));

        FlowLayout root = Containers.verticalFlow(Sizing.fixed(modalW), Sizing.fixed(modalH));
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.translatable("gui.deform_studio.title"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.translatable("gui.deform_studio.status_idle"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        ButtonComponent closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), btn -> {
            if (onClose != null) onClose.run();
        }));
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));

        header.child(w(title));
        header.child(w(statusLabel));
        header.child(w(spacer));
        header.child(w(closeBtn));
        root.child(header);

        // 수식 안내 도움말 박스
        FlowLayout helpBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        helpBox.surface(Surface.flat(0x30000000));
        helpBox.padding(Insets.of(6));
        helpBox.margins(Insets.bottom(8));

        LabelComponent help1 = Components.label(Text.translatable("gui.deform_studio.help_vars"));
        help1.horizontalSizing(Sizing.fill(100));   // wraps
        help1.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        LabelComponent help2 = Components.label(Text.translatable("gui.deform_studio.help_result"));
        help2.color(Color.ofRgb(0x88AAAAAA));

        helpBox.child(w(help1));
        helpBox.child(w(help2));
        root.child(helpBox);

        // X, Y, Z 수식 입력 행
        FlowLayout formulaCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        formulaCard.surface(Surface.flat(0x40101520));
        formulaCard.padding(Insets.of(8));
        formulaCard.gap(6);

        // X 수식
        FlowLayout xRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        xRow.verticalAlignment(VerticalAlignment.CENTER);
        xRow.gap(6);
        LabelComponent xLbl = Components.label(Text.literal("X' = "));
        xLbl.color(Color.ofRgb(0xFF6B6B));
        size(xLbl, Sizing.fixed(30), Sizing.fixed(16));
        xBox = Components.textBox(Sizing.fill(100));
        xBox.text("x");
        xBox.onChanged().subscribe(val -> validateFormulas());
        size(xBox, Sizing.expand(100), Sizing.fixed(20));   // beside its label: what the label leaves
        xRow.child(w(xLbl));
        xRow.child(w(xBox));
        formulaCard.child(xRow);

        // Y 수식
        FlowLayout yRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        yRow.verticalAlignment(VerticalAlignment.CENTER);
        yRow.gap(6);
        LabelComponent yLbl = Components.label(Text.literal("Y' = "));
        yLbl.color(Color.ofRgb(0x55FF55));
        size(yLbl, Sizing.fixed(30), Sizing.fixed(16));
        yBox = Components.textBox(Sizing.fill(100));
        yBox.text("y");
        yBox.onChanged().subscribe(val -> validateFormulas());
        size(yBox, Sizing.expand(100), Sizing.fixed(20));
        yRow.child(w(yLbl));
        yRow.child(w(yBox));
        formulaCard.child(yRow);

        // Z 수식
        FlowLayout zRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        zRow.verticalAlignment(VerticalAlignment.CENTER);
        zRow.gap(6);
        LabelComponent zLbl = Components.label(Text.literal("Z' = "));
        zLbl.color(Color.ofRgb(0x4A90E2));
        size(zLbl, Sizing.fixed(30), Sizing.fixed(16));
        zBox = Components.textBox(Sizing.fill(100));
        zBox.text("z");
        zBox.onChanged().subscribe(val -> validateFormulas());
        size(zBox, Sizing.expand(100), Sizing.fixed(20));
        zRow.child(w(zLbl));
        zRow.child(w(zBox));
        formulaCard.child(zRow);

        root.child(formulaCard);

        // 3D 실시간 변형 메쉬 뷰 캔버스
        canvas = new DeformMeshCanvas(120);
        root.child(w(canvas.getContainer()));

        // 메쉬 LOD 및 뷰 각도 리셋 바
        FlowLayout canvasBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        canvasBar.verticalAlignment(VerticalAlignment.CENTER);
        canvasBar.gap(3);
        LabelComponent lodLbl = Components.label(Text.literal("LOD: "));
        lodLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        ButtonComponent lod7Btn = Components.button(Text.literal("7²"), b -> canvas.setGridSize(7));
        size(lod7Btn, Sizing.fixed(24), Sizing.fixed(16));
        ButtonComponent lod9Btn = Components.button(Text.literal("9²"), b -> canvas.setGridSize(9));
        size(lod9Btn, Sizing.fixed(24), Sizing.fixed(16));
        ButtonComponent lod13Btn = Components.button(Text.literal("13²"), b -> canvas.setGridSize(13));
        size(lod13Btn, Sizing.fixed(28), Sizing.fixed(16));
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
        latexCard.surface(Surface.flat(0xFF0F172A));
        latexCard.padding(Insets.of(4, 6, 4, 6));
        latexCard.verticalAlignment(VerticalAlignment.CENTER);
        latexCard.margins(Insets.top(4));

        latexPreview = Components.label(Text.literal(
            DeformMathConverter.toInlineLatex(xBox.getText(), yBox.getText(), zBox.getText())
        ));
        latexPreview.color(Color.ofArgb(0xFF93C5FD));

        ButtonComponent copyLatexBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.CLIPBOARD, 18, "deform.copy_latex",
                Text.translatable("gui.deform.latex.copy.tooltip"),
                b -> {
                    String fullLatex = DeformMathConverter.toSystemLatex(xBox.getText(), yBox.getText(), zBox.getText());
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc != null && mc.keyboard != null) {
                        mc.keyboard.setClipboard(fullLatex);
                    }
                    showStatus(Text.translatable("gui.deform.latex.copied_toast").getString(), 0x55FF55);
                });

        latexCard.child(w(latexPreview));
        FlowLayout lSp = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        latexCard.child(lSp);
        latexCard.child(w(copyLatexBtn));
        root.child(latexCard);

        // 문법 검증 상태
        syntaxStatusLabel = Components.label(Text.translatable("gui.deform.syntax.valid"));
        syntaxStatusLabel.color(Color.ofRgb(0x55FF55));
        syntaxStatusLabel.margins(Insets.of(2, 4, 2, 2));
        root.child(w(syntaxStatusLabel));

        // 사용자 커스텀 프리셋 툴바 (창작 자유도를 위해 기본 프리셋 제거, 사용자 프리셋만 관리)
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.margins(Insets.top(4));
        presetBar.gap(4);

        LabelComponent presetLbl = Components.label(Text.translatable("gui.deform.presets"));
        presetLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(presetLbl));

        TextBoxComponent presetNameInput = Components.textBox(Sizing.fixed(90), Text.translatable("gui.deform.presets.default_name").getString());
        size(presetNameInput, Sizing.fixed(90), Sizing.fixed(18));
        presetBar.child(w(presetNameInput));

        FlowLayout userPresetChips = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        userPresetChips.gap(3);

        Runnable refreshPresets = new Runnable() {
            @Override
            public void run() {
                userPresetChips.clearChildren();
                var list = DeformPresetStore.getPresets();
                if (list.isEmpty()) {
                    LabelComponent emptyLbl = Components.label(Text.translatable("gui.deform.presets.empty"));
                    emptyLbl.color(Color.ofArgb(0xFF64748B));
                    userPresetChips.child(w(emptyLbl));
                } else {
                    for (var p : list) {
                        FlowLayout chip = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(18));
                        chip.gap(1);
                        ButtonComponent loadB = Components.button(Text.literal(p.name()), b -> {
                            setPreset(p.xExpr(), p.yExpr(), p.zExpr());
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
                    showStatus(Text.translatable("gui.deform.presets.saved_toast", name).getString(), 0x55FF55);
                    presetNameInput.setText("");
                    refreshPresets.run();
                });
        presetBar.child(w(savePresetBtn));

        presetBar.child(w(userPresetChips));
        refreshPresets.run();

        root.child(presetBar);

        // 하단 제어 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent applyBtn = BPViewBuilder.squareSemanticBtn(
                GuiIconResources.CHECK, 22, "deform.apply",
                Text.translatable("gui.deform.apply"),
                0xFF1E3A2F, 0xFF2B5443, 0xFF34D399,
                b -> {
                    applyDeform();
                    playClickSound();
                });
        footer.child(w(applyBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.CLOSE, 22, "deform.close",
                Text.translatable("gui.deform.close"),
                b -> {
                    if (onClose != null) onClose.run();
                });
        footer.child(w(closeBottomBtn));

        root.child(footer);

        AdaptiveContainer.scrollMiddle(root);
        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void setPreset(String xExpr, String yExpr, String zExpr) {
        if (xBox != null) xBox.text(xExpr);
        if (yBox != null) yBox.text(yExpr);
        if (zBox != null) zBox.text(zExpr);
        validateFormulas();
        showStatus(Text.translatable("gui.deform.presets.loaded_toast", xExpr).getString(), 0x55FF55);
        playClickSound();
    }

    private void validateFormulas() {
        if (syntaxStatusLabel == null) return;
        String x = xBox != null ? xBox.getText().trim() : "";
        String y = yBox != null ? yBox.getText().trim() : "";
        String z = zBox != null ? zBox.getText().trim() : "";

        DeformFormulaValidator.Result result = DeformFormulaValidator.validate(x, y, z);
        if (!result.isValid()) {
            syntaxStatusLabel.text(Text.translatable(result.messageKey()));
            syntaxStatusLabel.color(Color.ofRgb(result.status() == DeformFormulaValidator.Status.EMPTY ? 0xF5A623 : 0xFF5555));
            return;
        }

        syntaxStatusLabel.text(Text.translatable(result.messageKey()));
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

    private boolean hasBalancedParentheses(String expr) {
        return DeformFormulaValidator.hasBalancedParentheses(expr);
    }

    private void applyDeform() {
        String x = xBox != null ? xBox.getText().trim() : "x";
        String y = yBox != null ? yBox.getText().trim() : "y";
        String z = zBox != null ? zBox.getText().trim() : "z";

        String combinedExpr = x + ";" + y + ";" + z;
        EditCommandHelper.sendDeformCommand(combinedExpr);
        showStatus(GuiText.tr("gui.deform_studio.sent", combinedExpr).getString(), 0x55FF55);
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
