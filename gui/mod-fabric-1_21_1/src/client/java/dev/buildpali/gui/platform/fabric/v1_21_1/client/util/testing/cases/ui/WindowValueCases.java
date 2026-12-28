package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AliasArgCases;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness case: each window opens on the value its dock, brush or block has now, and writes it back to the same place.
 */
public final class WindowValueCases {

    private WindowValueCases() {}

    private static final List<String> problems = new ArrayList<>();
    private static String brushMaskWas, deformWas, materialWas;

    public static void add(List<Case> cases) {
        cases.add(new Case("ui.windows_show_current_values", 396,
            () -> { },
            () -> {
                MouseCases.begin();
                problems.clear();
                BlockPos r = regionMin(396);
                BlockPos signAt = r.add(8, 2, 8), chestAt = r.add(11, 2, 8);
                EditorState st = EditorState.get();
                brushMaskWas = st.brushMask;
                deformWas = st.deformExpression;
                materialWas = CurrentMaterial.get();
                MouseCases.step(4, () -> {
                    onServer(sv -> {
                        ServerWorld w = sv.getOverworld();
                        for (int x = 2; x < 5; x++) w.setBlockState(r.add(x, 1, 2), Blocks.STONE.getDefaultState());
                        w.setBlockState(chestAt, Blocks.CHEST.getDefaultState());
                        w.setBlockState(signAt, Blocks.OAK_SIGN.getDefaultState());
                        if (w.getBlockEntity(signAt) instanceof SignBlockEntity s) {
                            s.setText(s.getFrontText().withMessage(0, Text.literal("first line")), true);
                        }
                        return null;
                    }, null);
                    AliasArgCases.run("/bp mask set stone|dirt");
                    st.brushMask = "!air";
                    scr().openScreen(EditorScreenId.MASK_BUILDER.id);
                });
                MouseCases.stepUntil(2, 60, () -> shown("mask_builder.text").equals("stone | dirt"));
                MouseCases.step(4, () -> {
                    expect("mask_builder.text", "stone | dirt");
                    scr().closeOverlay(null);
                    // from the brush's options: the brush's mask, and applying leaves the global one alone
                    st.brushMask = "!air";
                    scr().openScreen("mask_builder.brush");
                });
                MouseCases.step(4, () -> {
                    expect("mask_builder.text", "!air");
                    st.brushMask = "";
                    scr().invokeAction("mask_builder.apply");
                    if (!"!air".equals(st.brushMask)) problems.add("the brush's builder wrote the brush mask " + st.brushMask);
                    scr().closeOverlay(null);
                    scr().openScreen(EditorScreenId.MASK_BUILDER.id);
                });
                MouseCases.step(10, () -> {
                    expect("mask_builder.text", "stone | dirt");
                    scr().closeOverlay(null);
                    AliasArgCases.run("/bp mask set none");
                    st.deformExpression = "y-=0.3";
                    CurrentMaterial.set("weight(3,poppy),dandelion");
                    scr().openScreen(EditorScreenId.DEFORM_STUDIO.id);
                    scr().openScreen(EditorScreenId.SCATTER_STUDIO.id);
                });
                MouseCases.step(6, () -> {
                    expect("deform.y", "y-0.3");
                    String rows = shown("scatter.rows");
                    if (!rows.equals("[poppy, dandelion] [3, 1]") && !rows.equals("[poppy, dandelion] [75, 25]")) {
                        problems.add("scatter rows " + rows);
                    }
                    st.deformExpression = "x=x+1;y=y*2";
                });
                MouseCases.step(4, () -> {
                    expect("deform.y", "y*2");
                    scr().closeOverlay(null);
                    for (int i = 1; i < 3; i++) {
                        BlockPos c = r.add(2 * i, 1, 2);
                        AliasArgCases.run("/bp selection pos" + i + " " + c.getX() + " " + c.getY() + " " + c.getZ());
                    }
                    scr().openScreen(EditorScreenId.OPERATIONS.id);
                });
                MouseCases.step(6, () -> {
                    if (!scr().isControlVisible("section.OPERATIONS")) problems.add("Replace shows no fields in the dock");
                    scr().setControlText("section.replace_from", "stone");
                    scr().setControlText("section.replace_to", "gold_block");
                    scr().invokeAction("section.replace");
                });
                MouseCases.stepUntil(6, 60, () -> bpJobs() == 0 && serverHas(r.add(4, 1, 2), "minecraft:gold_block"));
                MouseCases.step(2, () -> {
                    for (int x = 2; x < 5; x++) {
                        if (!serverHas(r.add(x, 1, 2), "minecraft:gold_block")) problems.add("not replaced at " + x);
                    }
                    lookDownAt(signAt);
                });
                MouseCases.step(4, () -> scr().openScreen(EditorScreenId.BLOCK_ENTITY_EDITOR.id));
                MouseCases.step(6, () -> {
                    expect("sign.line1", "first line");
                    scr().closeOverlay(null);
                    lookDownAt(chestAt);
                });
                MouseCases.step(4, () -> scr().openScreen(EditorScreenId.BLOCK_ENTITY_EDITOR.id));
                MouseCases.stepUntil(4, 60, () -> !shown("nbt.text").isEmpty());
                MouseCases.step(2, () -> {
                    if (shown("nbt.text").isEmpty()) problems.add("the chest's NBT did not open");
                    scr().closeOverlay(null);
                    scr().invokeAction("section.close");
                    ViewportRaycastManager.setTestRay(null, null);
                    st.brushMask = brushMaskWas;
                    st.deformExpression = deformWas;
                    CurrentMaterial.set(materialWas);
                    AliasArgCases.run(String.format("/fill %d %d %d %d %d %d air", r.getX(), r.getY(), r.getZ(), r.getX() + 11, r.getY() + 11, r.getZ() + 11));
                });
            },
            () -> { },
            MouseCases::run,
            () -> problems.isEmpty() ? "PASS masks, deform, scatter, replace, sign and NBT windows show and write the value in use"
                : "FAIL " + problems, 0));
    }

    private static void lookDownAt(BlockPos p) {
        ViewportRaycastManager.setTestRay(new Vec3d(p.getX() + 0.5, p.getY() + 2.5, p.getZ() + 0.5), new Vec3d(0, -1, 0));
    }

    private static EditorUiSurface scr() {
        return (EditorUiSurface) MC.currentScreen;
    }

    private static String shown(String id) {
        return scr().controlText(id);
    }

    private static void expect(String id, String want) {
        if (!want.equals(shown(id))) problems.add(id + " shows " + shown(id) + ", want " + want);
    }
}
