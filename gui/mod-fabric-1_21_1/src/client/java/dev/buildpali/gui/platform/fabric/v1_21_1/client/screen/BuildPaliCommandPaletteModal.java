package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.component.LabelComponent;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BPUI;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import org.lwjgl.glfw.GLFW;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * BuildPali 유니버셜 커맨드 팔레트 모달 (BuildPaliCommandPaletteModal)
 * VS Code / Spotlight 스타일로 상단 검색창 및 Ctrl+P 단축키와 연동되어
 * 패널 점프, 도구 활성화, 마인크래프트 명령어 즉시 실행을 완벽하게 처리한다.
 */
public final class BuildPaliCommandPaletteModal {

    private static final int TOOLBAR_HEIGHT = 28;
    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;
    private FlowLayout overlay;
    private boolean ignoreFirstBackdropClick;
    private String query;
    private TextBoxComponent queryBox;

    public BuildPaliCommandPaletteModal(BuildPaliOwoMainScreen mainScreen, String initialQuery, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        this.query = initialQuery == null ? "" : initialQuery;
    }

    public FlowLayout buildModal() {
        // the whole window, placed at its corner: a fill(100) child of the root flow went below the editor's
        // header and ran off the bottom of the screen
        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(io.wispforest.owo.ui.core.Positioning.absolute(0, 0));
        overlay.surface(Surface.flat(0x77000000)); // 반투명 배경
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.TOP);
        overlay.padding(Insets.of(TOOLBAR_HEIGHT + 10, 0, 0, 0));
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.55, 240, 580);
        int innerW = Math.max(120, cardW - 20); // 좌우 패딩 10px씩 제외

        FlowLayout card = AdaptiveContainer.fluidCard(0.55, 240, 580);
        card.surface(Surface.flat(0xFA1E1E22));
        card.padding(Insets.of(10));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 검색창 행 - 창 크기 및 카드 너비(innerW)에 맞춰 fill 비율 변수를 동적 갱신
        // 고정 요소 너비: icon(~14px) + runBtn(56px) + closeBtn(20px) + 3*gap(18px) = 108px
        int fixedElementsW = 108;
        int queryFillPercent = AdaptiveContainer.fillRemainingPercent(innerW, fixedElementsW, 45, 80);

        FlowLayout inputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        inputRow.verticalAlignment(VerticalAlignment.CENTER);
        inputRow.gap(6);

        var icon = Components.label(Text.literal("🔍"));
        icon.color(Color.ofArgb(0xFF4A9EFF));
        inputRow.child(w(icon));

        queryBox = Components.textBox(Sizing.fill(queryFillPercent), this.query);
        size(queryBox, Sizing.fill(queryFillPercent), Sizing.fixed(20));
        queryBox.onChanged().subscribe(value -> this.query = value == null ? "" : value.trim());
        ((Component) (Object) queryBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                runQuery();
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            return false;
        });
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                runQuery();
                return true;
            } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            return false;
        });
        inputRow.child(w(queryBox));

        var runBtn = Components.button(Text.translatable("gui.palette.run_btn"), b -> runQuery());
        size(runBtn, Sizing.fixed(56), Sizing.fixed(20));
        runBtn.renderer(ButtonComponent.Renderer.flat(0xFF2E7D32, 0xFF388E3C, 0xFF1B5E20));
        inputRow.child(w(runBtn));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF2A2A2D, 0xFF3A3A3C, 0xFF141416));
        inputRow.child(w(closeBtn));

        card.child(inputRow);
        card.child(BPUI.separator(0xFF333338));

        // 2. 접두사 모드 안내 행 — 줄바꿈 흐름: 네 안내("> Run Command" … "# Schematic", 약 330px)가 좁은 카드에서
        //     한 줄을 넘쳐 잘렸다. 넘치면 다음 줄로 내려간다.
        FlowLayout modeRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        modeRow.gap(6);
        modeRow.child(modeChip(">", Text.translatable("gui.palette.mode.command").getString(), 0xFF4CAF50));
        modeRow.child(modeChip("@", Text.translatable("gui.palette.mode.panel").getString(), 0xFF4A9EFF));
        modeRow.child(modeChip(":", Text.translatable("gui.palette.mode.coords").getString(), 0xFFFFD700));
        modeRow.child(modeChip("#", Text.translatable("gui.palette.mode.schematic").getString(), 0xFFFF9800));
        card.child(modeRow);

        card.child(BPUI.separator(0xFF333338));

        // 3-4. 퀵 네비게이터 버튼 — 4열이 기본이지만, 가장 긴 이름("3D Shape Generator" 약 100px)이 버튼에 들어가지
        //     않으면 2열, 1열로 줄인다. 버튼 글자는 가운데 정렬이라 넘치면 양끝이 잘렸다(작은 화면에서 4열 = 56~88px).
        String[][] actions = {
            {"jump:ai", "gui.palette.action.ai"}, {"jump:terrain", "gui.palette.action.terrain"},
            {"jump:io", "gui.palette.action.io"}, {"jump:shape", "gui.palette.action.shape"},
            {"jump:brush", "gui.palette.action.brush"}, {"jump:nbt", "gui.palette.action.nbt"},
            {"jump:settings", "gui.palette.action.settings"}, {"tool:sculpt", "gui.palette.action.sculpt"}};
        int cols = quickActionColumns(innerW, actions);
        int btnFillPercent = AdaptiveContainer.fillColumnsPercent(innerW, cols, 4);
        FlowLayout row = null;
        for (int i = 0; i < actions.length; i++) {
            if (i % cols == 0) {
                row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
                row.gap(4);
                card.child(row);
            }
            row.child(w(quickAction(actions[i][0], Text.translatable(actions[i][1]).getString(), btnFillPercent)));
        }

        overlay.child(card);
        return overlay;
    }

    /** 4, 2 or 1: the most columns in which every quick-action name fits its button (text plus 10px of padding). */
    static int quickActionColumns(int innerW, String[][] actions) {
        var font = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        int longest = 0;
        for (String[] a : actions) longest = Math.max(longest, font.getWidth(Text.translatable(a[1])) + 10);
        int cols = 4;
        while (cols > 1 && (innerW - (cols - 1) * 4) / cols < longest) cols /= 2;
        return cols;
    }

    private LabelComponent modeChip(String prefix, String label, int color) {
        var chip = Components.label(
            Text.literal(prefix + " " + label));
        chip.color(Color.ofArgb(color));
        return chip;
    }

    private ButtonComponent quickAction(String actionCommand, String label, int fillPercent) {
        var btn = Components.button(Text.literal(label), b -> {
            this.query = actionCommand;
            runQuery();
        });
        size(btn, Sizing.fill(fillPercent), Sizing.fixed(20));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF242428, 0xFF35353A, 0xFF18181A));
        btn.textShadow(false);
        return btn;
    }

    public void runQuery() {
        if (mainScreen == null) {
            closeModal();
            return;
        }
        String input = this.query == null ? "" : this.query.trim();
        if (!input.isEmpty()) PaletteHistoryStore.push(input);
        closeModal();
        if (input.isEmpty()) {
            mainScreen.openChatWithPrefill("/bp ");
            return;
        }
        CommandCenterRouter.run(mainScreen, CommandCenterRouter.route(input));
    }

    public void closeModal() {
        if (overlay != null && overlay.parent() != null) {
            overlay.parent().removeChild(overlay);
        }
        if (onClose != null) {
            onClose.run();
        }
    }
}
