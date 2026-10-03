package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class ShapePanelView {

    private static String currentGenType = "tree";
    private static String currentGenTreeSpecies = "oak";
    private static String currentGenOreMaterial = "iron_ore";
    private static int currentGenOreSize = 8;
    private static int currentGenOreCount = 16;
    private static String currentGenNoiseType = "perlin";
    private static double currentGenNoiseScale = 0.05;
    private static double currentGenCavesThreshold = 0.5;
    private static String currentGenMazeMaterial = "stone";
    private static int currentGenMazeCorridor = 3;
    private static int currentGenMazeWallHeight = 1;
    private static String currentGenMazeAlgo = "backtracker";
    private static boolean objectCopyMode = false;

    public static void buildShapeView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 도형 도구: 종류 + 반경 + 재료 + 뷰포트 드래그 페인트(AXIOM 스타일) + 선택영역 솔리드/할로우.
        EditorState st = EditorState.get();

        content.child(infoLabel(Text.translatable("gui.panel.shape.type").getString()));
        String[] names1 = {
            Text.translatable("gui.panel.shape.sphere").getString(),
            Text.translatable("gui.panel.shape.dome").getString(),
            Text.translatable("gui.panel.shape.cylinder").getString()
        };
        String[] keys1 = { "sphere", "dome", "cylinder" };
        content.child(optionChips(names1, i -> {
            st.shapePreviewType = keys1[i];
            GhostPreviewRenderer.invalidateCache();
        }));
        String[] names2 = {
            Text.translatable("gui.panel.shape.cone").getString(),
            Text.translatable("gui.panel.shape.pyramid").getString(),
            Text.translatable("gui.panel.shape.ellipsoid").getString()
        };
        String[] keys2 = { "cone", "pyramid", "ellipsoid" };
        content.child(optionChips(names2, i -> {
            st.shapePreviewType = keys2[i];
            GhostPreviewRenderer.invalidateCache();
        }));
        String[] names3 = {
            Text.translatable("gui.panel.shape.torus").getString(),
            Text.translatable("gui.panel.shape.cuboid").getString(),
            Text.translatable("gui.panel.shape.circle").getString()
        };
        String[] keys3 = { "torus", "cuboid", "circle" };
        content.child(optionChips(names3, i -> {
            st.shapePreviewType = keys3[i];
            GhostPreviewRenderer.invalidateCache();
        }));
        buildShapeOptions(content);

        // AXIOM 스타일: 도구를 arm 하면 중앙 뷰포트에서 좌클릭·드래그로 도형을 연속 배치
        boolean armed = "shape".equals(st.activeTool);
        content.child(fullWidthBtn(
                Text.translatable(armed ? "gui.panel.shape.paint_on" : "gui.panel.shape.paint_off").getString(),
                b -> {
                    if ("shape".equals(st.activeTool)) {
                        st.deactivateShapeTool();
                    } else {
                        st.activateShapeTool(st.shapePreviewType, st.shapePreviewMaterial,
                                st.shapePreviewRadius, st.shapePreviewHeight);
                    }
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                }));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.shape.solid").getString(),
                b -> ShapeCommandHelper.sendShapeCommand(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius, 0),
            Text.translatable("gui.panel.shape.hollow").getString(),
                b -> ShapeCommandHelper.sendHollowShapeCommand(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius, 1)
        ));
        BrushPanelView.textSection(content, onRebuild);
        BrushPanelView.pathSection(content, onRebuild);
        BrushPanelView.symmetrySection(content, onRebuild);
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(3)));
    }

    /**
     * The shape stamp's own options - hollow or not, radius, material - without choosing the shape. The quick tools
     * show just this under the shape you picked; the studio's shape panel puts the shape choice above it.
     */
    public static void buildShapeOptions(FlowLayout content) {
        EditorState st = EditorState.get();
        // 속 빈 변형: 현재 도형 앞에 "h" 를 붙였다 뗐다 한다 (서버가 hsphere 등을 해석).
        content.child(fullWidthBtn(Text.translatable("gui.panel.shape.hollow_toggle").getString(), b -> {
            String t = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
            st.shapePreviewType = t.startsWith("h") ? t.substring(1) : "h" + t;
            GhostPreviewRenderer.invalidateCache();
            st.showToast(Text.translatable("gui.panel.shape.hollow_toast", st.shapePreviewType).getString(), false);
        }));
        content.child(buildSliderRow(Text.translatable("gui.panel.shape.radius").getString(), 1, 50,
                Math.max(1, st.shapePreviewRadius), v -> {
            st.shapePreviewRadius = v;
            GhostPreviewRenderer.invalidateCache();
        }));

        content.child(infoLabel(Text.translatable("gui.panel.brush.material").getString()));
        var matBox = Components.textBox(Sizing.fill(100),
                st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial);
        matBox.onChanged().subscribe(v -> st.shapePreviewMaterial = (v == null || v.isBlank()) ? "stone" : v.trim());
        content.child(w(matBox));
    }

    /** "gen feature|structure <id> x y z" — on top of the block looked at, else at the player's feet. */
    public static String vanillaGenCommand(String kind, String id) {
        String cmd = "gen " + kind + " " + CommandContextHelper.sanitizeCommandToken(id.isBlank() ? "minecraft:fancy_oak" : id.trim());
        var target = CommandContextHelper.getCrosshairTarget();
        if (target != null) cmd += " " + target.getX() + " " + (target.getY() + 1) + " " + target.getZ();
        return cmd;
    }

    public static void buildGenerateView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.gen.header").getString()));

        content.child(infoLabel(Text.translatable("gui.panel.gen.type").getString()));
        String[] genTypes = { "tree", "ore", "noise", "caves", "maze" };
        String[] genLabels = {
            Text.translatable("gui.panel.gen.tree").getString(),
            Text.translatable("gui.panel.gen.ore").getString(),
            Text.translatable("gui.panel.gen.noise").getString(),
            Text.translatable("gui.panel.gen.caves").getString(),
            Text.translatable("gui.panel.gen.maze").getString()
        };
        content.child(optionChips(genLabels, i -> {
            currentGenType = genTypes[Math.min(i, genTypes.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));

        content.child(separator());
        switch (currentGenType) {
            case "tree" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.tree_species").getString()));
                String[] species = { "oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry", "mangrove" };
                content.child(optionChips(species, spIdx -> currentGenTreeSpecies = species[spIdx]));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_tree").getString(), b -> {
                    GenCommandHelper.sendGenTreeCommand(currentGenTreeSpecies);
                }));
            }
            case "ore" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.ore_material").getString()));
                var oreBox = Components.textBox(Sizing.fill(100), currentGenOreMaterial);
                oreBox.onChanged().subscribe(v -> currentGenOreMaterial = (v == null || v.isBlank()) ? "iron_ore" : v.trim());
                content.child(w(oreBox));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.ore_size").getString(), 1, 32, currentGenOreSize, v -> currentGenOreSize = v));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.ore_count").getString(), 1, 64, currentGenOreCount, v -> currentGenOreCount = v));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_ore").getString(), b -> {
                    GenCommandHelper.sendGenOreCommand(currentGenOreMaterial, currentGenOreSize, currentGenOreCount);
                }));
            }
            case "noise" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.noise_type").getString()));
                String[] noises = { "perlin", "simplex", "voronoi" };
                content.child(optionChips(noises, nIdx -> currentGenNoiseType = noises[nIdx]));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.noise_scale").getString(), 1, 50, (int)(currentGenNoiseScale * 100), v -> currentGenNoiseScale = v / 100.0));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_noise").getString(), b -> {
                    GenCommandHelper.sendGenNoiseCommand(currentGenNoiseType, currentGenNoiseScale);
                }));
            }
            case "caves" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.caves_threshold").getString()));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.caves_threshold").getString(), 1, 10, (int)(currentGenCavesThreshold * 10), v -> currentGenCavesThreshold = v / 10.0));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_caves").getString(), b -> {
                    GenCommandHelper.sendGenCavesCommand(currentGenCavesThreshold);
                }));
            }
            case "maze" -> {
                content.child(infoLabel(Text.translatable("gui.panel.gen.maze_material").getString()));
                var mazeMat = Components.textBox(Sizing.fill(100), currentGenMazeMaterial);
                mazeMat.onChanged().subscribe(v -> currentGenMazeMaterial = (v == null || v.isBlank()) ? "stone" : v.trim());
                content.child(w(mazeMat));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_corridor").getString(), 1, 10, currentGenMazeCorridor, v -> currentGenMazeCorridor = v));
                content.child(buildSliderRow(Text.translatable("gui.panel.gen.maze_height").getString(), 1, 10, currentGenMazeWallHeight, v -> currentGenMazeWallHeight = v));
                String[] algos = { "backtracker", "kruskal", "prim" };
                content.child(optionChips(algos, aIdx -> currentGenMazeAlgo = algos[aIdx]));
                content.child(fullWidthBtn(Text.translatable("gui.panel.gen.btn_maze").getString(), b -> {
                    GenCommandHelper.sendGenMazeCommand(currentGenMazeMaterial, currentGenMazeCorridor, currentGenMazeWallHeight, currentGenMazeAlgo);
                }));
            }
        }

        // WorldEdit's /feature and /structure: 3D 뷰포트 레이캐스트 타겟 기준 배치
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.gen.vanilla").getString()));
        var vanillaBox = Components.textBox(Sizing.fill(100), "minecraft:fancy_oak");
        content.child(w(vanillaBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.gen.vanilla.feature").getString(),
                b -> GuiEditorPackets.bpCommand(vanillaGenCommand("feature", vanillaBox.getText())),
            Text.translatable("gui.panel.gen.vanilla.structure").getString(),
                b -> GuiEditorPackets.bpCommand(vanillaGenCommand("structure", vanillaBox.getText()))));
        content.child(fullWidthBtn(Text.translatable("gui.panel.terrain.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(4)));
    }

    public static void buildObjectView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        WorldEditorPanelState s = WorldEditorPanelState.get();

        // 1. 객체 탐지 및 선택 (Detection & Select)
        content.child(sectionHeader(Text.translatable("gui.panel.object.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.object.select_desc").getString()));

        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.target").getString(), b -> SystemCommandHelper.sendObjectTargetCommand(),
            Text.translatable("gui.panel.object.scan").getString(), b -> SystemCommandHelper.sendObjectScanCommand(15)
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.prev").getString(), b -> SystemCommandHelper.sendObjectPrevCommand(),
            Text.translatable("gui.panel.object.next").getString(), b -> SystemCommandHelper.sendObjectNextCommand()
        ));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.deselect").getString(), b -> SystemCommandHelper.sendObjectDeselectCommand(),
            Text.translatable("gui.panel.object.info").getString(), b -> SystemCommandHelper.sendObjectInfoCommand()
        ));

        // 2. 객체 이동 (Transform Move)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.move_header").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.object.step").getString(), 1, 32,
            s != null ? s.objMoveStep : 1, v -> { if (s != null) s.objMoveStep = v; }));

        content.child(leverRow(Text.translatable("gui.panel.object.copy").getString(),
            () -> objectCopyMode, v -> objectCopyMode = v));

        int step = s != null ? s.objMoveStep : 1;
        content.child(halfBtnRow(
            "-X " + Text.translatable("gui.panel.object.move").getString(), b -> SystemCommandHelper.sendObjectMoveCommand(-step, 0, 0, objectCopyMode),
            "+X " + Text.translatable("gui.panel.object.move").getString(), b -> SystemCommandHelper.sendObjectMoveCommand(step, 0, 0, objectCopyMode)
        ));
        content.child(halfBtnRow(
            "-Y " + Text.translatable("gui.panel.object.move").getString(), b -> SystemCommandHelper.sendObjectMoveCommand(0, -step, 0, objectCopyMode),
            "+Y " + Text.translatable("gui.panel.object.move").getString(), b -> SystemCommandHelper.sendObjectMoveCommand(0, step, 0, objectCopyMode)
        ));
        content.child(halfBtnRow(
            "-Z " + Text.translatable("gui.panel.object.move").getString(), b -> SystemCommandHelper.sendObjectMoveCommand(0, 0, -step, objectCopyMode),
            "+Z " + Text.translatable("gui.panel.object.move").getString(), b -> SystemCommandHelper.sendObjectMoveCommand(0, 0, step, objectCopyMode)
        ));

        // 3. 회전 및 반전 (Rotate & Flip)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.rot_flip_header").getString()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.rotate_90").getString(), b -> SystemCommandHelper.sendObjectRotateCommand(90)));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.flip_x").getString(), b -> SystemCommandHelper.sendObjectFlipCommand("x"),
            Text.translatable("gui.panel.object.flip_y").getString(), b -> SystemCommandHelper.sendObjectFlipCommand("y")
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.flip_z").getString(), b -> SystemCommandHelper.sendObjectFlipCommand("z")));

        // 4. 복제 및 삭제 (Clone & Delete)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.manage_header").getString()));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.object.clone").getString(), b -> SystemCommandHelper.sendObjectCloneCommand(),
            Text.translatable("gui.panel.object.delete").getString(), b -> SystemCommandHelper.sendObjectDeleteCommand()
        ));

        // 5. 재질 치환 (Replace Material)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.replace_header").getString()));
        var fromBox = Components.textBox(Sizing.fill(100), s != null ? s.objReplaceFrom : "stone");
        fromBox.onChanged().subscribe(val -> { if (s != null) s.objReplaceFrom = val.trim(); });
        var toBox = Components.textBox(Sizing.fill(100), s != null ? s.objReplaceTo : "deepslate");
        toBox.onChanged().subscribe(val -> { if (s != null) s.objReplaceTo = val.trim(); });
        content.child(w(fromBox));
        content.child(w(toBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.replace_btn").getString(), b -> {
            String from = s != null ? s.objReplaceFrom : fromBox.getText().trim();
            String to = s != null ? s.objReplaceTo : toBox.getText().trim();
            SystemCommandHelper.sendObjectReplaceCommand(from, to);
        }));

        // 6. 절차적 레시피 반복 (Recipe Repeat)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.panel.object.repeat_header").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.object.repeat_count").getString(), 1, 16,
            s != null ? s.objRepeatCount : 4, v -> { if (s != null) s.objRepeatCount = v; }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.object.repeat_btn").getString(), b -> {
            int cnt = s != null ? s.objRepeatCount : 4;
            SystemCommandHelper.sendObjectRecipeRepeatCommand(cnt);
        }));
    }
}
