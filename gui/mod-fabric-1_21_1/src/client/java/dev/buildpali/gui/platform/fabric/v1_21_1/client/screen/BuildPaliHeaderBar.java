package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.CommandCenterRouter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;

import java.util.function.Consumer;
import io.wispforest.owo.ui.component.ButtonComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import io.wispforest.owo.ui.base.BaseComponent;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.util.Identifier;

/**
 * 상단바 UI 관리자 (Header Bar Manager)
 * SRP 원칙에 따라 사이드바 토글, 커맨드 팔레트 모달 열기(Ctrl+P), 설정 버튼을 통합 관리한다.
 *
 * <p>중앙 Command Center는 VS Code처럼 클릭 시 커맨드 팔레트 모달을 여는 단일 진입점이다.
 * 인라인 텍스트박스와 별도 모달을 이중으로 두지 않는다.</p>
 */
public class BuildPaliHeaderBar {

    private static final int TOOLBAR_H = 28;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout container;

    public BuildPaliHeaderBar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout getContainer() {
        return this.container;
    }

    public FlowLayout createHeaderBar() {
        container = Containers.horizontalFlow(Sizing.fill(), Sizing.fixed(TOOLBAR_H));
        container.padding(Insets.of(4, 4, 2, 2));
        container.surface((context, component) -> {
            int bg = EditorStyle.get(EditorStyle.Token.TOOLBAR_BG);
            int x = component.x();
            int y = component.y();
            int w = component.width();
            int h = component.height();
            context.fill(x, y, x + w, y + h, bg);
            if (mainScreen != null && mainScreen.getActivePanelZone() == PanelZone.HEADER_BAR) {
                int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
                context.fill(x, y + h - 1, x + w, y + h, accent);
            } else {
                int border = EditorStyle.get(EditorStyle.Token.BORDER);
                context.fill(x, y + h - 1, x + w, y + h, border);
            }
        });
        container.verticalAlignment(VerticalAlignment.CENTER);

        buildContent();
        return container;
    }

    public void rebuild() {
        if (container != null) {
            container.clearChildren();
            buildContent();
        }
    }

    private void buildContent() {
        container.horizontalAlignment(HorizontalAlignment.LEFT);
        container.verticalAlignment(VerticalAlignment.CENTER);
        container.gap(4);

        // 1. 좌측 영역: 사이드바 접기 + 전역 실행 취소/다시 실행 + 서브모듈 인디케이터 3종 + 브릿지 점
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.fixed(122), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.horizontalAlignment(HorizontalAlignment.LEFT);
        leftGroup.gap(4);
        // « shuts the left side, » opens it: from what shows now (the user's choice or the layout's)
        leftGroup.child(sideBtn(() -> leftShown() ? GuiIconResources.CHEVRONS_LEFT : GuiIconResources.CHEVRONS_RIGHT,
                "header.toggle_left", Text.translatable("gui.header.toggle_left_sidebar"),
                b -> { if (mainScreen != null) MainScreenSidebarLayoutController.toggleLeftShown(mainScreen); }));

        // Global History actions: Undo / Redo always accessible at top-left regardless of panel mode
        FlowLayout historyGroup = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        historyGroup.verticalAlignment(VerticalAlignment.CENTER);
        historyGroup.gap(2);
        historyGroup.child(actionIconBtn(GuiIconResources.UNDO,
                Text.translatable("gui.panel.actions.undo.tip"),
                b -> ClipboardCommandHelper.sendUndoCommand()).id("header.undo"));
        historyGroup.child(actionIconBtn(GuiIconResources.REDO,
                Text.translatable("gui.panel.actions.redo.tip"),
                b -> ClipboardCommandHelper.sendRedoCommand()).id("header.redo"));
        leftGroup.child(historyGroup);

        // Optional sub-module icons in the modules' order (api → core → gui → terrain → 3dio → ai) + bridge status dot
        FlowLayout moduleGroup = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        moduleGroup.verticalAlignment(VerticalAlignment.CENTER);
        moduleGroup.gap(2);

        moduleGroup.child(moduleIcon("terrain", "gui.header.mod.terrain", "buildpali-terrain"));
        moduleGroup.child(moduleIcon("3dio", "gui.header.mod.3dio", "buildpali-3dio"));
        moduleGroup.child(moduleIcon("ai", "gui.header.mod.ai", "buildpali-ai"));

        // Bridge connection status indicator (integer-grid 6x6 pixel dot)
        boolean bridgeOn = isBridgeConnected();
        var dot = new BaseComponent() {
            { sizing(Sizing.fixed(6), Sizing.fixed(6)); }
            @Override
            public void draw(OwoUIDrawContext ctx, int mx, int my, float pt, float d) {
                int col = bridgeOn ? EditorFixedColors.Semantic.SUCCESS_HOVER : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
                ctx.fill(this.x + 1, this.y + 1, this.x + 5, this.y + 5, col);
            }
        };
        tooltip(dot, Text.translatable(bridgeOn ? "gui.header.bridge.on" : "gui.header.bridge.off"));
        moduleGroup.child(dot);

        leftGroup.child(moduleGroup);
        container.child(leftGroup);

        // 2. 중앙 영역: VS Code 스타일 Command Center (클릭 시 커맨드 팔레트 모달 열기)
        FlowLayout center = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        center.verticalAlignment(VerticalAlignment.CENTER);
        center.horizontalAlignment(HorizontalAlignment.CENTER);

        // at most 280 wide, clamped inside center group on narrow screens so the right shortcut never clips
        FlowLayout commandCenterPill = Containers.horizontalFlow(Sizing.fixed(280), Sizing.fixed(20));
        AdaptiveContainer.track(commandCenterPill, () ->
            commandCenterPill.sizing(Sizing.fixed(Math.max(100, Math.min(280,
                MinecraftClient.getInstance().getWindow().getScaledWidth() - 268))),
                Sizing.fixed(20)));
        commandCenterPill.surface((context, component) -> {
            int bg = EditorStyle.get(EditorStyle.Token.PILL_BG);
            int x = component.x();
            int y = component.y();
            int w = component.width();
            int h = component.height();
            context.fill(x, y, x + w, y + h, bg);
            boolean active = (mainScreen != null && mainScreen.getActivePanelZone() == PanelZone.HEADER_BAR);
            if (active) {
                EditorStyle.drawFocusOutline(context, x, y, w, h);
            } else {
                int border = EditorStyle.get(EditorStyle.Token.BORDER);
                context.fill(x, y, x + w, y + 1, border);
                context.fill(x, y + h - 1, x + w, y + h, border);
                context.fill(x, y + 1, x + 1, y + h - 1, border);
                context.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
            }
        });
        commandCenterPill.padding(Insets.of(1, 1, 6, 6));
        commandCenterPill.verticalAlignment(VerticalAlignment.CENTER);
        commandCenterPill.gap(4);

        // 돋보기 아이콘
        commandCenterPill.child(UIImageButtonFactory.create(GuiIconResources.SEARCH, 16,
                Text.translatable("gui.header.palette_modal_tooltip").getString(), b -> openCommandPalette()));

        // 안내 라벨
        var hintLabel = Components.label(Text.translatable("gui.header.command_center_label"));
        hintLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        commandCenterPill.child(w(hintLabel));

        // 우측 스페이서
        commandCenterPill.child(w(Containers.horizontalFlow(Sizing.expand(), Sizing.fill())));

        // 단축키 힌트 라벨
        var shortcutHint = Components.label(Text.literal("Ctrl+P"));
        shortcutHint.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        commandCenterPill.child(w(shortcutHint));

        commandCenterPill.mouseDown().subscribe((mouseX, mouseY, button) -> {
            openCommandPalette();
            return true;
        });
        tooltip(commandCenterPill, Text.translatable("gui.header.palette_modal_tooltip"));

        center.child(commandCenterPill);
        container.child(center);

        // 3. 우측 영역: 퀵 액션 도구 3종(모니터, 도움말, 설정) + 우측 접기(») 버튼
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.fixed(122), Sizing.fill());
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.gap(6);

        FlowLayout actionGroup = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        actionGroup.verticalAlignment(VerticalAlignment.CENTER);
        actionGroup.gap(2);

        // 3-1. 작업 모니터
        actionGroup.child(actionIconBtn(GuiIconResources.MONITORING,
                Text.translatable("gui.header.jobs_tooltip"),
                b -> { if (mainScreen != null) mainScreen.modals().openJobMonitorModal(); }));

        // 3-2. 단축키 치트시트 & 가이드
        actionGroup.child(actionIconBtn(GuiIconResources.HELP,
                Text.translatable("gui.header.help_tooltip"),
                b -> { if (mainScreen != null) mainScreen.modals().openKeybindCheatSheetModal(); }));

        // 3-3. 환경설정
        actionGroup.child(actionIconBtn(GuiIconResources.SETTINGS,
                Text.translatable("gui.header.settings_tooltip"),
                b -> { if (mainScreen != null) mainScreen.modals().openSettingsModal(); }));

        rightGroup.child(actionGroup);

        // 3-4. 우측 사이드바 접기/펼치기 버튼
        rightGroup.child(sideBtn(() -> rightShown() ? GuiIconResources.CHEVRONS_RIGHT : GuiIconResources.CHEVRONS_LEFT,
                "header.toggle_right", Text.translatable("gui.header.toggle_right_sidebar"),
                b -> { if (mainScreen != null) MainScreenSidebarLayoutController.toggleRightShown(mainScreen); }));

        container.child(rightGroup);
    }

    public void openCommandPalette() {
        if (mainScreen != null) {
            mainScreen.closeCommandDropdown();
            mainScreen.modals().openCommandPalette();
        }
    }

    public void openCommandPalette(String initialQuery) {
        if (mainScreen != null) {
            mainScreen.closeCommandDropdown();
            String normalized = initialQuery == null ? "" : initialQuery.trim();
            mainScreen.modals().openCommandPalette(normalized);
        }
    }

    public void executeCommand(String rawInput) {
        if (mainScreen == null) return;
        mainScreen.closeCommandDropdown();
        CommandCenterRouter.run(mainScreen, CommandCenterRouter.route(rawInput));
    }

    private boolean leftShown() {
        var s = mainScreen != null ? mainScreen.getActivitySidebarManager() : null;
        return s != null && !s.isLeftDockCollapsed();
    }

    private boolean rightShown() {
        var s = mainScreen != null ? mainScreen.getActivitySidebarManager() : null;
        return s != null && !s.isRightDockCollapsed();
    }

    /** Square icon button whose chevron direction tracks dock visibility without rebuilding. */
    private Component sideBtn(Supplier<Identifier> iconSupplier,
                              String id, Text tipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress);
        int dim = TOOLBAR_H - 8;
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.renderer((context, b, delta) -> {
            int bg = !b.active() ? EditorStyle.get(EditorStyle.Token.BUTTON_DISABLED)
                : (b.isHovered() ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : EditorStyle.get(EditorStyle.Token.BUTTON));
            context.fill(b.getX(), b.getY(), b.getX() + b.getWidth(), b.getY() + b.getHeight(), bg);
            context.drawBorder(b.getX(), b.getY(), b.getWidth(), b.getHeight(),
                b.isFocused() ? EditorFixedColors.Semantic.FOCUS_INDICATOR_BAR : EditorStyle.get(EditorStyle.Token.BORDER));
            GuiIconResources.drawCentered(context, iconSupplier.get(), b.getX(), b.getY(), b.getWidth(), b.getHeight(),
                b.active() ? EditorFixedColors.Semantic.ICON_ACTIVE : EditorFixedColors.Semantic.ICON_DISABLED);
        });
        btn.textShadow(false);
        UIButtonStyler.markCustomRenderer(btn);
        w(btn).id(id);
        tooltip(btn, tipText);
        return w(btn);
    }

    /** Small module icon (16×16) rendered from bundled module textures with version tooltip. */
    private Component moduleIcon(String moduleKey, String langKey, String modId) {
        boolean loaded = isModLoaded(modId);
        String ver = loaded ? getModVersion(modId) : "—";
        MutableText tipText = Text.translatable(langKey)
            .append(Text.literal(" v" + ver));
        if (!loaded) {
            tipText.append(Text.translatable("gui.header.module.not_loaded").styled(s -> s.withColor(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
        }

        // Bundled within buildpali-gui assets: always loads safely even if module mod is absent!
        Identifier icon = Identifier.of(
            "buildpali", "textures/gui/modules/" + moduleKey + (loaded ? ".png" : "_gray.png"));

        var btn = Components.button(Text.empty(), b -> {});
        int sz = 16;
        size(btn, Sizing.fixed(sz), Sizing.fixed(sz));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            if (button.isHovered()) {
                context.fill(x, y, x + sz, y + sz, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
            }
            context.drawTexture(icon, x + 1, y + 1, 0, 0, sz - 2, sz - 2, sz - 2, sz - 2);
        });
        tooltip(btn, tipText);
        btn.active(true);
        return w(btn);
    }

    /** Small action icon button (16×16) matching the module icons for perfect visual symmetry. */
    private Component actionIconBtn(Identifier icon, Text tipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        int sz = 16;
        size(btn, Sizing.fixed(sz), Sizing.fixed(sz));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            if (button.isHovered()) {
                context.fill(x, y, x + sz, y + sz, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
            }
            GuiIconResources.drawCentered(context, icon, x, y, sz, sz, EditorStyle.get(EditorStyle.Token.TEXT));
        });
        tooltip(btn, tipText);
        return w(btn);
    }

    private static boolean isModLoaded(String modId) {
        try {
            return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(modId);
        } catch (Throwable t) {
            return false;
        }
    }

    private static String getModVersion(String modId) {
        try {
            return net.fabricmc.loader.api.FabricLoader.getInstance()
                .getModContainer(modId)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("?");
        } catch (Throwable t) {
            return "?";
        }
    }

    private static boolean isBridgeConnected() {
        try {
            Class<?> c = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            return Boolean.TRUE.equals(c.getMethod("isBridgeConnected").invoke(null));
        } catch (Throwable t) {
            return false;
        }
    }
}
