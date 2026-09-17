package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import java.util.function.Consumer;
import io.wispforest.owo.ui.component.ButtonComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

/**
 * 상단바 UI 관리자 (Header Bar Manager)
 * SRP 원칙에 따라 사이드바 토글, 커맨드 팔레트 모달 열기(Ctrl+P), 설정 버튼을 통합 관리한다.
 *
 * <p>중앙 Command Center는 VS Code처럼 클릭 시 커맨드 팔레트 모달을 여는 단일 진입점이다.
 * 인라인 텍스트박스와 별도 모달을 이중으로 두지 않는다.</p>
 */
public class BuildPaliHeaderBar {

    private static final int TOOLBAR_H = 28;
    private static final int C_TOOLBAR  = 0xFF1A1A1A;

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

        // 1. 좌측 영역: 사이드바 접기 버튼 + 서브모듈 인디케이터 3종 + 브릿지 점
        FlowLayout leftGroup = Containers.horizontalFlow(Sizing.fixed(92), Sizing.fill());
        leftGroup.verticalAlignment(VerticalAlignment.CENTER);
        leftGroup.horizontalAlignment(HorizontalAlignment.LEFT);
        leftGroup.gap(6);
        leftGroup.child(glyphBtn(mainScreen != null && mainScreen.isLeftSidebarCollapsed() ? "»" : "«",
                Text.translatable("gui.header.toggle_left_sidebar"),
                b -> { if (mainScreen != null) mainScreen.toggleLeftSidebarCollapse(); }));

        // Optional sub-module icons (AI, Terrain, 3DIO) + bridge status dot
        FlowLayout moduleGroup = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        moduleGroup.verticalAlignment(VerticalAlignment.CENTER);
        moduleGroup.gap(2);

        moduleGroup.child(moduleIcon("ai", "gui.header.mod.ai", "buildpali-ai"));
        moduleGroup.child(moduleIcon("terrain", "gui.header.mod.terrain", "buildpali-terrain"));
        moduleGroup.child(moduleIcon("3dio", "gui.header.mod.3dio", "buildpali-3dio"));

        // Bridge connection status dot
        boolean bridgeOn = isBridgeConnected();
        var dot = Components.label(Text.literal("●"));
        dot.color(Color.ofArgb(bridgeOn ? 0xFF55FF55 : 0xFF555555));
        tooltip(dot, Text.translatable(bridgeOn ? "gui.header.bridge.on" : "gui.header.bridge.off"));
        moduleGroup.child(w(dot));

        leftGroup.child(moduleGroup);
        container.child(leftGroup);

        // 2. 중앙 영역: VS Code 스타일 Command Center (클릭 시 커맨드 팔레트 모달 열기)
        FlowLayout center = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        center.verticalAlignment(VerticalAlignment.CENTER);
        center.horizontalAlignment(HorizontalAlignment.CENTER);

        FlowLayout commandCenterPill = Containers.horizontalFlow(Sizing.fixed(300), Sizing.fixed(20));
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
        commandCenterPill.child(w(Components.label(Text.literal("§8Ctrl+P"))));

        commandCenterPill.mouseDown().subscribe((mouseX, mouseY, button) -> {
            openCommandPalette();
            return true;
        });
        tooltip(commandCenterPill, Text.translatable("gui.header.palette_modal_tooltip"));

        center.child(commandCenterPill);
        container.child(center);

        // 3. 우측 영역: 퀵 액션 도구 3종(모니터, 도움말, 설정) + 우측 접기(») 버튼
        FlowLayout rightGroup = Containers.horizontalFlow(Sizing.fixed(92), Sizing.fill());
        rightGroup.verticalAlignment(VerticalAlignment.CENTER);
        rightGroup.horizontalAlignment(HorizontalAlignment.RIGHT);
        rightGroup.gap(6);

        FlowLayout actionGroup = Containers.horizontalFlow(Sizing.content(), Sizing.content());
        actionGroup.verticalAlignment(VerticalAlignment.CENTER);
        actionGroup.gap(2);

        // 3-1. 작업 모니터
        actionGroup.child(actionIconBtn(GuiIconResources.MONITORING,
                Text.translatable("gui.header.jobs_tooltip"),
                b -> { if (mainScreen != null) mainScreen.openJobMonitorModal(); }));

        // 3-2. 단축키 치트시트 & 가이드
        actionGroup.child(actionIconBtn(GuiIconResources.HELP,
                Text.translatable("gui.header.help_tooltip"),
                b -> { if (mainScreen != null) mainScreen.openKeybindCheatSheetModal(); }));

        // 3-3. 환경설정
        actionGroup.child(actionIconBtn(GuiIconResources.SETTINGS,
                Text.translatable("gui.header.settings_tooltip"),
                b -> { if (mainScreen != null) mainScreen.openSettingsModal(); }));

        rightGroup.child(actionGroup);

        // 3-4. 우측 사이드바 접기/펼치기 버튼
        rightGroup.child(glyphBtn(mainScreen != null && mainScreen.isRightSidebarCollapsed() ? "«" : "»",
                Text.translatable("gui.header.toggle_right_sidebar"),
                b -> { if (mainScreen != null) mainScreen.toggleRightSidebarCollapse(); }));

        container.child(rightGroup);
    }

    public void openCommandPalette() {
        if (mainScreen != null) {
            mainScreen.closeCommandDropdown();
            mainScreen.openCommandPalette();
        }
    }

    public void openCommandPalette(String initialQuery) {
        if (mainScreen != null) {
            mainScreen.closeCommandDropdown();
            String normalized = initialQuery == null ? "" : initialQuery.trim();
            mainScreen.openCommandPalette(normalized);
        }
    }

    public void executeCommand(String rawInput) {
        if (mainScreen == null) return;
        mainScreen.closeCommandDropdown();
        String input = rawInput == null ? "" : rawInput.trim();
        if (input.isEmpty()) return;

        if (input.startsWith("jump:")) {
            // 패널 라우팅은 BuildPaliSubScreenRouter를 단일 진실 공급원으로 사용한다.
            // 여기서 별도 매핑을 두면 별칭/가용성 체크가 라우터와 어긋날 수 있으므로 위임만 한다.
            String target = input.substring(5).trim().toLowerCase();
            mainScreen.openOwoPanelScreen(target);
            return;
        }

        if (input.startsWith("tool:")) {
            String toolName = input.substring(5).trim().toLowerCase();
            mainScreen.sendPaletteCommand("bp " + toolName);
            EditorState.get().showToast(Text.translatable("gui.toast.tool_run", toolName).getString(), false);
            return;
        }

        if (input.startsWith("/")) {
            mainScreen.sendPaletteCommand(input.substring(1));
        } else if (input.startsWith("bp ")) {
            mainScreen.sendPaletteCommand(input);
        } else {
            mainScreen.sendPaletteCommand("bp " + input);
        }
    }

    private Component glyphBtn(String glyph, Text tipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(glyph), onPress::accept);
        int dim = TOOLBAR_H - 8;
        size(btn, Sizing.fixed(dim), Sizing.fixed(dim));
        btn.textShadow(false);
        tooltip(btn, tipText);
        return w(btn);
    }

    /** Small module icon (16×16) rendered from bundled module textures with version tooltip. */
    private Component moduleIcon(String moduleKey, String langKey, String modId) {
        boolean loaded = isModLoaded(modId);
        String ver = loaded ? getModVersion(modId) : "—";
        String tipText = Text.translatable(langKey).getString() + " v" + ver
            + (loaded ? "" : " §7(not loaded)");

        // Bundled within buildpali-gui assets: always loads safely even if module mod is absent!
        net.minecraft.util.Identifier icon = net.minecraft.util.Identifier.of(
            "buildpali", "textures/gui/modules/" + moduleKey + (loaded ? ".png" : "_gray.png"));

        var btn = Components.button(Text.empty(), b -> {});
        int sz = 16;
        size(btn, Sizing.fixed(sz), Sizing.fixed(sz));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            if (button.isHovered()) {
                context.fill(x, y, x + sz, y + sz, 0x30FFFFFF);
            }
            context.drawTexture(icon, x + 1, y + 1, 0, 0, sz - 2, sz - 2, sz - 2, sz - 2);
        });
        tooltip(btn, Text.literal(tipText));
        btn.active(true);
        return w(btn);
    }

    /** Small action icon button (16×16) matching the module icons for perfect visual symmetry. */
    private Component actionIconBtn(net.minecraft.util.Identifier icon, Text tipText, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.empty(), onPress::accept);
        int sz = 16;
        size(btn, Sizing.fixed(sz), Sizing.fixed(sz));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            if (button.isHovered()) {
                context.fill(x, y, x + sz, y + sz, 0x30FFFFFF);
            }
            int iconSz = 12;
            int offset = (sz - iconSz) / 2;
            context.drawTexture(icon, x + offset, y + offset, 0, 0, iconSz, iconSz, 16, 16);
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
