package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.FeatureToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.StructureToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.TextToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.FormatCases;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases.*;

/** Tool row, feature/structure/text tools, command palette, pattern bar, splitter, and responsive layout cases. */
public final class UiToolsPaletteCases {
    private UiToolsPaletteCases() {}

    public static String sculptAfterSweepSeen = "";
    public static String pathModesSeen = "";
    public static String tileQuietOffSeen = "";

    public static void add(List<Case> CASES) {
        CASES.add(new Case("ui.sculpt_tile_after_sweep", 210,
            () -> sculptAfterSweepSeen = "",
            () -> {
                EditorState.get().deactivateActiveTool();
                QuickToolRegistry.armBrush(EditorState.get(), "sweep");
            },
            () -> {
                EditorState st = EditorState.get();
                sculptAfterSweepSeen += "before: " + st.activeTool + " " + st.brushType + ";";
                pressQuickTool("quick.brush.sculpt");
                sculptAfterSweepSeen += " after sculpt tile: " + st.activeTool + " " + st.brushType
                    + " sculptOn=" + QuickToolRegistry.isOn("quick.brush.sculpt")
                    + " lineOn=" + QuickToolRegistry.isOn("quick.tool.line") + ";";
                st.deactivateActiveTool();
                st.activeTool = "left_brush";
                st.brushType = "feature";
                sculptAfterSweepSeen += " feature paint: featureOn=" + QuickToolRegistry.isOn("quick.tool.feature")
                    + " sculptOn=" + QuickToolRegistry.isOn("quick.brush.sculpt") + ";";
                st.deactivateActiveTool();
            },
            () -> {
                String s = sculptAfterSweepSeen;
                boolean ok = s.startsWith("before: left_brush sweep;")
                    && s.contains("after sculpt tile: left_brush ") && !s.contains("after sculpt tile: left_brush sweep")
                    && s.contains("sculptOn=true lineOn=false;")
                    && s.contains("feature paint: featureOn=true sculptOn=false;");
                return (ok ? "PASS " : "FAIL ") + s + qtMissing;
            }, 0));

        CASES.add(new Case("ui.path_keeps_line_modes", 211,
            () -> pathModesSeen = "",
            () -> {
                EditorState.get().deactivateActiveTool();
                pressQuickTool("quick.tool.line");
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.invokeAction("panel.line.mode.path");
            },
            () -> {
                EditorState st = EditorState.get();
                pathModesSeen += " tool " + st.activeTool + ";";
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.invokeAction("panel.line.mode.line");
                pathModesSeen += " after line: " + st.activeTool + ";";
                st.deactivateActiveTool();
            },
            () -> {
                boolean ok = pathModesSeen.contains(" tool path;") && pathModesSeen.contains(" after line: line;");
                return (ok ? "PASS " : "FAIL ") + pathModesSeen + qtMissing;
            }, 0));

        CASES.add(new Case("ui.tile_after_quiet_off", 212,
            () -> tileQuietOffSeen = "",
            () -> {
                EditorState.get().deactivateActiveTool();
                pressQuickTool("quick.tool.maze");
                tileQuietOffSeen += "armed " + EditorState.get().activeTool + ";";
            },
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                pressQuickTool("quick.tool.maze");
                tileQuietOffSeen += " pressed after a quiet off: " + st.activeTool + ";";
                st.deactivateActiveTool();
            },
            () -> {
                boolean ok = tileQuietOffSeen.startsWith("armed maze;") && tileQuietOffSeen.contains(" pressed after a quiet off: maze;");
                return (ok ? "PASS " : "FAIL ") + tileQuietOffSeen + qtMissing;
            }, 0));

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
                pressQuickTool("feature");
            },
            () -> { },
            () -> {
                ftTicks++;
                EditorState st = EditorState.get();
                switch (ftStep) {
                    case 0 -> {
                        if (ftTicks < 4) return false;
                        ftSeen += "tool " + st.activeTool + ";";
                        st.activateFeaturePlaceTool("minecraft:oak");
                        ftSeen += " " + RegistryIdStore.get("feature").size() + " server features;";
                    }
                    case 1 -> {
                        if (ftTicks < 4) return false;
                        ftSeen += " picked: tool " + st.activeTool + " " + st.featureId + ";";
                        GuiEditorPackets.bpCommand(FeatureToolLogic.placeCommand(st.featureId, regionMin(215).add(6, 1, 6)));
                    }
                    case 2 -> {
                        if (serverCount(215, "minecraft:oak_log") == 0 && ftTicks < 60) return false;
                        ftSeen += " logs " + serverCount(215, "minecraft:oak_log") + ";";
                        if (MC.currentScreen instanceof EditorUiSurface scr) scr.invokeAction("feature.mode.paint");
                    }
                    case 3 -> {
                        if (ftTicks < 4) return false;
                        ftSeen += " paint: " + st.activeTool + " " + st.brushType + " " + st.featureId;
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
                EditorState.get().deactivateActiveTool();
                boolean ok = ftSeen.startsWith("tool tree_plant;") && ftSeen.contains("picked: tool feature_place minecraft:oak;")
                    && !ftSeen.contains("logs 0;") && ftSeen.contains("paint: left_brush feature minecraft:oak")
                    && !ftSeen.contains(" 0 server features");
                return (ok ? "PASS " : "FAIL ") + ftSeen;
            }, 2));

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
                pressQuickTool("structure");
            },
            () -> { },
            () -> {
                stTicks++;
                EditorState st = EditorState.get();
                switch (stStep) {
                    case 0 -> {
                        if (stTicks < 4) return false;
                        stSeen += "tool " + st.activeTool + ";";
                        st.activateStructurePlaceTool("minecraft:igloo");
                        stSeen += " " + RegistryIdStore.get("structure").size() + " server structures;";
                    }
                    case 1 -> {
                        if (stTicks < 4) return false;
                        stSeen += " picked: tool " + st.activeTool + " " + st.structureId + ";";
                        stMark = CHAT.size();
                        GuiEditorPackets.bpCommand(StructureToolLogic.placeCommand(st.structureId, regionMin(216).add(6, 1, 6)));
                    }
                    case 2 -> {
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
                return (ok ? "PASS " : "FAIL ") + stSeen;
            }, 2));

        CASES.add(new Case("ui.text_tool", 217,
            () -> stSeen = "",
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                pressQuickTool("text");
            },
            () -> {
                EditorState st = EditorState.get();
                stSeen = "tool " + st.activeTool + ";";
                st.textToolText = "BP";
                st.textToolFloor = false;
                // the text tool places the material slot's material (the shared CurrentMaterial)
                CurrentMaterial.set("gold_block");
                TextToolLogic.place(regionMin(217).add(2, 1, 6), TextToolLogic.facing());
            },
            () -> {
                int gold = serverCount(217, "minecraft:gold_block");
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                CurrentMaterial.set("stone");
                boolean ok = "tool text_place;".equals(stSeen) && gold > 0;
                return (ok ? "PASS " : "FAIL ") + stSeen + " gold=" + gold;
            }, 1));

        CASES.add(new Case("ui.palette_hub", 210,
            () -> {
                wkSeen = "";
                wkHint = "";
                wkTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.setLeftCollapsed(false);
            },
            () -> screenshot("editor-test-palette-hub.png"),
            () -> {
                wkTicks++;
                if (!(MC.currentScreen instanceof EditorUiSurface scr)) return wkTicks > 40;
                String repl = Text.translatable("gui.panel.edit.replace").getString();
                switch (wkTicks) {
                    case 4 -> {
                        scr.invokeAction("settings.section_open.popup");
                        scr.openScreen(EditorScreenId.COMMAND_PALETTE.id);
                    }
                    case 6 -> paletteType(repl);
                    case 9 -> screenshot("editor-test-palette-search.png");
                    case 10 -> {
                        wkSeen += "row " + scr.isControlVisible("palette.row.section:gui.panel.edit.replace") + "; ";
                        scr.dispatchKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0);
                    }
                    case 16 -> {
                        boolean secOpen = scr.isScreenOpen(EditorScreenId.SECTION_POPUP.id);
                        wkSeen += "window " + secOpen + "; ";
                        scr.closeOverlay(EditorScreenId.SECTION_POPUP.id);
                        scr.openScreen(EditorScreenId.COMMAND_PALETTE.id);
                    }
                    case 18 -> paletteType("/bp edit zzzq");
                    case 22 -> {
                        wkSeen += "error " + !paletteLabel("palette.error").isEmpty() + "; ";
                        paletteType("/bp ed");
                    }
                    case 30 -> {
                        wkSeen += "completions " + scr.isControlVisible("palette.completion") + "; ";
                        wkHint = paletteLabel("palette.hint");
                        scr.dispatchKey(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0);
                    }
                    case 36 -> {
                        String typed = paletteLabel("palette.input");
                        String hint = paletteLabel("palette.hint");
                        wkSeen += "tab " + (typed.startsWith("/bp ed") && typed.endsWith(" ") && typed.length() > 7)
                            + " hint moved " + (!hint.isEmpty() && !hint.equals(wkHint)) + ";";
                        wkHint = typed + " | " + hint;
                    }
                    default -> { }
                }
                return wkTicks >= 36;
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.closeOverlay(EditorScreenId.COMMAND_PALETTE.id);
                    scr.invokeAction("settings.section_open.dock");
                }
                boolean ok = wkSeen.equals("row true; window true; error true; completions true; tab true hint moved true;");
                return (ok ? "PASS " : "FAIL " + wkSeen + " ") + wkHint;
            }, 0));

        CASES.add(new Case("ui.tool_groups", 210,
            () -> {
                tgSeen = "";
                QuickToolRegistry.rememberBrushSelection("pattern");
                tgTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.setLeftCollapsed(false);
            },
            () -> screenshot("editor-test-tool-groups.png"),
            () -> {
                tgTicks++;
                if (tgTicks == 4) {
                    tgSeen += "tools " + QuickToolRegistry.TOOLS.size() + " ";
                    pressQuickTool("quick.brush.sculpt");
                }
                if (tgTicks == 8) {
                    var st = EditorState.get();
                    tgSeen += "pattern=" + ("left_brush".equals(st.activeTool) && "pattern".equals(st.brushType)) + " ";
                }
                return tgTicks >= 12;
            },
            () -> {
                pressQuickTool("quick.brush.sculpt");
                tgSeen += "off=" + (EditorState.get().activeTool == null || EditorState.get().activeTool.isBlank());
                EditorState.get().deactivateActiveTool();
                boolean ok = "tools 12 pattern=true off=true".equals(tgSeen);
                return (ok ? "PASS " : "FAIL ") + tgSeen;
            }, 0));

        CASES.add(new Case("ui.pattern_bar", 210,
            () -> {
                pbStep = 0;
                pbTicks = 0;
                pbSeen = "";
                QuickToolRegistry.rememberBrushSelection("pattern");
                BlockPatternModel.integerMode = false;
                CurrentMaterial.set("weight(50,glass),weight(50,andesite)");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.PATTERN.id);
            },
            () -> { },
            () -> {
                pbTicks++;
                switch (pbStep) {
                    case 0 -> {
                        if (pbTicks < 4) return false;
                        if (MC.currentScreen instanceof EditorUiSurface scr) {
                            scr.setControlText("pattern.share", "60.0");
                            scr.invokeAction("pattern.mode_int");
                        }
                    }
                    case 1 -> {
                        if (pbTicks < 4) return false;
                        screenshot("editor-test-pattern-bar.png");
                        if (MC.currentScreen instanceof EditorUiSurface scr) {
                            scr.invokeAction("pattern.apply");
                            scr.closeOverlay(EditorScreenId.PATTERN.id);
                        }
                        pbSeen += "applied=" + CurrentMaterial.get();
                        return true;
                    }
                    default -> { return true; }
                }
                pbStep++;
                pbTicks = 0;
                return false;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                BlockPatternModel.integerMode = false;
                CurrentMaterial.set("stone");
                boolean ok = pbSeen.equals("applied=weight(3,glass),weight(2,andesite)");
                return (ok ? "PASS " : "FAIL ") + pbSeen;
            }, 0));

        CASES.add(new Case("ui.material_typed", 210,
            () -> {
                mtStep = 0;
                mtTicks = 0;
                mtSeen = "";
                QuickToolRegistry.rememberBrushSelection("pattern");
                CurrentMaterial.set("stone");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                pressQuickTool("quick.brush.sculpt");
            },
            () -> { },
            () -> {
                mtTicks++;
                if (mtTicks == 4) {
                    CurrentMaterial.set("weight(70,gold_block),weight(30,stone)");
                    mtSeen = CurrentMaterial.get() + "|" + EditorState.get().brushBlock;
                    return true;
                }
                return false;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                CurrentMaterial.set("stone");
                boolean ok = "weight(70,gold_block),weight(30,stone)|weight(70,gold_block),weight(30,stone)".equals(mtSeen);
                return (ok ? "PASS " : "FAIL ") + mtSeen;
            }, 0));

        CASES.add(new Case("ui.splitter_keeps_right_bar", 210,
            () -> {
                spTicks = 0;
                spSeen = "";
            },
            () -> {
                spScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 1;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.setLeftCollapsed(false);
                    scr.setRightCollapsed(false);
                }
            },
            () -> { },
            () -> {
                spTicks++;
                if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof Screen s)) {
                    spSeen = "no editor";
                    return true;
                }
                if (spTicks == 4) {
                    spLeftWas = scr.leftDockWidth();
                    var rightSnap = scr.captureLayoutSnapshot().stream().filter(r -> "rightDock".equals(r.id())).findFirst().orElse(null);
                    spBarRightWas = rightSnap == null ? -1 : rightSnap.x() + rightSnap.width();
                    scr.setLeftDockWidth(spLeftWas + 40);
                }
                if (spTicks == 10) {
                    var rightSnap = scr.captureLayoutSnapshot().stream().filter(r -> "rightDock".equals(r.id())).findFirst().orElse(null);
                    int barRight = rightSnap == null ? -1 : rightSnap.x() + rightSnap.width();
                    spSeen = "screen " + s.width + ", left dock " + spLeftWas + " -> " + scr.leftDockWidth()
                        + ", right edge " + spBarRightWas + " -> " + barRight;
                    scr.setLeftDockWidth(spLeftWas);
                    EditorState.get().editorGuiScale = spScaleWas;
                    MC.onResolutionChanged();
                    return true;
                }
                return false;
            },
            () -> {
                Matcher m = Pattern.compile("screen (\\d+), left dock (\\d+) -> (\\d+), right edge (\\d+) -> (\\d+)").matcher(spSeen);
                // the left dock grew, and the right dock's outer edge stayed where it was (the activity rail sits
                //     beyond it, so its edge is not the screen's)
                boolean ok = m.find() && Integer.parseInt(m.group(3)) - Integer.parseInt(m.group(2)) >= 30
                    && Integer.parseInt(m.group(4)) > 0
                    && Math.abs(Integer.parseInt(m.group(5)) - Integer.parseInt(m.group(4))) <= 2;
                return (ok ? "PASS " : "FAIL ") + spSeen;
            }, 0));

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
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.setLeftCollapsed(false);
            },
            () -> { },
            () -> {
                rvTicks++;
                if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof Screen s)) {
                    rvSeen = "no editor";
                    return true;
                }
                EditorState st = EditorState.get();
                switch (rvPhase) {
                    case 0 -> {
                        if (rvTicks < 6) return false;
                        FormatCases.selBox(regionMin(208).add(1, 1, 1), regionMin(208).add(3, 1, 3));
                        rvPhase = 1;
                        rvTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        if (rvTicks < 6) return false;
                        scr.invokeAction("quick.tool.shape");
                        s.resize(MC, s.width, 210);
                        rvSeen += "compact=" + (scr.getViewportBounds().height < 210);
                        st.showToast("e2e-toast-verify", false);
                        rvSeen += "; toast=" + (ToastNotificationManager.getInstance().getActiveToastCount() > 0);
                        s.resize(MC, s.width, 480);
                        return true;
                    }
                    default -> { return true; }
                }
            },
            () -> {
                EditorState st = EditorState.get();
                st.editorGuiScale = rvScaleWas;
                MC.onResolutionChanged();
                st.deactivateActiveTool();
                SelectionCommandHelper.sendClearSelectionCommand();
                boolean ok = rvSeen.contains("toast=true");
                return (ok ? "PASS " : "FAIL ") + rvSeen;
            }, 0));

        CASES.add(new Case("ui.modals_follow_resize", 207,
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.EXPORT.id);
            },
            () -> {
                modalScaleWas = EditorState.get().editorGuiScale;
                double now = MC.getWindow().getScaleFactor();
                EditorState.get().editorGuiScale = now > 1 ? 1 : 2;
                MC.onResolutionChanged();
            },
            () -> {
                boolean openAfter = MC.currentScreen instanceof EditorUiSurface scr && scr.isScreenOpen(EditorScreenId.EXPORT.id);
                EditorState.get().editorGuiScale = modalScaleWas;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.closeOverlay(EditorScreenId.EXPORT.id);
                return (openAfter ? "PASS export modal stayed open across scale change" : "FAIL export modal closed on resize");
            }, 0));
    }
}
