package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 🏷 NBT & BlockState 심층 인스펙터 & 편집기 모달 (BuildPaliNbtEditorModal)
 *
 * <p>타일 엔티티, 커맨드 블록, 커스텀 아이템의 복합 NBT Compound 데이터를
 * 대형 2열 창에서 실시간 구문 검증(StringNbtReader), 프리티파이, 빠른 템플릿 태그 주입 및
 * 안전한 적용을 수행하는 인스크린 전문 에디터입니다.</p>
 */
public final class BuildPaliNbtEditorModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final String initialNbt;
    private final Consumer<String> onApply;
    private final Runnable onClose;

    private FlowLayout overlay;
    private TextAreaComponent nbtTextArea;
    private LabelComponent statusLabel;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliNbtEditorModal(
            BuildPaliOwoMainScreen mainScreen,
            String initialNbt,
            Consumer<String> onApply,
            Runnable onClose
    ) {
        this.mainScreen = mainScreen;
        this.initialNbt = (initialNbt == null || initialNbt.isBlank()) ? "{}" : initialNbt.trim();
        this.onApply = onApply;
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

        // 적응형 다이얼로그 카드 (720~920px 너비, 460~640px 높이)
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 720, 920);
        int innerW = Math.max(120, cardW - 24);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(12));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
                    && (modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
                applyCurrentNbt();
                return true;
            }
            return false;
        });

        // 1. 헤더 (아이콘 + 타이틀 + ✖ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);

        var titleLbl = Components.label(Text.literal("🏷 " + Text.translatable("gui.nbt_editor.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        // what the buttons leave (a percentage guessed from an 80px button pushed ✖ out with a longer label)
        titleLbl.sizing(Sizing.expand(100), Sizing.content());
        header.child(w(titleLbl));

        var formatBtn = Components.button(Text.literal("✨ " + Text.translatable("gui.nbt_editor.prettify").getString()), b -> prettifyNbt());
        size(formatBtn, Sizing.content(), Sizing.fixed(20));
        formatBtn.renderer(EditorStyle.button());
        header.child(w(formatBtn));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        closeBtn.renderer(EditorStyle.button());
        UIButtonStyler.markCustomRenderer(closeBtn);
        header.child(w(closeBtn));
        card.child(header);

        // 2. 2열 바디 (좌측: 퀵 템플릿 & 태그 분석, 우측: 대형 SNBT 에디터)
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(8);

        // ── 좌측 패널 (220px 너비) ──
        // 40% of the body (a fixed 220 left the editor a sliver on a small screen)
        FlowLayout leftCol = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        leftCol.surface(Surface.flat(0xFF1B1B22));
        leftCol.padding(Insets.of(8));
        leftCol.gap(6);

        var tmplHeader = Components.label(Text.literal("⚡ " + Text.translatable("gui.nbt_editor.quick_templates").getString()));
        tmplHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        leftCol.child(w(tmplHeader));

        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.custom_name").getString(), "display:{Name:'\"Custom Name\"'}");
        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.glowing_lore").getString(), "display:{Lore:['\"First line\"','\"Second line\"']}");
        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.unbreakable").getString(), "Unbreakable:1b");
        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.custom_model_data").getString(), "CustomModelData:1001");
        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.command_block").getString(), "Command:\"say Hello BuildPali!\",TrackOutput:1b");
        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.chest_lock").getString(), "Lock:\"SecretPassphrase\"");
        addTemplateButton(leftCol, Text.translatable("gui.nbt_editor.template.clear_empty").getString(), "{}");

        // scrolls: the templates are taller than the body on a small screen
        body.child(Containers.verticalScroll(Sizing.fill(40), Sizing.fill(100), leftCol));

        // ── 우측 패널 (대형 텍스트 에디터) ──
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(), Sizing.fill(100));
        rightCol.surface(Surface.flat(0xFF141418));
        rightCol.padding(Insets.of(6));
        rightCol.gap(6);

        nbtTextArea = Components.textArea(Sizing.fill(100), Sizing.expand(), initialNbt);
        nbtTextArea.onChanged().subscribe(text -> validateNbt(text));
        rightCol.child(w(nbtTextArea));

        // 실시간 구문 검증 라벨
        statusLabel = Components.label(Text.translatable("gui.nbt_editor.status.checking"));
        statusLabel.color(Color.ofArgb(0xFF10B981));
        statusLabel.sizing(Sizing.fill(100), Sizing.content());
        rightCol.child(w(statusLabel));

        body.child(rightCol);
        card.child(body);

        // 3. 하단 액션 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.gap(8);

        // 3. 하단 액션 바 (취소 / 적용) - 40:60 가중치 비례 동적 Sizing.fill 변수 산출
        int cancelFill = AdaptiveContainer.fillWeightedPercent(innerW, 0.40, 8);
        int applyFill = AdaptiveContainer.fillWeightedPercent(innerW, 0.60, 8);

        var cancelBtn = Components.button(Text.literal(Text.translatable("gui.modal.cancel").getString()), b -> closeModal());
        size(cancelBtn, Sizing.fill(cancelFill), Sizing.fixed(22));
        cancelBtn.renderer(EditorStyle.button());
        footer.child(w(cancelBtn));

        var applyBtn = Components.button(Text.literal("💾 " + Text.translatable("gui.modal.apply").getString() + " (Ctrl+Enter)"), b -> applyCurrentNbt());
        size(applyBtn, Sizing.fill(applyFill), Sizing.fixed(22));
        applyBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF2563EB,
                0xFF3B82F6,
                0xFF1D4ED8
        ));
        UIButtonStyler.markCustomRenderer(applyBtn);
        footer.child(w(applyBtn));

        card.child(footer);
        overlay.child(card);

        validateNbt(initialNbt);
        return overlay;
    }

    private void applyCurrentNbt() {
        if (nbtTextArea == null) return;
        String currentText = nbtTextArea.getText();
        try {
            StringNbtReader.parse(currentText);
            playClickSound();
            if (onApply != null) {
                onApply.accept(currentText);
            }
            EditorState.get().showToast(Text.translatable("gui.nbt_editor.applied").getString(), false);
            closeModal();
        } catch (Exception e) {
            playClickSound();
            if (statusLabel != null) {
                statusLabel.text(Text.literal("❌ " + Text.translatable("gui.nbt_editor.status.cannot_apply", e.getMessage()).getString()));
                statusLabel.color(Color.ofArgb(0xFFEF4444));
            }
        }
    }

    private void addTemplateButton(FlowLayout parent, String label, String snippet) {
        var btn = Components.button(Text.literal("+ " + label), b -> {
            playClickSound();
            insertSnippet(snippet);
        });
        size(btn, Sizing.fill(100), Sizing.fixed(18));
        btn.renderer(EditorStyle.button());
        tooltip(btn, Text.literal(snippet));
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

        if (cur.isEmpty() || cur.equals("{}")) {
            nbtTextArea.setText("{" + snippet + "}");
        } else if (cur.startsWith("{") && cur.endsWith("}")) {
            String inner = cur.substring(1, cur.length() - 1).trim();
            if (inner.isEmpty()) {
                nbtTextArea.setText("{" + snippet + "}");
            } else {
                nbtTextArea.setText("{" + inner + ", " + snippet + "}");
            }
        } else {
            nbtTextArea.setText(cur + " " + snippet);
        }
        prettifyNbt();
    }

    private void validateNbt(String text) {
        if (statusLabel == null) return;
        if (text == null || text.isBlank()) {
            statusLabel.text(Text.literal("⚠️ " + Text.translatable("gui.nbt_editor.status.empty_warn").getString()));
            statusLabel.color(Color.ofArgb(0xFFF59E0B));
            return;
        }

        try {
            NbtCompound parsed = StringNbtReader.parse(text);
            int keyCount = parsed.getKeys().size();
            statusLabel.text(Text.literal("✅ " + GuiText.tr("gui.nbt_editor.status.valid_count", keyCount).getString()));
            statusLabel.color(Color.ofArgb(0xFF10B981));
        } catch (Exception e) {
            String msg = e.getMessage();
            if (msg != null && msg.length() > 60) msg = msg.substring(0, 60) + "...";
            statusLabel.text(Text.literal("❌ " + Text.translatable("gui.nbt_editor.status.syntax_error", msg).getString()));
            statusLabel.color(Color.ofArgb(0xFFEF4444));
        }
    }

    private void prettifyNbt() {
        if (nbtTextArea == null) return;
        try {
            NbtCompound parsed = StringNbtReader.parse(nbtTextArea.getText());
            String formatted = NbtHelper.toPrettyPrintedText(parsed).getString();
            nbtTextArea.setText(formatted);
            validateNbt(formatted);
        } catch (Exception ignored) {}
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
