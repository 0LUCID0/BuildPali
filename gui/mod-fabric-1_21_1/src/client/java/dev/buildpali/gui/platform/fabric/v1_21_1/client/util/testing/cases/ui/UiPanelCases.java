package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.LayoutAudit;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import java.util.ArrayList;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.util.math.BlockPos;
import java.io.File;
import java.nio.file.Files;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.List;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import com.google.gson.JsonParser;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPickerModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliStatusBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ViewportSelectionBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliFloatingPanelOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliRightSplitHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AiAgentSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.CameraSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.ModuleInfoSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.PerformanceSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsCategoryPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.UiThemeSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.FeatureToolView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.StructureToolView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.TextToolPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.ParentComponent;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Box;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases.*;

/** UI panel opening, icons, docks, quick options, and brush picker cases. */
public final class UiPanelCases {
    private UiPanelCases() {}

    private static String dockFlowSeen = "";
    private static double dockFlowScaleWas = 0.0;
    private static boolean dockFlowRescaled = false;

    private static BPViewBuilder.DockScrollContainer firstDockScroll(ParentComponent container) {
        if (container == null) return null;
        for (var c : descendants(container)) {
            if (c instanceof BPViewBuilder.DockScrollContainer dsc) {
                return dsc;
            }
        }
        return null;
    }

    public static void add(List<Case> CASES) {
        // 모든 패널과 모달 열기 — 레이아웃 감사가 멀티 그라디언트 모달이 여는 순간 게임을 멈추게 하는 걸 찾았다
        //     (줄바꿈 흐름에 내용 너비를 줘서 예외, 반쯤 붙은 트리를 그리다 크래시). 각각 열고, 예외 없이 열리는지와
        //     에디터 트리의 부모 연결이 온전한지 본 뒤 닫는다.
        CASES.add(new Case("ui.every_panel_and_modal_opens", 210,
            () -> openProblems.clear(),
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
                    openProblems.add("the editor isn't open");
                    return;
                }
                for (var t : LayoutAudit.targets()) {
                    try {
                        t.open().accept(scr);
                    } catch (Throwable e) {
                        openProblems.add(t.name() + " threw " + e);
                    }
                    var root = uiRoot();
                    if (root != null && LayoutAudit.brokenParents(root)) openProblems.add(t.name() + " left the tree broken");
                    for (int i = 0; i < 6 && scr.getModalCoordinator().closeTransientModals(); i++) { }
                    LayoutAudit.resetTargetState(scr);
                }
            },
            () -> openProblems.isEmpty()
                ? "PASS every dock panel and modal (" + LayoutAudit.targets().size() + ") opened and closed with the tree whole"
                : "FAIL " + String.join("; ", openProblems), 0));

        // 아이콘 — 16x16 선화 세트. 코드가 부르는 icons16 텍스처가 전부 있는지(없으면 보라·검정 체크무늬), 도구 사이드바를
        //     연 채로 찍어 둔다(editor-test-tools.png).
        CASES.add(new Case("ui.icons_load", 210,
            () -> {},
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().ensureLeftDockVisible();
                }
            },
            () -> {
                screenshot("editor-test-tools.png");
                List<String> missing = new ArrayList<>();
                int checked = 0;
                for (String name : iconsInCode()) {
                    checked++;
                    var id = GuiIconResources.icon16(name);
                    if (MC.getResourceManager().getResource(id).isEmpty()) missing.add(name);
                }
                return (missing.isEmpty() ? "PASS all " + checked + " icons the code asks for load"
                    : "FAIL icons missing: " + missing) + "; the tool dock is in editor-test-tools.png";
            }, 0));

        // 상단바 좌우 버튼 — 좁은 화면(에디터 배율 2 → 427폭)에서는 도크 하나가 레이아웃에 의해 접힌다. 그 쪽 버튼은
        //     '펼치기'로 보여야 하고(사용자 설정만 보던 때는 '접기'로 남았다), 누르면 그쪽이 열리고 반대쪽이 접혀야 한다.
        // 도크는 활성 탭을 보여준다 — 탭 끌기·저장된 배치·문맥 메뉴는 다시 짓지 않고 활성 탭만 바꿨고, 그러면 탭은
        //     '바이옴'인데 내용은 '월드'가 남았다(tool.clentaminator 가 전체 실행에서만 실패한 이유). 그 길처럼 탭만 바꾸고
        //     다음 프레임에 내용이 그 탭의 것인지 본다.
        CASES.add(new Case("ui.dock_follows_active_tab", 210,
            () -> dockTabSeen = "",
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.MONITORING); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || scr.getTabStateManager() == null) {
                    dockTabSeen = "no editor";
                    return;
                }
                var right = scr.getTabStateManager().getTabManager("right");
                String before = ToolCases.firstRightRow(scr);
                int jobs = -1;
                for (int i = 0; right != null && i < right.getTabs().size(); i++) {
                    var t = right.getTabs().get(i);
                    if (t.panel != null && t.panel.panelType == DockablePanel.PanelType.MONITORING) jobs = i;
                }
                if (jobs < 0) {
                    dockTabSeen = "no jobs tab on the right";
                    return;
                }
                right.setActiveTab(jobs);   // as a tab drag or the saved layout does: no rebuild
                dockTabSeen = "world panel first: " + before;
            },
            () -> {
                String now = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? ToolCases.firstRightRow(scr) : "no editor";
                String jobsHeader = Text.translatable("gui.panel.jobs.header").getString();
                boolean ok = dockTabSeen.contains(Text.translatable("gui.panel.world.header").getString())
                    && now.contains(jobsHeader);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                return (ok ? "PASS the tab switched without a rebuild, and the dock followed it: " : "FAIL ")
                    + dockTabSeen + "; after the switch " + now + " (wanted '" + jobsHeader + "')";
            }, 0));

        CASES.add(new Case("ui.side_buttons_follow_docks", 210,
            () -> sideSeen = "",
            () -> {
                sideScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 2;
                MC.onResolutionChanged();
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || scr.getActivitySidebarManager() == null) {
                    sideSeen = "no editor";
                    return;
                }
                var side = scr.getActivitySidebarManager();
                String before = sideState(side);
                var hiddenBtn = sideButton(side.isRightDockCollapsed());
                if (hiddenBtn != null) hiddenBtn.onPress();
                sideSeen = before + " | pressed the hidden side's button";
            },
            () -> {
                // read after some frames: the buttons take their glyph as they're drawn
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    sideSeen += " | " + sideState(scr.getActivitySidebarManager());
                }
                EditorState.get().editorGuiScale = sideScaleWas;
                MC.onResolutionChanged();
                // before: exactly one side hidden, its button '펼치기'; after: that side shown, the other hidden, both right
                String[] parts = sideSeen.split(" \\| ");
                boolean ok = parts.length == 3 && parts[0].contains("buttons match") && parts[2].contains("buttons match")
                    && !parts[0].replaceAll(".*left (shown|hidden).*right (shown|hidden).*", "$1$2")
                        .equals(parts[2].replaceAll(".*left (shown|hidden).*right (shown|hidden).*", "$1$2"))
                    && (parts[0].contains("left hidden") ^ parts[0].contains("right hidden"));
                return (ok ? "PASS " : "FAIL ") + sideSeen;
            }, 0));

        CASES.add(new Case("ui.palette_fits_small_screen", 210,
            () -> {},
            () -> {
                paletteScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 3;   // the window allows 2 at most: 427x240
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openCommandPalette();
                // a search, so the list has rows with their descriptions
                if (findById(Component.class, "palette.input") instanceof TextBoxComponent box)
                    box.setText(Text.translatable("gui.panel.edit.replace").getString());
            },
            () -> {
                String out;
                var overlay = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? scr.getModalCoordinator().getCommandPaletteOverlay() : null;
                if (overlay == null || overlay.children().isEmpty()) {
                    out = "FAIL the command palette didn't open";
                } else {
                    var card = overlay.children().get(0);
                    var font = MC.textRenderer;
                    int buttons = 0, labels = 0, rows = 0;
                    List<String> clipped = new ArrayList<>();
                    for (var c : descendants(card)) {
                        if (c.id() != null && c.id().startsWith("palette.row.")) rows++;
                        if (c instanceof ButtonComponent b) {
                            buttons++;
                            int textW = font.getWidth(b.getMessage());
                            if (textW > b.getWidth() - 4) clipped.add("button '" + b.getMessage().getString() + "' " + textW + ">" + (b.getWidth() - 4));
                        } else if (c instanceof LabelComponent l) {
                            labels++;
                            if (l.x() < card.x() || l.x() + l.width() > card.x() + card.width()) {
                                clipped.add("label '" + l.text().getString() + "' at " + l.x() + "+" + l.width() + " outside card " + card.x() + "+" + card.width());
                            }
                        }
                    }
                    boolean cardOnScreen = card.x() >= 0 && card.x() + card.width() <= MC.currentScreen.width;
                    out = (clipped.isEmpty() && cardOnScreen && buttons >= 1 && rows >= 1 ? "PASS " : "FAIL ") + "at GUI scale " + (int) MC.getWindow().getScaleFactor() + " (" + MC.currentScreen.width
                        + " wide) the palette card is " + card.width() + " wide; " + rows + " result rows, " + buttons + " buttons and " + labels
                        + " labels, clipped: " + (clipped.isEmpty() ? "none" : clipped.subList(0, Math.min(4, clipped.size())));
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.getModalCoordinator().closeCommandPaletteModal();
                EditorState.get().editorGuiScale = paletteScaleWas;
                MC.onResolutionChanged();
                return out;
            }, 0));


        // 작은 화면의 하단바 — 427 폭(GUI 배율 3)에서 붓을 든 채로 하단바 글자가 서로 겹치거나 바 밖으로 나가지 않아야
        //     한다(예전엔 전부 한 줄에 넣어 가운데 안내가 좌표 위로 겹쳤다). 무엇이 남았는지 보고, 사진을 남긴다.
        CASES.add(new Case("ui.statusbar_fits_small_screen", 210,
            () -> {},
            () -> {
                var st = EditorState.get();
                barScaleWas = st.editorGuiScale;
                barToolWas = st.activeTool;
                st.activateBrushPaintTool("sphere", "stone", 4);   // the tool badge on, the longest bar
                st.editorGuiScale = 3;
                MC.onResolutionChanged();
                barTicks = 0;
            },
            () -> {},
            () -> ++barTicks > 12,   // the bar rebuilds every 250 ms
            () -> {
                String out;
                var bar = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? scr.getStatusBarManager() : null;
                if (bar == null || bar.bar() == null) {
                    out = "FAIL no status bar";
                } else {
                    var labels = bar.parts();
                    var b = bar.bar();
                    List<String> bad = new ArrayList<>();
                    for (int i = 0; i < labels.size(); i++) {
                        var a = labels.get(i);
                        if (a.x() < b.x() || a.x() + a.width() > b.x() + b.width()) bad.add("'" + BuildPaliStatusBar.partName(a) + "' outside the bar");
                        for (int j = i + 1; j < labels.size(); j++) {
                            var c = labels.get(j);
                            if (a.x() < c.x() + c.width() && c.x() < a.x() + a.width()) {
                                bad.add("'" + BuildPaliStatusBar.partName(a) + "' over '" + BuildPaliStatusBar.partName(c) + "'");
                            }
                        }
                    }
                    screenshot("editor-test-statusbar.png");
                    List<String> shown = new ArrayList<>();
                    for (var l : labels) shown.add(BuildPaliStatusBar.partName(l));
                    out = (bad.isEmpty() && labels.size() >= 3 ? "PASS " : "FAIL ") + "at " + MC.currentScreen.width + " wide the bar shows "
                        + shown + (bad.isEmpty() ? ", nothing overlapping" : "; " + bad.subList(0, Math.min(3, bad.size())));
                }
                var st = EditorState.get();
                st.deactivateActiveTool();
                if (barToolWas != null) st.activeTool = barToolWas;
                st.editorGuiScale = barScaleWas;
                MC.onResolutionChanged();
                return out;
            }, 0));


        // 디스플레이로 회전 — 선택 영역을 30° (Y) 블록 디스플레이로: 블록은 사라지고, 블록마다 디스플레이 하나가 그 블록을
        //     정확히 돌린 자리에 놓인다(디스플레이 변환으로 계산한 꼭짓점이 블록의 꼭짓점을 30° 돌린 곳). 되돌리기는 한 번에.
        CASES.add(new Case("display.rotate_selection", 214,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(214).add(4, 2, 4));
                GuiEditorPackets.selectPos(2, regionMin(214).add(6, 2, 4));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                dispRotTicks = 0;
            },
            () -> GuiEditorPackets.op("rotate_display", "30", 30, "y", ""),
            () -> serverHas(regionMin(214).add(4, 2, 4), "minecraft:gold_block") ? false : ++dispRotTicks > 20,
            () -> {
                BlockPos r = regionMin(214);
                boolean gone = !serverHas(r.add(4, 2, 4), "minecraft:gold_block") && !serverHas(r.add(6, 2, 4), "minecraft:gold_block");
                String found = onServer(sv -> {
                    var w = sv.getOverworld();
                    var list = w.getEntitiesByClass(DisplayEntity.BlockDisplayEntity.class,
                        new Box(r).expand(12), e -> true);
                    // the centre (5.5, 2.5, 4.5) relative; the block at +4,+2,+4's corner turned 30 degrees about Y
                    double cx = r.getX() + 5.5, cy = r.getY() + 2.5, cz = r.getZ() + 4.5;
                    double rad = Math.toRadians(30);
                    double dx = -1.5, dz = -0.5;   // that block's low corner from the centre
                    double ex = dx * Math.cos(rad) - dz * Math.sin(rad), ez = dx * Math.sin(rad) + dz * Math.cos(rad);
                    int near = 0;
                    StringBuilder sb = new StringBuilder();
                    for (var d : list) {
                        var nbt = new NbtCompound();
                        d.writeNbt(nbt);
                        var t = nbt.getCompound("transformation");
                        var tr = t.getList("translation", NbtElement.FLOAT_TYPE);
                        double wx = d.getX() + tr.getFloat(0), wz = d.getZ() + tr.getFloat(2);
                        if (Math.abs(wx - (cx + ex)) < 0.01 && Math.abs(wz - (cz + ez)) < 0.01) near++;
                        if (sb.length() < 120) sb.append(String.format(Locale.ROOT, " (%.2f,%.2f)", wx - cx, wz - cz));
                    }
                    for (var d : list) d.discard();   // the harness's undo puts the blocks back; the displays it can't see
                    return list.size() + " displays, " + near + " at the turned corner" + sb + String.format(Locale.ROOT, " want (%.2f,%.2f)", ex, ez);
                }, "?");
                boolean ok = gone && found.startsWith("3 displays, 1 at");
                return (ok ? "PASS the 3 gold blocks became 3 block displays, the first one's corner turned exactly 30 degrees about the centre; "
                    : "FAIL blocks gone " + gone + ", ") + found;
            }, 2));


        // 패널 묶음 — 모든 패널(설정 제외)이 왼쪽(스튜디오·선택·팔레트)이나 오른쪽(검사기·라이브러리·월드·작업·AI) 묶음
        //     중 정확히 하나에 들어 있어야 한다: 빠지면 어느 막대로도 못 열고, 겹치면 양쪽에서 열린다.
        CASES.add(new Case("ui.activities_cover_panels", 210,
            () -> {},
            () -> {},
            () -> {
                List<String> missing = new ArrayList<>(), twice = new ArrayList<>();
                for (var type : DockablePanel.PanelType.values()) {
                    if (type == DockablePanel.PanelType.SETTINGS) continue;
                    int n = 0;
                    for (var a : LeftActivity.values()) if (a.matches(type)) n++;
                    for (var a : RightActivity.values()) if (a.matches(type)) n++;
                    if (n == 0 && LeftActivity.quickToolMenu(type) == null) missing.add(type.name());
                    if (n > 0 && LeftActivity.quickToolMenu(type) != null) twice.add(type.name());
                    if (n > 1) twice.add(type.name());
                }
                int left = LeftActivity.values().length + 1;   // and the quick tools
                int right = RightActivity.values().length;
                return (missing.isEmpty() && twice.isEmpty() ? "PASS every panel is in exactly one group (" + left + " on the left with the quick tools, "
                    + right + " on the right)" : "FAIL in no group " + missing + ", in two " + twice);
            }, 0));


        // 빠른 도구의 브러시 — 빠른 도구에서 구 브러시를 고르면 왼쪽 도크에는 그 브러시의 옵션(반경 등)만 나온다:
        //     브러시 종류 고르기(종류 라벨, 퀵 칩, 37종 목록)와 대칭·설정은 스튜디오의 브러시 패널 몫이다.
        CASES.add(new Case("ui.quick_brush_options_only", 210,
            () -> {
                quickBrushSeen = ""; LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                quickBrushTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                // the pattern brush (form brushes live under quick.brush.sculpt)
                var btn = toolButton("quick.brush.sculpt");
                if (btn == null) quickBrushSeen = "no sphere button in the quick tools";
                else btn.onPress();
            },
            () -> screenshot("editor-test-quick-brush.png"),
            () -> {
                // the options sit under the tool grid: scroll the dock to its end, let it settle, then the picture
                if (++quickBrushTicks == 5 && MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getLeftDockContainer() != null) {
                    for (var c : scr.getLeftDockContainer().children())
                        if (c instanceof ScrollContainer<?> sc) sc.scrollTo(1.0);
                }
                return quickBrushTicks > 30;
            },
            () -> {
                EditorState st = EditorState.get();
                String text = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? allText(scr.getLeftDockContainer()) : "no editor";
                boolean armed = "left_brush".equals(st.activeTool) && "pattern".equals(st.brushType);
                String radius = Text.translatable("gui.panel.brush.radius").getString();
                String badge = Text.translatable("gui.panel.badge.brush_named", Text.translatable("gui.panel.brush.mode.pattern")).getString();
                String[] notWanted = { Text.translatable("gui.panel.brush.type").getString(),
                    Text.translatable("gui.panel.brush.mode.erosion").getString(),
                    Text.translatable("gui.panel.shape.paint_on").getString() };
                List<String> extra = new ArrayList<>();
                for (String n : notWanted) if (text.contains(n)) extra.add(n);
                boolean ok = quickBrushSeen.isEmpty() && armed && text.contains(radius) && text.contains(badge) && extra.isEmpty();
                st.deactivateActiveTool();
                String tail = text.contains(badge) ? text.substring(text.indexOf(badge)) : text;
                if (tail.length() > 200) tail = tail.substring(0, 200);
                return (ok ? "PASS the pattern brush armed, the dock shows its options only: " : "FAIL " + quickBrushSeen
                    + " armed " + armed + ", also shows " + extra + ": ") + tail;
            }, 0));


        // 빠른 도구의 도형·선택 도구 — 큐브, 상자 선택, 회전 기즈모를 차례로 누르면 도크에는 그 도구의 옵션만 나온다:
        //     큐브는 반경·재질(도형 종류 고르기 없이), 상자는 크기 조절(불리언·선택 모드·올가미 없이), 회전은 정확한 각도.
        CASES.add(new Case("ui.quick_tool_options_only", 210,
            () -> {
                qtStep = 0;
                qtTicks = 0;
                qtMissing = "";
                Arrays.fill(qtTexts, "");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool(QT_STEPS[0]);
            },
            () -> screenshot("editor-test-quick-tools.png"),
            () -> {
                // each press rebuilds the dock: read it some ticks later, then the next press; at the end scroll the
                // dock to its end for the picture
                qtTicks++;
                if (qtStep < QT_STEPS.length) {
                    if (qtTicks < 8) return false;
                    qtTexts[qtStep++] = leftDockText();
                    qtTicks = 0;
                    if (qtStep < QT_STEPS.length) pressQuickTool(QT_STEPS[qtStep]);
                    return false;
                }
                if (qtTicks == 1 && MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getLeftDockContainer() != null) {
                    for (var c : scr.getLeftDockContainer().children())
                        if (c instanceof ScrollContainer<?> sc) sc.scrollTo(1.0);
                }
                return qtTicks > 25;
            },
            () -> {
                EditorState st = EditorState.get();
                st.builderTool = "";
                st.deactivateActiveTool();
                String[][] want = {
                    { Text.translatable("gui.panel.shape.radius").getString(), Text.translatable("gui.material.label").getString(),
                        Text.translatable("gui.panel.shape.sphere").getString() },
                    // box select: how it is used (its grow / shrink are the selection's own, with no tool on)
                    { Text.translatable("gui.sel_tool.hint.box").getString() },
                    { Text.translatable("gui.panel.brush.radius").getString() } };
                String[][] notWanted = {
                    // no shape to pick in the options: each shape is its own button in the row
                    { Text.translatable("gui.panel.sel.boolean_header").getString(), Text.translatable("gui.panel.brush.type").getString(),
                        Text.translatable("gui.panel.shape.dome").getString() },
                    { Text.translatable("gui.panel.brush.type").getString(), Text.translatable("gui.panel.shape.dome").getString(),
                        Text.translatable("gui.panel.shape.hollow_toggle").getString() },
                    { Text.translatable("gui.panel.shape.hollow_toggle").getString() } };
                StringBuilder bad = new StringBuilder();
                for (int i = 0; i < QT_STEPS.length; i++) {
                    String t = qtTexts[i] == null ? "" : qtTexts[i];
                    for (String w : want[i]) if (!t.contains(w)) bad.append(' ').append(QT_STEPS[i]).append(" lacks '").append(w).append('\'');
                    for (String n : notWanted[i]) if (t.contains(n)) bad.append(' ').append(QT_STEPS[i]).append(" also shows '").append(n).append('\'');
                }
                boolean ok = qtMissing.isEmpty() && bad.length() == 0;
                String rot = qtTexts[2] == null ? "" : qtTexts[2];
                int at = rot.indexOf(Text.translatable("gui.panel.tool_options_header").getString());
                String tail = at >= 0 ? rot.substring(at, Math.min(rot.length(), at + 160)) : "";
                return (ok ? "PASS the sphere shape, box select and the smooth brush each showed only their options; smooth: "
                    : "FAIL" + qtMissing + bad + "; smooth: ") + tail;
            }, 0));


        // 브러시 고르기 모달 — 37종 브러시 모달이 열리고(스크린샷), "침"을 치면 침식만 남고(스크린샷), 그 칸을 누르면
        //     모달이 닫히며 침식이 켜진 브러시가 되고, 도구 줄의 침식 버튼이 보이는 자리에 오고, 최근 목록에 들어간다.
        CASES.add(new Case("ui.brush_picker", 210,
            () -> {
                bpStep = 0;
                bpTicks = 0;
                bpSeen = ""; LeftToolGlobalActionsView.rememberBrushSelection("pattern");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("select");   // anything but a brush first, then the sculpt brush tile
                var sph = toolButton("quick.brush.sculpt");
                if (sph == null) bpSeen += " no sphere button";
                else sph.onPress();
            },
            () -> { },
            () -> {
                bpTicks++;
                switch (bpStep) {
                    case 0 -> {   // the picker (the dock has a button per brush; the picker is for the panels and search)
                        if (bpTicks < 8) return false;
                        BrushPanelView.openBrushPicker(null);
                    }
                    case 1 -> {
                        if (bpTicks < 10) return false;
                        bpSeen += pickerOpen() ? " opened" : " did not open";
                        screenshot("editor-test-brush-picker.png");
                    }
                    case 2 -> {   // type: the grid narrows
                        if (bpTicks < 3) return false;
                        var box = firstOf(TextBoxComponent.class);
                        if (box != null) box.setText(Text.translatable("gui.panel.brush.mode.erosion").getString().substring(0, 1));
                    }
                    case 3 -> {
                        if (bpTicks < 8) return false;
                        boolean ero = findById(Component.class, "picker.erosion") != null;
                        boolean sph = findById(Component.class, "picker.sphere") != null;
                        bpSeen += " search: erosion " + (ero ? "shown" : "gone") + ", sphere " + (sph ? "shown" : "gone");
                        screenshot("editor-test-brush-picker-search.png");
                    }
                    case 4 -> {   // pick it
                        if (bpTicks < 2) return false;
                        var cell = findById(Component.class, "picker.erosion");
                        if (cell != null) cell.onMouseDown(5, 5, 0);
                    }
                    case 5 -> {
                        if (bpTicks < 10) return false;
                        return true;
                    }
                    default -> { return true; }
                }
                bpStep++;
                bpTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                boolean closed = !pickerOpen();
                boolean armed = "left_brush".equals(st.activeTool) && "erosion".equals(st.brushType);
                boolean button = inToolRow("quick.brush.sculpt");
                boolean recent = BuildPaliPickerModal.recent("brush").contains("erosion");
                st.deactivateActiveTool();
                st.brushType = "sphere";
                boolean ok = bpSeen.startsWith(" opened search: erosion shown, sphere gone") && closed && armed && button && recent;
                return (ok ? "PASS the picker opened, the search left erosion, picking it closed the picker and armed erosion;"
                    : "FAIL") + bpSeen + "; closed " + closed + ", armed " + armed + ", erosion in the row " + button + ", recent " + recent;
            }, 0));

        // 독 이동/분할/플로팅 정합성 — (1) 우측 패널 좌측 이동 시 우측 중복 해제 및 복귀, (2) 상하 분할 하단 패널 스크롤 유지
        // 및 패널 순환 시 초기화, (3) 플로팅 창 전환 시 중복 해제·좌표 일치·스크롤 유지·카메라 휠 가드.
        CASES.add(new Case("ui.dock_split_move_float", 210,
            () -> {
                dockFlowSeen = "";
                dockFlowRescaled = false;
                dockFlowScaleWas = EditorState.get().editorGuiScale;
                if (MC.getWindow().getScaledWidth() < 720
                        || MC.getWindow().getScaledHeight() < DockLayoutState.MIN_SPLIT_HEIGHT) {
                    EditorState.get().editorGuiScale = 1.0;
                    MC.onResolutionChanged();
                    dockFlowRescaled = true;
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    LayoutAudit.resetTargetState(scr);
                }
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
                    dockFlowSeen = "FAIL no editor";
                    return;
                }
                var side = scr.getActivitySidebarManager();
                if (side != null) {
                    side.ensureLeftDockVisible();
                    side.ensureRightDockVisible();
                }
                scr.activateRightPanel(DockablePanel.PanelType.PROPERTIES);
                scr.pinPanelToLeft(DockablePanel.PanelType.PROPERTIES);
                boolean movedCleanly = scr.getActiveLeftPanelType() == DockablePanel.PanelType.PROPERTIES
                        && scr.getActiveRightPanelType() != DockablePanel.PanelType.PROPERTIES;
                scr.activateRightPanel(DockablePanel.PanelType.PROPERTIES);
                boolean returnedCleanly = scr.getActiveLeftPanelType() == null
                        && scr.getActiveRightPanelType() == DockablePanel.PanelType.PROPERTIES;
                if (!movedCleanly || !returnedCleanly) {
                    dockFlowSeen = "FAIL move/return left=" + scr.getActiveLeftPanelType()
                            + " right=" + scr.getActiveRightPanelType();
                    return;
                }
                DockLayoutState.get().setRightSplitBottom(
                        DockablePanel.PanelType.WORLD, DockablePanel.PanelType.PROPERTIES);
                scr.activateRightPanel(DockablePanel.PanelType.PROPERTIES);
                dockFlowSeen = "move_ok";
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || !dockFlowSeen.equals("move_ok")) {
                    return;
                }
                var topPane = findById(ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_TOP_ID);
                var bottomPane = findById(ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_BOTTOM_ID);
                if (topPane == null || bottomPane == null) {
                    dockFlowSeen = "FAIL split panes missing (h=" + scr.height + ", top=" + topPane + ", bottom=" + bottomPane + ")";
                    return;
                }
                var bottomScroll = firstDockScroll(bottomPane);
                if (bottomScroll == null) {
                    dockFlowSeen = "FAIL no DockScrollContainer in split bottom";
                    return;
                }
                bottomScroll.restoreScrollOffset(48.0);
                scr.rebuildAllDockTabs();
                var bottomPaneRebuilt = findById(ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_BOTTOM_ID);
                var bottomScrollRebuilt = firstDockScroll(bottomPaneRebuilt);
                double preservedSplitScroll = bottomScrollRebuilt != null ? bottomScrollRebuilt.getScrollOffset() : -1.0;
                if (Math.abs(preservedSplitScroll - 48.0) > 1e-3) {
                    dockFlowSeen = "FAIL split bottom scroll lost on rebuild: " + preservedSplitScroll;
                    return;
                }
                DockLayoutState.get().cycleRightSplitBottom(
                        DockablePanel.PanelType.PROPERTIES, scr.getActiveLeftPanelType());
                scr.rebuildAllDockTabs();
                var bottomPaneCycled = findById(ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_BOTTOM_ID);
                var bottomScrollCycled = firstDockScroll(bottomPaneCycled);
                if (bottomScrollCycled != null && bottomScrollCycled.getScrollOffset() > 1e-3) {
                    dockFlowSeen = "FAIL split bottom scroll did not reset on cycle: " + bottomScrollCycled.getScrollOffset();
                    return;
                }

                DockLayoutState.get().setRightSplitBottom(null);
                scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                scr.toggleFloatRightPanel(DockablePanel.PanelType.WORLD);
                if (scr.getActiveRightPanelType() == DockablePanel.PanelType.WORLD) {
                    dockFlowSeen = "FAIL floating panel left duplicate right active";
                    return;
                }
                var floatCard = findById(ParentComponent.class, BuildPaliFloatingPanelOverlay.CARD_ID);
                var floatScroll = firstDockScroll(floatCard);
                if (floatCard == null || floatScroll == null) {
                    dockFlowSeen = "FAIL floating card or scroll missing";
                    return;
                }
                floatScroll.restoreScrollOffset(36.0);
                scr.rebuildAllDockTabs();
                var floatCardRebuilt = findById(ParentComponent.class, BuildPaliFloatingPanelOverlay.CARD_ID);
                var floatScrollRebuilt = firstDockScroll(floatCardRebuilt);
                double preservedFloatScroll = floatScrollRebuilt != null ? floatScrollRebuilt.getScrollOffset() : -1.0;
                if (Math.abs(preservedFloatScroll - 36.0) > 1e-3) {
                    dockFlowSeen = "FAIL floating scroll lost on rebuild: " + preservedFloatScroll;
                    return;
                }
                dockFlowSeen = "split_float_ok";
            },
            () -> {
                String out;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
                    out = "FAIL no editor";
                } else if (!"split_float_ok".equals(dockFlowSeen)) {
                    out = dockFlowSeen.startsWith("FAIL") ? dockFlowSeen : "FAIL incomplete state: " + dockFlowSeen;
                } else {
                    var floatCard = findById(ParentComponent.class, BuildPaliFloatingPanelOverlay.CARD_ID);
                    boolean coordsMatch = floatCard != null
                            && Math.abs(floatCard.x() - DockLayoutState.get().getFloatingX()) <= 1
                            && Math.abs(floatCard.y() - DockLayoutState.get().getFloatingY()) <= 1;
                    boolean camWas = EditorCameraManager.isActive();
                    if (!camWas) EditorCameraManager.enable(MC, true);
                    boolean camInterceptedOverFloat = scr.getInputCoordinator().handleMouseScrolledPreSuper(
                            DockLayoutState.get().getFloatingX() + 20,
                            DockLayoutState.get().getFloatingY() + 40,
                            0.0, -1.0);
                    if (!camWas) EditorCameraManager.disable(MC, true);

                    if (!coordsMatch) {
                        out = "FAIL floating card bounds mismatch card=("
                                + (floatCard != null ? floatCard.x() + "," + floatCard.y() : "null")
                                + ") state=(" + DockLayoutState.get().getFloatingX() + "," + DockLayoutState.get().getFloatingY() + ")";
                    } else if (camInterceptedOverFloat) {
                        out = "FAIL camera scroll intercepted wheel over floating panel";
                    } else {
                        out = "PASS dock move, split-bottom scroll/cycle, and floating dedup/coords/scroll/wheel guard all verified";
                    }
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    LayoutAudit.resetTargetState(scr);
                } else {
                    DockLayoutState.get().reset();
                }
                if (dockFlowRescaled) {
                    EditorState.get().editorGuiScale = dockFlowScaleWas;
                    MC.onResolutionChanged();
                }
                return out;
            }, 0));


    }
}
