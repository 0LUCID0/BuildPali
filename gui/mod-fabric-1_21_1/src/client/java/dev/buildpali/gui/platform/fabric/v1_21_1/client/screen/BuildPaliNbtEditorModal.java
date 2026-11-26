package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import org.lwjgl.glfw.GLFW;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextAreaComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.util.Identifier;

/**
 *  NBT & BlockState 심층 인스펙터 & 편집기 모달 (BuildPaliNbtEditorModal)
 */
public final class BuildPaliNbtEditorModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final String initialNbt;
    private final String targetLabel;
    private final Predicate<String> onApply;
    private final Runnable onClose;

    private FlowLayout overlay;
    private TextAreaComponent nbtTextArea;
    private LabelComponent statusLabel;

    public BuildPaliNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            String initialNbt,
            Consumer<String> onApply,
            Runnable onClose
    ) {
        this(mainScreen, initialNbt, null, s -> {
            if (onApply != null) onApply.accept(s);
            return true;
        }, onClose);
    }

    public BuildPaliNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            String initialNbt,
            String targetLabel,
            Predicate<String> onApply,
            Runnable onClose
    ) {
        this.mainScreen = mainScreen;
        this.initialNbt = (initialNbt == null || initialNbt.isBlank()) ? "{}" : initialNbt.trim();
        this.targetLabel = (targetLabel == null || targetLabel.isBlank()) ? null : targetLabel.trim();
        this.onApply = onApply;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(this::closeModal);

        // 적응형 다이얼로그 카드 (720~920px 너비, 460~640px 높이)
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640);
        ModalChrome.styleCard(card);
        ModalChrome.bindEscape(card, this::closeModal);

        // 1. 헤더
        var formatBtn = BPViewBuilder.squareIconBtn(GuiIconResources.FORMAT_CODE, ModalChrome.CLOSE_SIZE, "nbt.prettify",
                Text.translatable("gui.nbt_editor.prettify"), b -> {
            playClickSound();
            prettifyNbt();
        });
        LabelComponent targetLbl = targetLabel != null ? Components.label(Text.literal(targetLabel)) : null;
        card.child(ModalChrome.headerBlock(
                Text.translatable("gui.nbt_editor.title"),
                targetLbl,
                "nbt.close",
                this::closeModal,
                w(formatBtn)
        ));

        // 2. 2열 바디 (좌측: 퀵 템플릿, 우측: 대형 SNBT 에디터)
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(8);

        // ── 좌측 패널 ──
        FlowLayout leftCol = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        leftCol.surface(EditorStyle.modalSectionSurface());
        leftCol.padding(Insets.of(8));
        leftCol.gap(6);

        var tmplHeader = Components.label(Text.translatable("gui.nbt_editor.quick_templates"));
        tmplHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        tmplHeader.horizontalSizing(Sizing.fill(100));
        leftCol.child(w(tmplHeader));

        FlowLayout tmplGrid = BPViewBuilder.iconGrid(2);
        addTemplateButton(tmplGrid, GuiIconResources.TAG, "nbt.tpl.custom_name", Text.translatable("gui.nbt_editor.template.custom_name").getString(), "CustomName:'\"Custom Name\"'", false);
        addTemplateButton(tmplGrid, GuiIconResources.TEXT, "nbt.tpl.glowing_lore", Text.translatable("gui.nbt_editor.template.glowing_lore").getString(), "Glowing:1b", false);
        addTemplateButton(tmplGrid, GuiIconResources.STAR, "nbt.tpl.unbreakable", Text.translatable("gui.nbt_editor.template.unbreakable").getString(), "Invulnerable:1b", false);
        addTemplateButton(tmplGrid, GuiIconResources.CODE, "nbt.tpl.custom_model_data", Text.translatable("gui.nbt_editor.template.custom_model_data").getString(), "NoAI:1b", false);
        addTemplateButton(tmplGrid, GuiIconResources.COMMAND, "nbt.tpl.command_block", Text.translatable("gui.nbt_editor.template.command_block").getString(), "Command:\"say Hello BuildPali!\",TrackOutput:1b", false);
        addTemplateButton(tmplGrid, GuiIconResources.LOCK, "nbt.tpl.chest_lock", Text.translatable("gui.nbt_editor.template.chest_lock").getString(), "Lock:\"SecretPassphrase\"", false);
        addTemplateButton(tmplGrid, GuiIconResources.CLEAR, "nbt.tpl.clear_empty", Text.translatable("gui.nbt_editor.template.clear_empty").getString(), "{}", true);
        leftCol.child(tmplGrid);

        body.child(Containers.verticalScroll(Sizing.fill(26), Sizing.fill(100), leftCol));

        // ── 우측 패널 (대형 텍스트 에디터) ──
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(), Sizing.fill(100));
        rightCol.surface(EditorStyle.modalInsetSurface());
        rightCol.padding(Insets.of(6));
        rightCol.gap(6);

        nbtTextArea = Components.textArea(Sizing.fill(100), Sizing.expand(), initialNbt);
        nbtTextArea.onChanged().subscribe(text -> validateNbt(text));
        ((Component) (Object) nbtTextArea).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                    && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
                applyCurrentNbt();
                return true;
            }
            return false;
        });
        rightCol.child(w(nbtTextArea));

        // 실시간 구문 검증 라벨
        statusLabel = Components.label(Text.translatable("gui.nbt_editor.status.checking"));
        statusLabel.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
        statusLabel.sizing(Sizing.fill(100), Sizing.content());
        rightCol.child(w(statusLabel));

        body.child(rightCol);
        card.child(body);

        // 3. 하단 액션 버튼
        FlowLayout footer = ModalChrome.footer();

        ButtonComponent cancelBtn = ModalChrome.neutralButton(
                Text.translatable("gui.modal.cancel"), "nbt.cancel", b -> closeModal());
        footer.child(w(cancelBtn));

        ButtonComponent applyBtn = ModalChrome.primaryButton(
                Text.translatable("gui.modal.apply"), "nbt.apply", b -> applyCurrentNbt());
        tooltip(applyBtn, Text.literal(Text.translatable("gui.modal.apply").getString() + " (Ctrl+Enter)"));
        footer.child(w(applyBtn));

        card.child(footer);
        overlay.child(card);

        validateNbt(initialNbt);
        UIButtonStyler.apply(overlay);
        MinecraftClient.getInstance().execute(() -> {
            var fh = overlay.focusHandler();
            if (fh != null) fh.focus((Component) (Object) nbtTextArea, Component.FocusSource.MOUSE_CLICK);
        });
        return overlay;
    }

    private void applyCurrentNbt() {
        if (nbtTextArea == null) return;
        String currentText = nbtTextArea.getText();
        try {
            StringNbtReader.parse(currentText);
            boolean ok = onApply == null || onApply.test(currentText);
            if (!ok) {
                playClickSound();
                if (statusLabel != null) {
                    statusLabel.text(Text.translatable("gui.nbt_editor.status.cannot_apply",
                            Text.translatable("gui.toast.pattern_too_long").getString()));
                    statusLabel.color(Color.ofArgb(EditorStyle.semanticDangerText()));
                }
                return;
            }
            EditorState.get().showToast(Text.translatable("gui.nbt_editor.applied").getString(), false);
            closeModal();
        } catch (Exception e) {
            playClickSound();
            if (statusLabel != null) {
                String msg = e.getMessage();
                if (msg != null && msg.length() > 80) msg = msg.substring(0, 80) + "...";
                statusLabel.text(Text.translatable("gui.nbt_editor.status.cannot_apply", msg));
                statusLabel.color(Color.ofArgb(EditorStyle.semanticDangerText()));
            }
        }
    }

    private void addTemplateButton(FlowLayout parent, Identifier icon, String id,
                                   String label, String snippet, boolean danger) {
        Text tip = Text.literal(label + "\n" + snippet);
        var btn = danger
                ? BPViewBuilder.squareDangerBtn(icon, 22, id, tip, b -> { playClickSound(); insertSnippet(snippet); })
                : BPViewBuilder.squareIconBtn(icon, 22, id, tip, b -> { playClickSound(); insertSnippet(snippet); });
        parent.child(w(btn));
    }

    private void insertSnippet(String snippet) {
        if (nbtTextArea == null) return;
        String cur = nbtTextArea.getText().trim();
        if (snippet.equals("{}")) {
            nbtTextArea.setText("{}");
            validateNbt("{}");
            return;
        }

        try {
            NbtCompound base = cur.isEmpty() ? new NbtCompound() : StringNbtReader.parse(cur);
            NbtCompound addition = StringNbtReader.parse("{" + snippet + "}");
            base.copyFrom(addition);
            String formatted = NbtHelper.toPrettyPrintedText(base).getString();
            nbtTextArea.setText(formatted);
            validateNbt(formatted);
            return;
        } catch (Exception ignored) {}

        if (cur.isEmpty() || cur.equals("{}")) {
            nbtTextArea.setText("{" + snippet + "}");
        } else if (cur.startsWith("{") && cur.endsWith("}")) {
            String inner = cur.substring(1, cur.length() - 1).trim();
            nbtTextArea.setText(inner.isEmpty() ? "{" + snippet + "}" : "{" + inner + ", " + snippet + "}");
        } else {
            nbtTextArea.setText(cur + " " + snippet);
        }
        prettifyNbt();
    }

    private void validateNbt(String text) {
        if (statusLabel == null) return;
        if (text == null || text.isBlank()) {
            statusLabel.text(Text.translatable("gui.nbt_editor.status.empty_warn"));
            statusLabel.color(Color.ofArgb(EditorStyle.semanticWarningText()));
            return;
        }

        try {
            NbtCompound parsed = StringNbtReader.parse(text);
            int keyCount = parsed.getKeys().size();
            statusLabel.text(GuiText.tr("gui.nbt_editor.status.valid_count", keyCount));
            statusLabel.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
        } catch (Exception e) {
            String msg = e.getMessage();
            if (msg != null && msg.length() > 60) msg = msg.substring(0, 60) + "...";
            statusLabel.text(Text.translatable("gui.nbt_editor.status.syntax_error", msg));
            statusLabel.color(Color.ofArgb(EditorStyle.semanticDangerText()));
        }
    }

    private void prettifyNbt() {
        if (nbtTextArea == null) return;
        try {
            NbtCompound parsed = StringNbtReader.parse(nbtTextArea.getText());
            String formatted = NbtHelper.toPrettyPrintedText(parsed).getString();
            nbtTextArea.setText(formatted);
            validateNbt(formatted);
        } catch (Exception e) {
            validateNbt(nbtTextArea.getText());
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
