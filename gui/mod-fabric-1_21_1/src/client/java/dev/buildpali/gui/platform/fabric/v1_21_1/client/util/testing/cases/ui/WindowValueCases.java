package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.BlockField;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.BlockStateRows;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AliasArgCases;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.screenshot;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: a block picked, changed and mixed in the material window, and each window opens on the value its dock, brush or block has now, and writes it back to the same place.
 */
public final class WindowValueCases {

    private WindowValueCases() {}

    private static final List<String> problems = new ArrayList<>();
    private static String brushMaskWas, deformWas, materialWas;

    public static void add(List<Case> cases) {
        cases.add(materialWindow());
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

    /** One block replaced by a click, its state by another, Shift+click makes a mix, and the way back; then the same list in a mask field. */
    private static Case materialWindow() {
        return new Case("ui.one_block_grows_into_a_mix", 404,
            () -> { },
            () -> {
                MouseCases.begin();
                problems.clear();
                BlockPos r = regionMin(404);
                materialWas = CurrentMaterial.get();
                MouseCases.step(6, () -> {
                    onServer(sv -> {
                        for (BlockPos p : BlockPos.iterate(r.add(1, 1, 1), r.add(6, 4, 6))) sv.getOverworld().setBlockState(p, Blocks.STONE.getDefaultState());
                        return null;
                    }, null);
                    scr().closeOverlay(null);
                    CurrentMaterial.set("stone");
                    scr().openScreen(EditorScreenId.PATTERN.id);
                    scr().setControlText("catalog.search", "oak_stairs");
                });
                press(() -> BlockField.listedAt("oak_stairs"));
                MouseCases.step(4, () -> material("a click", "oak_stairs"));
                press(() -> BlockStateRows.valueAt("facing", "south"));
                MouseCases.step(4, () -> {
                    material("a state", "oak_stairs[facing=south]");
                    screenshot("editor-test-one-block.png");
                    scr().setControlText("catalog.search", "gold_block");
                    shift(true);
                });
                press(() -> BlockField.listedAt("gold_block"));
                MouseCases.step(4, () -> {
                    shift(false);
                    material("Shift+click", "weight(50,oak_stairs[facing=south]),weight(50,gold_block)");
                    screenshot("editor-test-mix.png");
                    scr().invokeAction("pattern.one");
                    material("one of the mix", "gold_block");
                    scr().invokeAction("pattern.mix");
                    material("back to the mix", "weight(50,oak_stairs[facing=south]),weight(50,gold_block)");
                    scr().invokeAction("pattern.one");
                    CurrentMaterial.set("hotbar()");
                    hotbar(true);
                });
                MouseCases.step(6, () -> screenshot("editor-test-hotbar.png"));
                press(() -> BlockField.hotbarSlotAt(4));
                MouseCases.step(4, () -> material("a hotbar slot", "bricks"));
                press(() -> BlockField.hotbarSlotAt(1));
                MouseCases.step(4, () -> {
                    material("a slot with a tool", "bricks");
                });
                dragTo(() -> BlockField.listedAt("gold_block"), () -> BlockField.hotbarSlotAt(7));
                MouseCases.step(6, () -> {
                    holds("a listed block dragged on", 7, "minecraft:gold_block");
                    material("dragging", "bricks");
                });
                dragTo(() -> BlockField.hotbarSlotAt(7), () -> BlockField.hotbarSlotAt(0));
                MouseCases.step(6, () -> {
                    holds("a slot dragged on another", 0, "minecraft:gold_block");
                    holds("a slot dragged on another", 7, "minecraft:stone");
                    hotbar(false);
                    CurrentMaterial.set("weight(50,existing()),weight(50,gold_block)");
                    for (int i = 0; i < 2; i++) {
                        BlockPos c = i == 0 ? r.add(1, 1, 1) : r.add(6, 4, 6);
                        AliasArgCases.run("/bp selection pos" + (i + 1) + " " + c.getX() + " " + c.getY() + " " + c.getZ());
                    }
                });
                MouseCases.step(6, () -> {
                    screenshot("editor-test-mix-kept.png");
                    GuiEditorPackets.op("set", CurrentMaterial.get());
                });
                MouseCases.stepUntil(6, 60, () -> bpJobs() == 0 && gold(r) > 0);
                MouseCases.step(4, () -> {
                    int gold = gold(r);
                    if (gold < 40 || gold > 104) problems.add("half kept, half gold gave " + gold + " of 144 gold");
                    scr().closeOverlay(null);
                    scr().setControlText("section.replace_from", "");
                    scr().openScreen(EditorScreenId.OPERATIONS.id);
                });
                press(() -> BlockField.iconAt("sec_from"));
                MouseCases.step(4, () -> BlockField.search("gold_block"));
                MouseCases.step(2, () -> screenshot("editor-test-block-field.png"));
                MouseCases.step(2, () -> shift(true));
                press(() -> BlockField.listedAt("gold_block"));
                MouseCases.step(4, () -> BlockField.search("diorite"));
                press(() -> BlockField.listedAt("diorite"));
                MouseCases.step(4, () -> {
                    shift(false);
                    expect("section.replace_from", "gold_block|diorite");
                    BlockField.search("andesite");
                });
                press(() -> BlockField.listedAt("andesite"));
                MouseCases.step(4, () -> {
                    expect("section.replace_from", "andesite");
                    scr().setControlText("section.replace_from", "");
                    scr().invokeAction("section.close");
                    CurrentMaterial.set(materialWas);
                    AliasArgCases.run(String.format("/fill %d %d %d %d %d %d air", r.getX(), r.getY(), r.getZ(), r.getX() + 11, r.getY() + 11, r.getZ() + 11));
                });
            },
            () -> { },
            MouseCases::run,
            () -> problems.isEmpty() ? "PASS a click takes a block, a state changes it, Shift+click mixes, and the same list fills a mask field"
                : "FAIL " + problems, 0);
    }

    /** Blocks turned to gold in the 6x4x6 box. */
    private static int gold(BlockPos r) {
        int n = 0;
        for (BlockPos p : BlockPos.iterate(r.add(1, 1, 1), r.add(6, 4, 6))) if (serverHas(p, "minecraft:gold_block")) n++;
        return n;
    }

    private static final java.util.List<net.minecraft.item.ItemStack> hotbarWas = new java.util.ArrayList<>();

    /** Puts a stone, a tool and bricks (slot 5) in the hotbar, or back what was there. */
    private static void hotbar(boolean filled) {
        onServer(sv -> {
            var inventory = sv.getPlayerManager().getPlayerList().get(0).getInventory();
            if (filled) {
                hotbarWas.clear();
                for (int i = 0; i < 9; i++) hotbarWas.add(inventory.getStack(i).copy());
                for (int i = 0; i < 9; i++) inventory.setStack(i, net.minecraft.item.ItemStack.EMPTY);
                inventory.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.STONE));
                inventory.setStack(1, new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_PICKAXE));
                inventory.setStack(4, new net.minecraft.item.ItemStack(net.minecraft.item.Items.BRICKS));
            } else {
                for (int i = 0; i < 9; i++) inventory.setStack(i, hotbarWas.get(i));
            }
            return null;
        }, null);
    }

    private static void material(String after, String want) {
        if (!want.equals(CurrentMaterial.get())) problems.add(after + " gave " + CurrentMaterial.get() + ", want " + want);
    }

    private static void shift(boolean down) {
        if (down) MC.currentScreen.keyPressed(GLFW.GLFW_KEY_LEFT_SHIFT, 0, GLFW.GLFW_MOD_SHIFT);
        else MC.currentScreen.keyReleased(GLFW.GLFW_KEY_LEFT_SHIFT, 0, 0);
    }

    /** The left button pressed and released on what {@code at} finds in the editor's own pixels, by real mouse events. */
    private static void press(java.util.function.Supplier<float[]> at) {
        MouseCases.step(3, () -> {
            float[] p = at.get();
            if (p == null) {
                problems.add("nothing to click at step " + MouseCases.stepIndex);
                return;
            }
            double scale = MC.getWindow().getWidth() / (double) imgui.ImGui.getIO().getDisplaySizeX();
            SelectionCases.moveCursor(p[0] * scale, p[1] * scale);
        });
        MouseCases.step(3, () -> MouseCases.button(0, true));
        MouseCases.step(3, () -> MouseCases.button(0, false));
    }

    /** A press on what {@code from} finds, the cursor moved to {@code to}, a release. */
    private static void dragTo(java.util.function.Supplier<float[]> from, java.util.function.Supplier<float[]> to) {
        MouseCases.step(3, () -> cursorTo(from.get(), from.get(), 0));
        MouseCases.step(3, () -> MouseCases.button(0, true));
        for (int i = 1; i <= 4; i++) {
            float part = i / 4f;
            MouseCases.step(3, () -> cursorTo(from.get(), to.get(), part));
        }
        MouseCases.step(3, () -> screenshot("editor-test-hotbar-drag.png"));
        MouseCases.step(3, () -> MouseCases.button(0, false));
    }

    private static void cursorTo(float[] from, float[] to, float part) {
        if (from == null || to == null) {
            problems.add("nothing to drag at step " + MouseCases.stepIndex);
            return;
        }
        double scale = MC.getWindow().getWidth() / (double) imgui.ImGui.getIO().getDisplaySizeX();
        SelectionCases.moveCursor((from[0] + (to[0] - from[0]) * part) * scale, (from[1] + (to[1] - from[1]) * part) * scale);
    }

    /** The server's hotbar, which is the one that counts. */
    private static void holds(String after, int slot, String item) {
        String there = onServer(sv -> net.minecraft.registry.Registries.ITEM.getId(
            sv.getPlayerManager().getPlayerList().get(0).getInventory().getStack(slot).getItem()).toString(), "");
        if (!item.equals(there)) problems.add(after + ": slot " + (slot + 1) + " holds " + there + ", want " + item);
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
