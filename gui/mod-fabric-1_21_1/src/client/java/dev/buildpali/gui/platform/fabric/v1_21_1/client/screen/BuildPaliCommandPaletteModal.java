package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import io.wispforest.owo.ui.component.LabelComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
        overlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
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

        FlowLayout card = AdaptiveContainer.fluidCard(cardW);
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

        // 2. 접두사 모드 안내 행
        FlowLayout modeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modeRow.gap(6);
        modeRow.child(modeChip(">", Text.translatable("gui.palette.mode.command").getString(), 0xFF4CAF50));
        modeRow.child(modeChip("@", Text.translatable("gui.palette.mode.panel").getString(), 0xFF4A9EFF));
        modeRow.child(modeChip(":", Text.translatable("gui.palette.mode.coords").getString(), 0xFFFFD700));
        modeRow.child(modeChip("#", Text.translatable("gui.palette.mode.schematic").getString(), 0xFFFF9800));
        card.child(modeRow);

        card.child(BPUI.separator(0xFF333338));

        // 3. 퀵 네비게이터 액션 행 (4개 버튼과 3개 갭 12px 고려한 fill 비율 변수 동적 갱신)
        int btnFillPercent = AdaptiveContainer.fillColumnsPercent(innerW, 4, 4);

        FlowLayout panelRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        panelRow.gap(4);
        panelRow.child(w(quickAction("jump:ai", Text.translatable("gui.palette.action.ai").getString(), btnFillPercent)));
        panelRow.child(w(quickAction("jump:terrain", Text.translatable("gui.palette.action.terrain").getString(), btnFillPercent)));
        panelRow.child(w(quickAction("jump:io", Text.translatable("gui.palette.action.io").getString(), btnFillPercent)));
        panelRow.child(w(quickAction("jump:shape", Text.translatable("gui.palette.action.shape").getString(), btnFillPercent)));
        card.child(panelRow);

        // 4. 퀵 네비게이터 액션 행 2 (도구 및 기타)
        FlowLayout toolRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        toolRow.gap(4);
        toolRow.child(w(quickAction("jump:brush", Text.translatable("gui.palette.action.brush").getString(), btnFillPercent)));
        toolRow.child(w(quickAction("jump:nbt", Text.translatable("gui.palette.action.nbt").getString(), btnFillPercent)));
        toolRow.child(w(quickAction("jump:settings", Text.translatable("gui.palette.action.settings").getString(), btnFillPercent)));
        toolRow.child(w(quickAction("tool:sculpt", Text.translatable("gui.palette.action.sculpt").getString(), btnFillPercent)));
        card.child(toolRow);

        overlay.child(card);
        return overlay;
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

        // 0. MRU push (실행 직전 기록)
        if (!input.isEmpty()) PaletteHistoryStore.push(input);

        // 1. 패널 점프 명령어 처리 (jump:xxx)
        if (input.startsWith("jump:")) {
            String target = input.substring(5).trim().toLowerCase();
            // 스키매틱 로드 (jump:io|load:name 형식)
            if (target.startsWith("io|load:")) {
                String name = target.substring(8).trim();
                closeModal();
                mainScreen.sendPaletteCommand("bp schem load " + name);
                return;
            }
            closeModal();
            executeJump(target);
            return;
        }

        // 2. 도구 실행 명령어 처리 (tool:xxx)
        if (input.startsWith("tool:")) {
            String toolName = input.substring(5).trim().toLowerCase();
            closeModal();
            executeTool(toolName);
            return;
        }

        // 3. : 좌표 이동 모드  (:100 64 200)
        if (input.startsWith(":tp ")) {
            String coords = input.substring(4).trim();
            closeModal();
            mainScreen.sendPaletteCommand("tp @s " + coords);
            return;
        }

        // 4. > 명령 실행 모드
        if (input.startsWith(">")) {
            String cmd = input.substring(1).trim();
            closeModal();
            mainScreen.sendPaletteCommand(cmd.startsWith("bp ") ? cmd : "bp " + cmd);
            return;
        }

        // 5. @ 패널 이동 모드
        if (input.startsWith("@")) {
            String panel = input.substring(1).trim();
            closeModal();
            executeJump(panel);
            return;
        }

        // 6. 일반 마인크래프트 / BuildPali 명령어 즉시 전송
        closeModal();
        if (input.isEmpty() || input.equals("bp") || input.equals("bp ")) {
            mainScreen.openChatWithPrefill("/bp ");
        } else if (input.startsWith("/")) {
            mainScreen.sendPaletteCommand(input.substring(1));
        } else if (input.startsWith("bp ")) {
            mainScreen.sendPaletteCommand(input);
        } else {
            mainScreen.sendPaletteCommand("bp " + input);
        }
    }

    private void executeJump(String target) {
        // 패널 라우팅은 BuildPaliSubScreenRouter를 단일 진실 공급원으로 사용한다.
        // 헤더바와 별도 매핑을 두면 별칭/가용성 체크(ModuleAvailabilityRegistry)가 어긋날 수 있으므로 위임만 한다.
        mainScreen.openOwoPanelScreen(target);
    }

    private void executeTool(String toolName) {
        switch (toolName) {
            case "sculpt" -> {
                mainScreen.sendPaletteCommand("bp sculpt");
                EditorState.get().showToast(Text.translatable("gui.palette.modal.sculpt_active").getString(), false);
            }
            case "extrude" -> {
                mainScreen.sendPaletteCommand("bp extrude 1");
                EditorState.get().showToast(Text.translatable("gui.palette.modal.extrude_done").getString(), false);
            }
            case "smooth" -> {
                mainScreen.sendPaletteCommand("bp terrain brush smooth 5 0.5");
                EditorState.get().showToast(Text.translatable("gui.palette.modal.smooth_active").getString(), false);
            }
            case "raise" -> {
                mainScreen.sendPaletteCommand("bp terrain brush raise 5 0.5");
                EditorState.get().showToast(Text.translatable("gui.palette.modal.raise_active").getString(), false);
            }
            case "lower" -> {
                mainScreen.sendPaletteCommand("bp terrain brush lower 5 0.5");
                EditorState.get().showToast(Text.translatable("gui.palette.modal.lower_active").getString(), false);
            }
            default -> {
                mainScreen.sendPaletteCommand("bp tool " + toolName);
                EditorState.get().showToast(Text.translatable("gui.palette.modal.tool_run", toolName).getString(), false);
            }
        }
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
