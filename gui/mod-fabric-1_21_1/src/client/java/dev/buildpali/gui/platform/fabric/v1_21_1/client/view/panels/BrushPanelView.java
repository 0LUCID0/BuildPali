package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class BrushPanelView {

    public static final Set<String> INTERACTIVE_BRUSHES = Set.of(
        "sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower", "flatten", "paint", "scatter",
        "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
        "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "dilate", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter"
    );

    /** 현재 브러시 파라미터를 서버에 바인딩 (C2S configure 패킷). */
    public static void reconfigureBrush(EditorState st) {
        int r = Math.max(1, st.brushRadius);
        int amt = Math.max(1, st.brushAmount);
        String block = st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock;
        String mask = st.brushMask == null ? "" : st.brushMask.trim();
        // the script brush carries its expression after the pattern: "pattern|expression"
        if ("script".equals(st.brushType)) block = block + "|" + (st.brushScript == null ? "" : st.brushScript);
        // roughen: "add:3:50" (mode, min faces, ratio %); fluid ball: water / lava / drain
        if ("roughen".equals(st.brushType)) block = (st.roughenAdd ? "add" : "remove") + ":" + st.roughenMinFaces + ":" + st.roughenRatio;
        if ("fluid".equals(st.brushType)) block = st.fluidKind == null ? "water" : st.fluidKind;
        // feature brush: the feature id; amount is the density %
        if ("feature".equals(st.brushType)) block = st.featureId == null || st.featureId.isBlank() ? "minecraft:oak" : st.featureId;
        if ("deform".equals(st.brushType)) block = st.deformExpression == null || st.deformExpression.isBlank() ? "y-=0.2" : st.deformExpression;
        if ("structure".equals(st.brushType)) block = st.structureId == null || st.structureId.isBlank() ? "minecraft:igloo" : st.structureId;
        if ("image".equals(st.brushType)) block = st.heightmapImage == null ? "" : st.heightmapImage;
        if ("heightmap".equals(st.brushType)) block = (st.heightmapImage == null ? "" : st.heightmapImage) + "|"
            + (st.heightmapMode == null ? "raise" : st.heightmapMode) + (st.heightmapRotate ? "|rotate" : "");
        GuiEditorPackets.configureBrush(st.brushType, block, r, amt, mask);
    }

    /** 브러시를 바인딩하고 뷰포트 드래그 페인트 도구를 arm 한다. */
    public static void armBrushPaint(EditorState st) {
        reconfigureBrush(st);
        st.activateBrushPaintTool(st.brushType,
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock,
                Math.max(1, st.brushRadius));
    }

    public static void buildBrushView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // 브러시 도구: 종류 + 반경 + 재료. 구/원기둥은 AXIOM 스타일 뷰포트 드래그 페인트.
        EditorState st = EditorState.get();
        if (st.brushType == null || st.brushType.isBlank()) st.brushType = "sphere";

        content.child(infoLabel(Text.translatable("gui.panel.brush.type").getString()));
        String[] modeKeys = { "sphere", "pattern", "replace", "smooth", "erosion", "raise", "lower",
                              "flatten", "paint", "scatter", "splatter", "fill", "cyl", "snow", "gravity", "noise", "layer", "script", "blend", "weld",
                              "melt", "roughen", "fluid", "draw", "feature", "snowsmooth", "dilate", "deform", "heightmap", "structure", "recursive", "surface", "catenary", "surfacespline", "sweep", "image", "shatter" };
        String[] modeLabels = {
            Text.translatable("gui.panel.brush.mode.sphere").getString(),
            Text.translatable("gui.panel.brush.mode.pattern").getString(),
            Text.translatable("gui.panel.brush.mode.replace").getString(),
            Text.translatable("gui.panel.brush.mode.smooth").getString(),
            Text.translatable("gui.panel.brush.mode.erosion").getString(),
            Text.translatable("gui.panel.brush.mode.raise").getString(),
            Text.translatable("gui.panel.brush.mode.lower").getString(),
            Text.translatable("gui.panel.brush.mode.flatten").getString(),
            Text.translatable("gui.panel.brush.mode.paint").getString(),
            Text.translatable("gui.panel.brush.mode.scatter").getString(),
            Text.translatable("gui.panel.brush.mode.splatter").getString(),
            Text.translatable("gui.panel.brush.mode.fill").getString(),
            Text.translatable("gui.panel.brush.mode.cyl").getString(),
            Text.translatable("gui.panel.brush.mode.snow").getString(),
            Text.translatable("gui.panel.brush.mode.gravity").getString(),
            Text.translatable("gui.panel.brush.mode.noise").getString(),
            Text.translatable("gui.panel.brush.mode.layer").getString(),
            Text.translatable("gui.panel.brush.mode.script").getString(),
            Text.translatable("gui.panel.brush.mode.blend").getString(),
            Text.translatable("gui.panel.brush.mode.weld").getString(),
            Text.translatable("gui.panel.brush.mode.melt").getString(),
            Text.translatable("gui.panel.brush.mode.roughen").getString(),
            Text.translatable("gui.panel.brush.mode.fluid").getString(),
            Text.translatable("gui.panel.brush.mode.draw").getString(),
            Text.translatable("gui.panel.brush.mode.feature").getString(),
            Text.translatable("gui.panel.brush.mode.snowsmooth").getString(),
            Text.translatable("gui.panel.brush.mode.dilate").getString(),
            Text.translatable("gui.panel.brush.mode.deform").getString(),
            Text.translatable("gui.panel.brush.mode.heightmap").getString(),
            Text.translatable("gui.panel.brush.mode.structure").getString(),
            Text.translatable("gui.panel.brush.mode.recursive").getString(),
            Text.translatable("gui.panel.brush.mode.surface").getString(),
            Text.translatable("gui.panel.brush.mode.catenary").getString(),
            Text.translatable("gui.panel.brush.mode.surfacespline").getString(),
            Text.translatable("gui.panel.brush.mode.sweep").getString(),
            Text.translatable("gui.panel.brush.mode.image").getString(),
            Text.translatable("gui.panel.brush.mode.shatter").getString()
        };
        // 주요 5대 브러시 퀵 칩
        String[] quickKeys = { "sphere", "smooth", "noise", "erosion", "replace" };
        String[] quickLabels = {
            Text.translatable("gui.panel.brush.mode.sphere").getString(),
            Text.translatable("gui.panel.brush.mode.smooth").getString(),
            Text.translatable("gui.panel.brush.mode.noise").getString(),
            Text.translatable("gui.panel.brush.mode.erosion").getString(),
            Text.translatable("gui.panel.brush.mode.replace").getString()
        };
        content.child(optionChips(quickLabels, i -> {
            st.brushType = quickKeys[i];
            if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
            EditorState.get().showToast(Text.translatable("gui.panel.brush.toast", st.brushType).getString(), false);
            if (onRebuild != null) onRebuild.run();
        }));

        // 전체 37종 모드 드롭다운 셀렉터
        int currentModeIdx = 0;
        for (int i = 0; i < modeKeys.length; i++) {
            if (modeKeys[i].equals(st.brushType)) {
                currentModeIdx = i;
                break;
            }
        }
        content.child(buildDropdown(modeLabels, currentModeIdx, i -> {
            st.brushType = modeKeys[Math.min(i, modeKeys.length - 1)];
            if ("catenary".equals(st.brushType) && st.brushAmount < 100) st.brushAmount = 120;
            if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
            EditorState.get().showToast(Text.translatable("gui.panel.brush.toast", st.brushType).getString(), false);
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(buildSliderRow(Text.translatable("gui.panel.brush.radius").getString(), 1, 20,
                Math.max(1, st.brushRadius), v -> st.brushRadius = v));

        // raise/lower 는 층 수, flatten 은 평탄화 허용 깊이 — 둘 다 amount 를 쓴다.
        Set<String> amountBrushes = Set.of("raise", "lower", "flatten", "scatter", "splatter", "fill", "cyl", "feature", "snowsmooth", "heightmap", "shatter");
        boolean usesAmount = amountBrushes.contains(st.brushType);
        if ("catenary".equals(st.brushType)) {
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.slack").getString(),
                    100, 300, Math.clamp(st.brushAmount, 100, 300), v -> st.brushAmount = v));
        }
        if (usesAmount) {
            boolean isDensity = "scatter".equals(st.brushType) || "splatter".equals(st.brushType) || "feature".equals(st.brushType);
            String amountKey = isDensity ? "gui.panel.brush.density"
                    : "flatten".equals(st.brushType) || "fill".equals(st.brushType) ? "gui.panel.brush.depth"
                    : "cyl".equals(st.brushType) || "heightmap".equals(st.brushType) ? "gui.panel.brush.height"
                    : "snowsmooth".equals(st.brushType) ? "gui.panel.brush.iterations"
                    : "shatter".equals(st.brushType) ? "gui.panel.brush.pieces"
                    : "gui.panel.brush.amount";
            int amountMax = isDensity ? 100 : "cyl".equals(st.brushType) ? 64 : "snowsmooth".equals(st.brushType) ? 10 : 20;
            content.child(buildSliderRow(Text.translatable(amountKey).getString(),
                    1, amountMax, Math.max(1, st.brushAmount), v -> st.brushAmount = v));
        }

        boolean isReplace = "replace".equals(st.brushType);
        var matBox = Components.textBox(Sizing.fill(100),
                st.brushBlock == null || st.brushBlock.isBlank() ? "stone" : st.brushBlock);
        matBox.onChanged().subscribe(v -> {
            st.brushBlock = (v == null || v.isBlank()) ? "stone" : v.trim();
            if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
        });
        var maskBox = Components.textBox(Sizing.fill(100), st.brushMask == null ? "" : st.brushMask);
        maskBox.setPlaceholder(Text.translatable("gui.panel.brush.mask.hint"));
        maskBox.onChanged().subscribe(v -> {
            st.brushMask = v == null ? "" : v.trim();
            if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
        });

        if (isReplace) {
            // 교체 브러시 = sphere + mask: from 인 블록만 to 로 칠함
            content.child(infoLabel(Text.translatable("gui.panel.brush.replace_from").getString()));
            var fromBox = Components.textBox(Sizing.fill(100),
                    st.brushMask == null || st.brushMask.isBlank() ? "grass_block" : st.brushMask);
            fromBox.onChanged().subscribe(v -> {
                st.brushMask = (v == null || v.isBlank()) ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(fromBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.replace_to").getString()));
            content.child(w(matBox));
        } else if ("pattern".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            matBox.setPlaceholder(Text.translatable("gui.panel.brush.pattern.hint"));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("sphere".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.material").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("script".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.script").getString()));
            var exprBox = Components.textBox(Sizing.fill(100), st.brushScript);
            exprBox.setMaxLength(200);
            exprBox.onChanged().subscribe(v -> {
                st.brushScript = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(exprBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.script.hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("melt".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.melt.hint").getString()));
        } else if ("roughen".equals(st.brushType)) {
            content.child(optionChips(new String[]{
                (st.roughenAdd ? "□ " : "■ ") + Text.translatable("gui.panel.brush.roughen.remove").getString(),
                (st.roughenAdd ? "■ " : "□ ") + Text.translatable("gui.panel.brush.roughen.add").getString()
            }, i -> {
                st.roughenAdd = i == 1;
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.roughen.min_faces").getString(), 1, 6,
                Math.clamp(st.roughenMinFaces, 1, 6), v -> {
                    st.roughenMinFaces = v;
                    if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                }));
            content.child(buildSliderRow(Text.translatable("gui.panel.brush.roughen.ratio").getString(), 1, 100,
                Math.clamp(st.roughenRatio, 1, 100), v -> {
                    st.roughenRatio = v;
                    if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                }));
        } else if ("fluid".equals(st.brushType)) {
            String[] kinds = {"water", "lava", "drain"};
            String[] kindLabels = new String[kinds.length];
            for (int i = 0; i < kinds.length; i++) {
                kindLabels[i] = (kinds[i].equals(st.fluidKind) ? "■ " : "□ ")
                    + Text.translatable("gui.panel.brush.fluid." + kinds[i]).getString();
            }
            content.child(optionChips(kindLabels, i -> {
                st.fluidKind = kinds[Math.min(i, kinds.length - 1)];
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
        } else if ("image".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.image.file").getString()));
            var pictureBox = Components.textBox(Sizing.fill(100), st.heightmapImage == null ? "" : st.heightmapImage);
            pictureBox.onChanged().subscribe(v -> {
                st.heightmapImage = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(pictureBox));
        } else if ("sweep".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.sweep.hint").getString()));
        } else if ("structure".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.structure.id").getString()));
            var structureBox = Components.textBox(Sizing.fill(100), st.structureId == null ? "minecraft:igloo" : st.structureId);
            structureBox.onChanged().subscribe(v -> {
                st.structureId = v == null || v.isBlank() ? "minecraft:igloo" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(structureBox));
        } else if ("recursive".equals(st.brushType) || "surface".equals(st.brushType) || "catenary".equals(st.brushType)
                || "surfacespline".equals(st.brushType) || "shatter".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush." + st.brushType + ".hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("heightmap".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.heightmap.image").getString()));
            var imageBox = Components.textBox(Sizing.fill(100), st.heightmapImage == null ? "" : st.heightmapImage);
            imageBox.onChanged().subscribe(v -> {
                st.heightmapImage = v == null ? "" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(imageBox));
            String[] hmModes = {"raise", "erase", "flatten"};
            String[] hmLabels = new String[hmModes.length + 1];
            for (int i = 0; i < hmModes.length; i++) {
                hmLabels[i] = (hmModes[i].equals(st.heightmapMode) ? "■ " : "□ ") + Text.translatable("gui.panel.brush.heightmap." + hmModes[i]).getString();
            }
            hmLabels[hmModes.length] = (st.heightmapRotate ? "■ " : "□ ") + Text.translatable("gui.panel.brush.heightmap.rotate").getString();
            content.child(optionChips(hmLabels, i -> {
                if (i < hmModes.length) st.heightmapMode = hmModes[i]; else st.heightmapRotate = !st.heightmapRotate;
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
                if (onRebuild != null) onRebuild.run();
            }));
        } else if ("deform".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.deform.expr").getString()));
            var deformBox = Components.textBox(Sizing.fill(100), st.deformExpression == null ? "y-=0.2" : st.deformExpression);
            deformBox.onChanged().subscribe(v -> {
                st.deformExpression = v == null || v.isBlank() ? "y-=0.2" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(deformBox));
        } else if ("feature".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.feature.id").getString()));
            var featureBox = Components.textBox(Sizing.fill(100), st.featureId == null ? "minecraft:oak" : st.featureId);
            featureBox.onChanged().subscribe(v -> {
                st.featureId = v == null || v.isBlank() ? "minecraft:oak" : v.trim();
                if ("left_brush".equals(st.activeTool)) reconfigureBrush(st);
            });
            content.child(w(featureBox));
            content.child(infoLabel(Text.translatable("gui.panel.brush.mask").getString()));
            content.child(w(maskBox));
        } else if ("draw".equals(st.brushType)) {
            content.child(infoLabel(Text.translatable("gui.panel.brush.draw.hint").getString()));
            content.child(infoLabel(Text.translatable("gui.panel.brush.pattern").getString()));
            content.child(w(matBox));
        }

        boolean armed = "left_brush".equals(st.activeTool);
        content.child(fullWidthBtn(
                Text.translatable(armed ? "gui.panel.shape.paint_on" : "gui.panel.shape.paint_off").getString(),
                b -> {
                    if ("left_brush".equals(st.activeTool)) st.deactivateActiveTool();
                    else armBrushPaint(st);
                    GhostPreviewRenderer.invalidateCache();
                    if (onRebuild != null) onRebuild.run();
                }));
        symmetrySection(content, onRebuild);
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD)));
    }

    public static void textSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.text.header").getString()));
        var textBox = Components.textBox(Sizing.fill(100), st.textToolText);
        textBox.setMaxLength(120);
        textBox.onChanged().subscribe(v -> st.textToolText = v == null ? "" : v);
        content.child(w(textBox));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.scale").getString(), 1, 6,
            Math.clamp(st.textToolScale, 1, 6), v -> st.textToolScale = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.depth").getString(), 1, 8,
            Math.clamp(st.textToolDepth, 1, 8), v -> st.textToolDepth = v));
        content.child(halfBtnRow(
            (st.textToolFloor ? "§7" : "§e▸ ") + Text.translatable("gui.panel.text.wall").getString(), b -> {
                st.textToolFloor = false;
                if (onRebuild != null) onRebuild.run();
            },
            (st.textToolFloor ? "§e▸ " : "§7") + Text.translatable("gui.panel.text.floor").getString(), b -> {
                st.textToolFloor = true;
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.text.place").getString(), b -> {
            BlockPos anchor = CommandContextHelper.getCrosshairTarget();
            if (anchor == null) {
                EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                return;
            }
            float yaw = EditorCameraManager.isActive()
                ? EditorCameraManager.getYaw(1f) : 0f;
            String facing = Direction.fromRotation(yaw).asString();
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.text(st.textToolText.replace('|', '\n'), material, st.textToolScale, st.textToolDepth,
                st.textToolFloor, facing, anchor);
        }));
    }

    public static void pathSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.path.header").getString()));
        content.child(infoLabel(Text.translatable("gui.panel.path.points", st.pathPoints.size()).getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.thickness").getString(), 0, 8,
            Math.clamp(st.pathThickness, 0, 8), v -> st.pathThickness = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.path.tension").getString(), 0, 10,
            (int) Math.round(st.pathTension * 10), v -> st.pathTension = v / 10.0));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.path.build").getString(), b -> {
                if (st.pathPoints.size() < 2) {
                    st.showToast(Text.translatable("gui.panel.path.need2").getString(), true);
                    return;
                }
                String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
                GuiEditorPackets.path(st.pathPoints, material, st.pathThickness, st.pathTension);
                st.pathPoints.clear();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.path.clear").getString(), b -> {
                st.pathPoints.clear();
                if (onRebuild != null) onRebuild.run();
            }));
        // Modelling (Axiom's): a surface through the same points instead of a line
        content.child(infoLabel(Text.translatable("gui.panel.modelling.header").getString()));
        String[] types = {"smart", "flat", "bezier", "catmull"};
        String[] typeLabels = new String[types.length];
        for (int i = 0; i < types.length; i++) {
            typeLabels[i] = (types[i].equals(st.surfaceType) ? "■ " : "□ ") + Text.translatable("gui.panel.modelling." + types[i]).getString();
        }
        content.child(optionChips(typeLabels, i -> {
            st.surfaceType = types[Math.min(i, types.length - 1)];
            if (onRebuild != null) onRebuild.run();
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.modelling.build").getString(), b -> {
            if (st.pathPoints.size() < 3) {
                st.showToast(Text.translatable("gui.panel.modelling.need3").getString(), true);
                return;
            }
            String material = st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial;
            GuiEditorPackets.surface(st.pathPoints, material, Math.max(1, st.pathThickness), st.surfaceType);
            st.pathPoints.clear();
            if (onRebuild != null) onRebuild.run();
        }));
    }

    public static void symmetrySection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.panel.sym.header").getString()));
        String on = Text.translatable("gui.panel.sym.on").getString(), off = Text.translatable("gui.panel.sym.off").getString();
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sym.axis", "X", st.mirrorX ? on : off).getString(), b -> {
                MirrorModeManager.toggleX();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sym.axis", "Z", st.mirrorZ ? on : off).getString(), b -> {
                MirrorModeManager.toggleZ();
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sym.axis", "Y", st.mirrorY ? on : off).getString(), b -> {
                MirrorModeManager.toggleY();
                if (onRebuild != null) onRebuild.run();
            },
            Text.translatable("gui.panel.sym.rotation", st.symmetryRotation == 1
                    ? Text.translatable("gui.panel.sym.off").getString() : "×" + st.symmetryRotation).getString(), b -> {
                MirrorModeManager.cycleRotation();
                if (onRebuild != null) onRebuild.run();
            }));
        content.child(fullWidthBtn(
            Text.translatable("gui.panel.sym.origin_here").getString(), b -> {
                BlockPos at = CommandBuilder.getCrosshairTarget();
                if (at == null) {
                    st.showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
                    return;
                }
                MirrorModeManager.setOrigin(at);
                st.showToast(Text.translatable("gui.panel.sym.origin_set", at.getX(), at.getY(), at.getZ()).getString(), false);
            }));
    }
}
