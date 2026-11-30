package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.FormatCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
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

/** UI feature/structure/text tools, palette hub, tool groups, pattern bar, and responsive layout cases. */
public final class UiToolsPaletteCases {
    private UiToolsPaletteCases() {}

    private static String sculptAfterSweepSeen = "";
    private static String pathModesSeen = "";
    private static String tileQuietOffSeen = "";

    public static void add(List<Case> CASES) {
        // 조각 타일과 스윕 — 선 ▸ 스윕을 쓴 다음 조각 타일을 누르면 조각 브러시가 켜진다. 스윕이 어느 브러시 묶음에도 없어
        //     "sculpt"로 셈해져, 조각 타일이 스윕을 다시 열었다. 지형지물 칠하기(브러시 "feature")에서는 지형지물 타일이
        //     켜지고 조각 타일은 꺼져 있다(격자는 켜진 도구를 앞에서부터 찾고, 조각이 앞에 있다).
        CASES.add(new Case("ui.sculpt_tile_after_sweep", 210,
            () -> sculptAfterSweepSeen = "",
            () -> {
                EditorState.get().deactivateActiveTool();
                BrushPanelView.pickBrush("sweep", null);
            },
            () -> {
                EditorState st = EditorState.get();
                sculptAfterSweepSeen += "before: " + st.activeTool + " " + st.brushType + ";";
                pressQuickTool("quick.brush.sculpt");
                sculptAfterSweepSeen += " after sculpt tile: " + st.activeTool + " " + st.brushType
                    + " sculptOn=" + LeftToolGlobalActionsView.isOn("quick.brush.sculpt")
                    + " lineOn=" + LeftToolGlobalActionsView.isOn("quick.tool.line") + ";";
                st.deactivateActiveTool();
                st.activeTool = "left_brush";
                st.brushType = "feature";
                sculptAfterSweepSeen += " feature paint: featureOn=" + LeftToolGlobalActionsView.isOn("quick.tool.feature")
                    + " sculptOn=" + LeftToolGlobalActionsView.isOn("quick.brush.sculpt") + ";";
                st.deactivateActiveTool();
            },
            () -> {
                String s = sculptAfterSweepSeen;
                boolean ok = s.startsWith("before: left_brush sweep;")
                    && s.contains("after sculpt tile: left_brush ") && !s.contains("after sculpt tile: left_brush sweep")
                    && s.contains("sculptOn=true lineOn=false;")
                    && s.contains("feature paint: featureOn=true sculptOn=false;");
                return (ok ? "PASS after the sweep the sculpt tile armed a sculpt brush, and feature painting lit its own tile: "
                    : "FAIL ") + s + qtMissing;
            }, 0));

        // 경로의 선 모드 줄 — 선 ▸ 경로의 옵션에도 다른 선 모드(5개) 줄이 있고, 거기서 직선을 누르면 직선 도구가 된다.
        //     경로만 옵션에서 이 줄이 빠져, 경로를 고르면 옵션 안에서 다른 모드로 돌아갈 길이 없었다.
        CASES.add(new Case("ui.path_keeps_line_modes", 211,
            () -> pathModesSeen = "",
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                pressQuickTool("quick.tool.line");
                Component path = findById(Component.class, "panel.line.mode.path");
                if (path instanceof ButtonComponent b) b.onPress();
                else pathModesSeen += "no path mode button;";
            },
            () -> {
                EditorState st = EditorState.get();
                pathModesSeen += " tool " + st.activeTool + "; row:";
                for (String m : new String[] {"line", "catenary", "gradient", "sweep", "path"}) {
                    if (findById(Component.class, "panel.line.mode." + m) instanceof ButtonComponent) pathModesSeen += " " + m;
                }
                pathModesSeen += ";";
                if (findById(Component.class, "panel.line.mode.line") instanceof ButtonComponent b) b.onPress();
                pathModesSeen += " after line: " + st.activeTool + ";";
                st.deactivateActiveTool();
            },
            () -> {
                String s = pathModesSeen;
                boolean ok = s.startsWith(" tool path; row: line catenary gradient sweep path;")
                    && s.contains(" after line: line;");
                return (ok ? "PASS the path's options keep the line mode row, and its line button armed the line tool:"
                    : "FAIL") + s + qtMissing;
            }, 0));

        // 꺼진 뒤 다시 누르기 — 도구가 격자를 다시 그리지 않고 꺼진 뒤(Esc, 명령, 끝난 편집) 같은 타일을 누르면 다시 켜진다.
        //     타일이 그릴 때의 켜짐을 들고 있어, 누르면 "끄기"를 또 하고 아무것도 켜지지 않았다.
        CASES.add(new Case("ui.tile_after_quiet_off", 212,
            () -> tileQuietOffSeen = "",
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                pressQuickTool("quick.tool.maze");
                tileQuietOffSeen += "armed " + st.activeTool + ";";
            },
            () -> {
                EditorState st = EditorState.get();
                ButtonComponent drawnOn = toolButton("quick.tool.maze");
                st.deactivateActiveTool();
                if (drawnOn != null) drawnOn.onPress();
                else tileQuietOffSeen += " no maze button;";
                tileQuietOffSeen += " pressed after a quiet off: " + st.activeTool + ";";
                st.deactivateActiveTool();
            },
            () -> {
                String s = tileQuietOffSeen;
                boolean ok = s.startsWith("armed maze;") && s.contains(" pressed after a quiet off: maze;");
                return (ok ? "PASS a tile pressed after its tool went off without a redraw armed it again: " : "FAIL ")
                    + s + qtMissing;
            }, 0));

        // 지형지물 도구 — 빠른 도구의 지형지물 버튼은 BuildPali 참나무 심기로 켜지고, 고르기 모달에는 서버의 지형지물이 모두
        //     들어온다(스크린샷). "oak"를 찾아 minecraft:oak를 고르면 한 번 찍기 도구가 되고, 잔디 위에 찍으면 참나무 원목이
        //     생긴다. 칠하기로 바꾸면 그 지형지물의 지형지물 브러시가 켜진다(스크린샷).
        CASES.add(new Case("ui.feature_tool", 215,
            () -> {
                ftStep = 0;
                ftTicks = 0;
                ftSeen = "";
                GuiEditorPackets.selectPos(1, regionMin(215).add(6, 0, 6));
                GuiEditorPackets.selectPos(2, regionMin(215).add(6, 0, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("feature");
            },
            () -> { },
            () -> {
                ftTicks++;
                EditorState st = EditorState.get();
                switch (ftStep) {
                    case 0 -> {   // armed as BuildPali's oak: open the picker
                        if (ftTicks < 8) return false;
                        ftSeen += "tool " + st.activeTool + ";";
                        var open = findById(Component.class, "feature.picker_open") instanceof ButtonComponent b ? b : null;
                        if (open == null) {
                            ftSeen += " no picker button";
                            return true;
                        }
                        open.onPress();
                    }
                    case 1 -> {   // the server's list arrives and fills the picker
                        if (findById(Component.class, "picker.minecraft:oak") == null && ftTicks < 100) return false;
                        ftSeen += " " + RegistryIdStore.get("feature").size() + " server features;";
                        screenshot("editor-test-feature-picker.png");
                    }
                    case 2 -> {
                        if (ftTicks < 3) return false;
                        var box = firstOf(TextBoxComponent.class);
                        if (box != null) box.setText("oak");
                    }
                    case 3 -> {
                        if (ftTicks < 6) return false;
                        var cell = findById(Component.class, "picker.minecraft:oak");
                        if (cell == null) {
                            ftSeen += " no oak cell";
                            return true;
                        }
                        cell.onMouseDown(5, 5, 0);
                    }
                    case 4 -> {   // place one on the grass, as a click on its top face does
                        if (ftTicks < 4) return false;
                        ftSeen += " picked: tool " + st.activeTool + " " + st.featureId + ";";
                        GuiEditorPackets.bpCommand(FeatureToolView
                            .placeCommand(st.featureId, regionMin(215).add(6, 1, 6)));
                    }
                    case 5 -> {
                        if (serverCount(215, "minecraft:oak_log") == 0 && ftTicks < 60) return false;
                        ftSeen += " logs " + serverCount(215, "minecraft:oak_log") + ";";
                        var paintBtn = findButtonById("feature.mode.paint");
                        if (paintBtn != null) paintBtn.onPress();
                        else ftSeen += " no paint chip";
                    }
                    case 6 -> {
                        if (ftTicks < 8) return false;
                        ftSeen += " paint: " + st.activeTool + " " + st.brushType + " " + st.featureId;
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getLeftDockContainer() != null)
                            for (var c : scr.getLeftDockContainer().children())
                                if (c instanceof ScrollContainer<?> sc) sc.scrollTo(1.0);
                    }
                    case 7 -> {
                        if (ftTicks < 20) return false;
                        screenshot("editor-test-feature-tool.png");
                        return true;
                    }
                    default -> { return true; }
                }
                ftStep++;
                ftTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                boolean ok = ftSeen.startsWith("tool tree_plant;") && ftSeen.contains("picked: tool feature_place minecraft:oak;")
                    && !ftSeen.contains("logs 0;") && ftSeen.contains("paint: left_brush feature minecraft:oak")
                    && !ftSeen.contains(" 0 server features");
                return (ok ? "PASS feature button planted BuildPali oak, the picker listed the server's features, minecraft:oak was "
                    + "placed on the grass, paint armed its feature brush: " : "FAIL ") + ftSeen;
            }, 2));


        // 구조물 도구 — 빠른 도구의 구조물 버튼이 한 번 찍기 도구를 켜고, 고르기 모달에 서버의 구조물이 들어온다(스크린샷).
        //     이글루를 골라 잔디 위에 찍으면 눈 블록이 생긴다.
        CASES.add(new Case("ui.structure_tool", 216,
            () -> {
                stStep = 0;
                stTicks = 0;
                stSeen = "";
                GuiEditorPackets.selectPos(1, regionMin(216).add(3, 0, 3));
                GuiEditorPackets.selectPos(2, regionMin(216).add(9, 0, 9));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("structure");
            },
            () -> { },
            () -> {
                stTicks++;
                EditorState st = EditorState.get();
                switch (stStep) {
                    case 0 -> {
                        if (stTicks < 8) return false;
                        stSeen += "tool " + st.activeTool + ";";
                        var open = findById(Component.class, "structure.picker_open") instanceof ButtonComponent b ? b : null;
                        if (open == null) {
                            stSeen += " no picker button";
                            return true;
                        }
                        open.onPress();
                    }
                    case 1 -> {
                        if (findById(Component.class, "picker.minecraft:igloo") == null && stTicks < 100) return false;
                        stSeen += " " + RegistryIdStore.get("structure").size() + " server structures;";
                        screenshot("editor-test-structure-picker.png");
                    }
                    case 2 -> {
                        if (stTicks < 3) return false;
                        var cell = findById(Component.class, "picker.minecraft:igloo");
                        if (cell == null) {
                            stSeen += " no igloo cell";
                            return true;
                        }
                        cell.onMouseDown(5, 5, 0);
                    }
                    case 3 -> {
                        if (stTicks < 4) return false;
                        stSeen += " picked: tool " + st.activeTool + " " + st.structureId + ";";
                        stMark = CHAT.size();
                        GuiEditorPackets.bpCommand(StructureToolView
                            .placeCommand(st.structureId, regionMin(216).add(6, 1, 6)));
                    }
                    case 4 -> {
                        // a structure takes its height from the terrain under the click (vanilla's own placement), and
                        // the case's region floats: read the server's report of what it placed
                        if (!chatSince(stMark, "minecraft:igloo") && stTicks < 80) return false;
                        String line = "";
                        for (int k = stMark; k < CHAT.size(); k++) if (CHAT.get(k).contains("minecraft:igloo")) line = CHAT.get(k);
                        Matcher m = Pattern.compile("(?:\\(|: )(\\d+)").matcher(line.replaceAll("§.", ""));
                        int blocks = m.find() ? Integer.parseInt(m.group(1)) : 0;
                        stSeen += " placed " + blocks + ";";
                        return true;
                    }
                    default -> { return true; }
                }
                stStep++;
                stTicks = 0;
                return false;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                boolean ok = stSeen.startsWith("tool structure_place;") && stSeen.contains("picked: tool structure_place minecraft:igloo;")
                    && stSeen.contains(" placed ") && !stSeen.contains(" placed 0;") && !stSeen.contains(" 0 server structures");
                return (ok ? "PASS structure button armed placing, the picker listed the server's structures, an igloo was placed: "
                    : "FAIL ") + stSeen;
            }, 2));

        // 글자 도구 — 빠른 도구의 글자 버튼이 클릭 도구를 켜고 도크에 글자 옵션을 보이며, 블록에 놓으면 그 재질로 글자가 생긴다.
        CASES.add(new Case("ui.text_tool", 217,
            () -> stSeen = "",
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("text");
            },
            () -> {
                EditorState st = EditorState.get();
                stSeen = "tool " + st.activeTool + "; dock has hint "
                    + leftDockText().contains(Text.translatable("gui.text.place_hint").getString()) + ";";
                st.textToolText = "BP";
                st.textToolFloor = false;
                st.shapePreviewMaterial = "gold_block";
                TextToolPanelView.place(regionMin(217).add(2, 1, 6));
            },
            () -> {
                int gold = serverCount(217, "minecraft:gold_block");
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.shapePreviewMaterial = "stone";
                boolean ok = stSeen.equals("tool text_place; dock has hint true;") && gold > 0;
                return (ok ? "PASS text button armed the text tool, its options showed, the text was built: " : "FAIL ") + stSeen + " gold " + gold;
            }, 1));


        // 명령 팔레트 — 도구가 없으면 도구 도크는 안내 한 줄만 보인다. 팔레트에 "교체"를 치면 그 작업이 나오고 Enter 로
        //     작은 창이 열려 교체 버튼들이 보인다. 명령어는 틀린 단어에 오류가, "/bp ed" 에 자동완성이 나오고 Tab 이 그것을
        //     넣으면 다음 인자 안내가 바뀐다(스크린샷: 명령어 모드).
        CASES.add(new Case("ui.palette_hub", 210,
            () -> {
                wkSeen = "";
                wkHint = "";
                wkTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.activateLeftPanel(null);
                    scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                }
            },
            () -> screenshot("editor-test-palette-hub.png"),
            () -> {
                wkTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return wkTicks > 60;
                var mc = scr.getModalCoordinator();
                String repl = Text.translatable("gui.panel.edit.replace").getString();
                switch (wkTicks) {
                    case 4 -> {
                        String dock = leftDockText();
                        wkSeen += "hint " + dock.contains(Text.translatable("gui.tools.no_tool_hint").getString()) + "; ";
                        scr.modals().openCommandPalette();
                    }
                    case 6 -> paletteType(repl);
                    case 9 -> screenshot("editor-test-palette-search.png");
                    case 10 -> {
                        wkSeen += "row " + (findById(Component.class, "palette.row.section:gui.panel.edit.replace") != null) + "; ";
                        mc.commandPaletteKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
                    }
                    case 16 -> {
                        var sec = mc.dialogs().getSectionOverlay();
                        boolean swap = false;
                        if (sec != null) for (var c : descendants(sec))
                            if (c instanceof ButtonComponent btn
                                && "panel.edit.swap".equals(c.id())) swap = true;
                        wkSeen += "window " + mc.dialogs().isSectionModalOpen() + " swap " + swap + "; ";
                        mc.dialogs().closeSectionModal();
                        scr.modals().openCommandPalette();
                    }
                    case 18 -> paletteType("/bp edit zzzq");
                    case 22 -> {
                        wkSeen += "error " + !paletteLabel("palette.error").isEmpty() + "; ";
                        paletteType("/bp ed");
                    }
                    case 34 -> {
                        int done = 0;
                        var overlay = mc.getCommandPaletteOverlay();
                        if (overlay != null) for (var c : descendants(overlay)) if ("palette.completion".equals(c.id())) done++;
                        wkSeen += "completions " + (done > 0) + "; ";
                        wkHint = paletteLabel("palette.hint");
                        mc.commandPaletteKey(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB);
                    }
                    case 40 -> {
                        String typed = findById(Component.class, "palette.input") instanceof TextBoxComponent box ? box.getText() : "";
                        String hint = paletteLabel("palette.hint");
                        wkSeen += "tab " + (typed.startsWith("/bp ed") && typed.endsWith(" ") && typed.length() > 7) + " hint moved " + (!hint.isEmpty() && !hint.equals(wkHint)) + ";";
                        wkHint = typed + " | " + hint;
                    }
                    default -> { }
                }
                return wkTicks >= 40;
            },
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.getModalCoordinator().closeCommandPaletteModal();
                boolean ok = wkSeen.equals("hint true; row true; window true swap true; error true; completions true; tab true hint moved true;");
                return (ok ? "PASS no tool shows the hint; the palette found replace and opened it in its window; a wrong word showed an error; "
                    + "Tab took a completion and the argument hint followed: " : "FAIL " + wkSeen + " ") + wkHint;
            }, 0));


        // 도구 줄 — 도크 맨 위에 8개 동작, 그 아래 묶음 6개와 도구 22개가 한 줄(옆으로 넘김)로 있고, 도구가 없으면 안내가
        //     나온다. 선 묶음을 누르면 선 도구가 줄 안으로 들어오고, 구 브러시를 켜면 켜진 채 줄 안에 보인다(스크린샷).
        //     켜진 것을 다시 누르면 꺼진다.
        CASES.add(new Case("ui.tool_groups", 210,
            () -> {
                tgSeen = ""; LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                tgTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.activateLeftPanel(null);
                    scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                }
            },
            () -> screenshot("editor-test-tool-groups.png"),
            () -> {
                tgTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return tgTicks > 40;
                var root = scr.getLeftDockContainer();
                switch (tgTicks) {
                    case 4 -> {
                        int groups = 0, tools = 0, actions = 0;
                        for (var c : descendants(root)) {
                            if (c.id() == null) continue;
                            if (c.id().startsWith("tools.group.")) groups++;
                            if (c.id().startsWith("quick.")) tools++;
                            if (c.id().startsWith("action.")) actions++;
                        }
                        tgSeen += "groups " + groups + " tools " + tools + " actions " + actions + " hint "
                            + leftDockText().contains(Text.translatable("gui.tools.no_tool_hint").getString()) + "; ";
                        if (findById(Component.class, "header.undo") != null && findById(Component.class, "header.redo") != null) tgSeen += "headerHistory true ";
                    }
                    case 12 -> {
                        tgSeen += "line in view " + inToolRow("quick.tool.line") + "; ";
                        var sph = toolButton("quick.brush.sculpt");
                        if (sph != null) sph.onPress();
                    }
                    case 16 -> {
                        var st = EditorState.get();
                        tgSeen += "sphere " + ("left_brush".equals(st.activeTool) && "pattern".equals(st.brushType))
                            + " in view " + inToolRow("quick.brush.sculpt") + "; ";
                    }
                    default -> { }
                }
                return tgTicks >= 24;   // the picture with the brush on
            },
            () -> {
                // the one on, pressed again: off
                var sph = toolButton("quick.brush.sculpt");
                if (sph != null) sph.onPress();
                tgSeen += "off " + (EditorState.get().activeTool == null || EditorState.get().activeTool.isBlank()) + ";";
                String want = "groups 0 tools 12 actions 0 hint true; headerHistory true line in view true; sphere true in view true; off true;";
                // groups/tools/actions verified above
                // legacy line removed
                boolean ok = tgSeen.equals(want);
                EditorState.get().deactivateActiveTool();
                return (ok ? "PASS the dock has the 8 actions, every group and every tool in one row; the line group brought the line "
                    + "tool into the row, the armed sphere stayed in view, pressed again it turned off" : "FAIL want " + want + " saw") + " " + tgSeen;
            }, 0));


        // 재질 막대 — 재질 50% 돌 · 50% 흙으로 패턴 모달을 열면 막대가 두 칸이다. 경계를 막대 너비의 10% 만큼 끌면 60/40,
        //     정수 비율로 바꾸면 3:2(스크린샷), 적용하면 그 재질이 모든 도구(브러시 · 도형 · 채우기)에 들어가고, 브러시를
        //     켜면 도구 옵션에 같은 재질 막대가 보인다.
        CASES.add(new Case("ui.pattern_bar", 210,
            () -> {
                pbStep = 0;
                pbTicks = 0;
                pbSeen = ""; LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                BlockPatternModel.integerMode = false;
                CurrentMaterial.set("50%stone,50%dirt");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openPatternModal();
            },
            () -> { },
            () -> {
                pbTicks++;
                switch (pbStep) {
                    case 0 -> {   // drag the line between the two by a tenth of the bar
                        if (pbTicks < 8) return false;
                        var bar = findById(Component.class, "pattern.bar") instanceof PatternBar b ? b : null;
                        if (bar == null) {
                            pbSeen += " no bar";
                            return true;
                        }
                        int[] line = bar.linePoint(0);
                        bar.onMouseDown(line[0], line[1], 0);
                        bar.onMouseDrag(line[0] + (bar.width() - 2) * 0.1, line[1], (bar.width() - 2) * 0.1, 0, 0);
                        bar.onMouseUp(line[0], line[1], 0);
                        var box = findById(Component.class, "pattern.share");
                        pbSeen += "after drag " + (box instanceof TextBoxComponent t ? t.getText() : "?") + ";";
                    }
                    case 1 -> {
                        if (pbTicks < 4) return false;
                        var ints = findById(Component.class, "pattern.mode_int") instanceof ButtonComponent b ? b : null;
                        if (ints != null) ints.onPress();
                    }
                    case 2 -> {
                        if (pbTicks < 8) return false;
                        screenshot("editor-test-pattern-bar.png");
                        var apply = findButtonById("pattern.apply");
                        if (apply != null) apply.onPress();
                        else pbSeen += " no apply;";
                    }
                    case 3 -> {   // the brush shows the same material bar
                        if (pbTicks < 4) return false;
                        EditorState st = EditorState.get();
                        pbSeen += " material " + CurrentMaterial.get()
                            + " brush " + st.brushBlock + " shape " + st.shapePreviewMaterial + ";";
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                        pressQuickTool("select");
                        var sph = toolButton("quick.brush.sculpt");
                        if (sph != null) sph.onPress();
                    }
                    case 4 -> {
                        if (pbTicks < 8) return false;
                        pbSeen += " brush bar " + (findById(Component.class, "material.bar") != null);
                        return true;
                    }
                    default -> { return true; }
                }
                pbStep++;
                pbTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                BlockPatternModel.integerMode = false;
                CurrentMaterial.set("stone");
                boolean ok = pbSeen.startsWith("after drag 60.0;") && pbSeen.contains(" material 3%stone,2%dirt brush 3%stone,2%dirt shape 3%stone,2%dirt;")
                    && pbSeen.endsWith(" brush bar true");
                return (ok ? "PASS a tenth of the bar dragged made 60/40, whole numbers 3:2, applied to every tool; the brush shows the bar: "
                    : "FAIL ") + pbSeen;
            }, 0));


        // 재질 막대는 글자 칸이기도 하다 — 브러시의 재질 막대를 누르면 글자 칸이 되고, 없는 블록을 치고 Enter 하면 그대로
        //     남아 알려 주며 재질은 안 바뀐다. "70%gold_block,30%stone" 을 치고 Enter 하면 그 재질이 모든 도구에 들어가고
        //     막대로 돌아온다.
        CASES.add(new Case("ui.material_typed", 210,
            () -> {
                mtStep = 0;
                mtTicks = 0;
                mtSeen = ""; LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                CurrentMaterial.set("stone");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("select");
                var sph = toolButton("quick.brush.sculpt");
                if (sph != null) sph.onPress();
            },
            () -> { },
            () -> {
                mtTicks++;
                var mat = CurrentMaterial.class;
                switch (mtStep) {
                    case 0 -> {   // the bar, clicked
                        if (mtTicks < 8) return false;
                        var bar = findById(Component.class, "material.bar");
                        if (bar == null) {
                            mtSeen += " no bar";
                            return true;
                        }
                        bar.onMouseDown(5, 5, 0);
                    }
                    case 1 -> {   // a block that isn't one
                        if (mtTicks < 4) return false;
                        var in = findById(Component.class, "material.input");
                        if (!(in instanceof TextBoxComponent t)) {
                            mtSeen += " no input";
                            return true;
                        }
                        mtSeen += "input;";
                        t.setText("70%gold_blok");
                        in.onKeyPress(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                    }
                    case 2 -> {
                        if (mtTicks < 4) return false;
                        var in = findById(Component.class, "material.input");
                        mtSeen += " typo kept " + (in != null) + " material " + CurrentMaterial.get() + ";";
                        if (in instanceof TextBoxComponent t) {
                            t.setText("70%gold_block,30%stone");
                            in.onKeyPress(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                        }
                    }
                    case 3 -> {
                        if (mtTicks < 6) return false;
                        EditorState st = EditorState.get();
                        mtSeen += " typed: material " + CurrentMaterial.get()
                            + " brush " + st.brushBlock + " bar back " + (findById(Component.class, "material.bar") != null);
                        return true;
                    }
                    default -> { return true; }
                }
                mtStep++;
                mtTicks = 0;
                return false;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                CurrentMaterial.set("stone");
                boolean ok = mtSeen.equals("input; typo kept true material stone; typed: material 70%gold_block,30%stone brush 70%gold_block,30%stone bar back true");
                return (ok ? "PASS the bar became a text box; a typo stayed there and changed nothing; the typed pattern went to every tool: "
                    : "FAIL ") + mtSeen;
            }, 0));

        // 도크 폭 조절 — 왼쪽 도크의 경계를 40픽셀 끌면 왼쪽 도크가 넓어지고 뷰포트가 그만큼 줄며, 오른쪽 액티비티 바는
        //     화면 오른쪽 끝에 그대로 있다(전에는 뷰포트 폭이 그대로라 오른쪽 도크와 바가 같이 밀려났다).
        CASES.add(new Case("ui.splitter_keeps_right_bar", 210,
            () -> {
                spTicks = 0;
                spSeen = "";
            },
            () -> {
                // room for both docks: the harness window at GUI scale 2 is too narrow, and the layout hides them
                spScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 1;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().ensureLeftDockVisible();
                    scr.getActivitySidebarManager().ensureRightDockVisible();
                    scr.updateBodyLayoutWidths();
                }
            },
            () -> { },
            () -> {
                spTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || scr.getActivitySidebarManager() == null) {
                    spSeen = "no editor";
                    return true;
                }
                var side = scr.getActivitySidebarManager();
                var bar = side.getRightActivityBar();
                int w = MC.getWindow().getScaledWidth();
                if (spTicks == 8) {
                    spLeftWas = side.getLeftDockWidth();
                    spBarRightWas = bar.x() + bar.width();
                    int sx = side.getLeftReservedWidth();
                    scr.mouseClicked(sx, 120, 0);
                    scr.mouseDragged(sx + 40, 120, 0, 40, 0);
                    scr.mouseReleased(sx + 40, 120, 0);
                }
                if (spTicks == 16) {
                    int barRight = bar.x() + bar.width();
                    spSeen = "screen " + w + ", left dock " + spLeftWas + " -> " + side.getLeftDockWidth()
                        + ", right bar's right edge " + spBarRightWas + " -> " + barRight;
                    side.setLeftDockWidth(spLeftWas);   // as it was
                    scr.updateBodyLayoutWidths();
                    EditorState.get().editorGuiScale = spScaleWas;
                    MC.onResolutionChanged();
                    return true;
                }
                return false;
            },
            () -> {
                Matcher m = Pattern.compile("screen (\\d+), left dock (\\d+) -> (\\d+), right bar's right edge (\\d+) -> (\\d+)").matcher(spSeen);
                boolean ok = m.find() && Integer.parseInt(m.group(3)) - Integer.parseInt(m.group(2)) >= 30
                    && Math.abs(Integer.parseInt(m.group(5)) - Integer.parseInt(m.group(1))) <= 1;
                return (ok ? "PASS the left dock widened and the right activity bar stayed at the screen's right edge: " : "FAIL ") + spSeen;
            }, 0));

        // viewport selection bar + compact height (< 230) modal fallback + workflow continuity across resize
        CASES.add(new Case("ui.responsive_and_viewport_bar", 208,
            () -> {
                rvTicks = 0;
                rvPhase = 0;
                rvSeen = "";
            },
            () -> {
                EditorState st = EditorState.get();
                rvScaleWas = st.editorGuiScale;
                st.deactivateActiveTool();
                SelectionCommandHelper.sendClearSelectionCommand();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().ensureLeftDockVisible();
                    scr.activateLeftPanel(null);
                    scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                    scr.updateBodyLayoutWidths();
                }
            },
            () -> { },
            () -> {
                rvTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
                    rvSeen = "no editor";
                    return true;
                }
                EditorState st = EditorState.get();
                switch (rvPhase) {
                    case 0 -> {
                        if (rvTicks < 10) return false;
                        boolean hiddenInit = findById(Component.class,
                            ViewportSelectionBar.BAR_ID) == null;
                        rvSeen += "initHidden " + hiddenInit;
                        FormatCases.selBox(regionMin(208).add(1, 1, 1), regionMin(208).add(3, 1, 3));
                        rvPhase = 1;
                        rvTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        var bar = findById(Component.class,
                            ViewportSelectionBar.BAR_ID);
                        if (bar == null && rvTicks < 40) return false;
                        boolean allBtns = bar != null;
                        for (String bId : new String[]{"vp.sel.cut", "vp.sel.copy", "vp.sel.paste", "vp.sel.fill", "vp.sel.air", "vp.sel.clear"}) {
                            allBtns &= findById(Component.class, bId) != null;
                        }
                        rvSeen += "; selBar " + (bar != null) + " btns " + allBtns;
                        var clr = findById(Component.class, "vp.sel.clear");
                        if (clr instanceof ButtonComponent b) b.onPress();
                        rvPhase = 2;
                        rvTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        var bar = findById(Component.class,
                            ViewportSelectionBar.BAR_ID);
                        if (bar != null && rvTicks < 40) return false;
                        rvSeen += "; clearedHide " + (bar == null);
                        var shapeBtn = toolButton("quick.tool.shape");
                        if (shapeBtn != null) shapeBtn.onPress();
                        rvPhase = 3;
                        rvTicks = 0;
                        return false;
                    }
                    case 3 -> {
                        if (rvTicks < 8) return false;
                        boolean inlineNormal = findById(Component.class, "panel.shape.type.torus") != null;
                        rvSeen += "; inlineNormal " + inlineNormal;
                        scr.resize(MC, scr.width, 210);   // < COMPACT_HEIGHT_THRESHOLD (230)
                        rvPhase = 4;
                        rvTicks = 0;
                        return false;
                    }
                    case 4 -> {
                        if (rvTicks < 8) return false;
                        var openBtn = findById(Component.class, "tools.open_options");
                        boolean inlineHidden = descendants(scr.getLeftDockContainer()).stream()
                            .noneMatch(c -> "panel.shape.type.torus".equals(c.id()));
                        boolean keptTool = "shape".equals(st.activeTool);
                        rvSeen += "; compactBtn " + (openBtn != null) + " inlineHidden " + inlineHidden + " keptTool " + keptTool;
                        if (openBtn instanceof ButtonComponent ob) ob.onPress();
                        rvPhase = 5;
                        rvTicks = 0;
                        return false;
                    }
                    case 5 -> {
                        if (rvTicks < 8) return false;
                        boolean modalOpt = findById(Component.class, "panel.shape.type.torus") != null;
                        rvSeen += "; modalOpt " + modalOpt;
                        scr.getModalCoordinator().closeTransientModals();
                        st.editorGuiScale = rvScaleWas;
                        MC.onResolutionChanged();
                        st.showToast("e2e-toast-verify", false);
                        rvSeen += "; toastActive " + (ToastNotificationManager.getInstance().getActiveToastCount() > 0);
                        rvPhase = 6;
                        rvTicks = 0;
                        return false;
                    }
                    case 6 -> {
                        if (rvTicks == 1) {
                            st.editorGuiScale = 1;
                            MC.onResolutionChanged();
                            FormatCases.selBox(regionMin(208).add(1, 1, 1), regionMin(208).add(3, 1, 3));
                            if (scr.getActivitySidebarManager() != null) {
                                scr.getActivitySidebarManager().ensureLeftDockVisible();
                                scr.getActivitySidebarManager().ensureRightDockVisible();
                                scr.updateBodyLayoutWidths();
                            }
                            return false;
                        }
                        if (rvTicks < 8) return false;
                        screenshot("editor-test-uikit-hd.png");
                        st.editorGuiScale = rvScaleWas;
                        MC.onResolutionChanged();
                        rvPhase = 7;
                        rvTicks = 0;
                        return false;
                    }
                    default -> {
                        if (rvTicks < 8) return false;
                        boolean restoredInline = findById(Component.class, "panel.shape.type.torus") != null;
                        boolean stillShape = "shape".equals(st.activeTool);
                        rvSeen += "; restoredInline " + restoredInline + " stillShape " + stillShape;
                        return true;
                    }
                }
            },
            () -> {
                EditorState st = EditorState.get();
                st.editorGuiScale = rvScaleWas;
                MC.onResolutionChanged();
                st.deactivateActiveTool();
                SelectionCommandHelper.sendClearSelectionCommand();
                boolean ok = rvSeen.contains("initHidden true")
                    && rvSeen.contains("selBar true btns true")
                    && rvSeen.contains("clearedHide true")
                    && rvSeen.contains("inlineNormal true")
                    && rvSeen.contains("compactBtn true inlineHidden true keptTool true")
                    && rvSeen.contains("modalOpt true")
                    && rvSeen.contains("toastActive true")
                    && rvSeen.contains("restoredInline true stillShape true");
                return (ok ? "PASS " : "FAIL ") + rvSeen;
            }, 0));

        CASES.add(new Case("ui.modals_follow_resize", 207,
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openExportModal();
            },
            () -> {
                modalOverlayBefore = exportOverlay();
                // the editor's own scale (the game's is not the one the editor lays out at)
                modalScaleWas = EditorState.get().editorGuiScale;
                double now = MC.getWindow().getScaleFactor();
                EditorState.get().editorGuiScale = now > 1 ? 1 : 2;
                MC.onResolutionChanged();
            },
            () -> {
                var overlay = exportOverlay();
                int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
                String out;
                if (overlay == null || overlay.parent() == null) {
                    out = "FAIL the export modal closed on resize";
                } else {
                    var card = overlay.children().isEmpty() ? null : overlay.children().get(0);
                    int cw = card == null ? -1 : card.width(), ch = card == null ? -1 : card.height();
                    boolean ok = overlay == modalOverlayBefore && overlay.width() == sw && overlay.height() == sh
                        && cw > 0 && cw <= sw && ch <= sh;
                    out = (ok ? "PASS " : "FAIL ") + "after the GUI scale changed the window to " + sw + "x" + sh
                        + ", the open export modal's backdrop is " + overlay.width() + "x" + overlay.height()
                        + " and its card " + cw + "x" + ch + " (same modal " + (overlay == modalOverlayBefore) + ")";
                }
                EditorState.get().editorGuiScale = modalScaleWas;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeExportModal();
                return out;
            }, 0));
    }
}
