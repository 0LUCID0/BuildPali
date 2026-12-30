package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockStateText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/** Takes a block of the world as the material, with its state: the one place every eyedropper click and key goes through. */
public final class BlockEyedropper {

    private BlockEyedropper() {}

    /** The block at {@code pos} becomes the material and what click-replace puts; the text it was taken as. */
    public static String pick(MinecraftClient client, BlockPos pos) {
        String block = textOf(client.world.getBlockState(pos));
        EditorState.get().clickReplaceMaterial = block;
        CurrentMaterial.set(block);
        return block;
    }

    /**
     * {@code state} as a pattern: its id without {@code minecraft:} and the states that differ from the block's
     * default, which is what the pattern window writes too ("oak_stairs[facing=east]", plain "stone").
     */
    static String textOf(BlockState state) {
        String text = BlockStateText.id(Registries.BLOCK.getId(state.getBlock()).toString());
        BlockState usual = state.getBlock().getDefaultState();
        for (Property<?> property : state.getProperties()) {
            if (!state.get(property).equals(usual.get(property))) {
                text = BlockStateText.with(text, property.getName(), valueName(state, property));
            }
        }
        return text;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
        return property.name(state.get(property));
    }

    /** The key while the eyedropper is on: takes the block looked at and switches the eyedropper off. */
    public static void pickLookedAt() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            client.player.sendMessage(Text.translatable("gui.eyedrop.no_block"), true);
            return;
        }
        client.player.sendMessage(Text.translatable("gui.eyedrop.selected", pick(client, hit.getBlockPos())), true);
        EditorState.get().eyedropperActive = false;
    }

    /** 스포이드 모드 토글 */
    public static void toggleMode() {
        EditorState f = EditorState.get();
        f.eyedropperActive = !f.eyedropperActive;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(
                Text.translatable(f.eyedropperActive ? "gui.eyedrop.toggle_on" : "gui.eyedrop.toggle_off"), true);
    }
}
