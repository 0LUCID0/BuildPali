package dev.buildpali.core.platform.fabric.v1_21_1.world;

import java.util.function.UnaryOperator;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rotates and mirrors block states with Minecraft's own per-block rules
 * ({@link BlockState#rotate}, {@link BlockState#mirror}) — the same ones structure
 * blocks use. The hand-written rules in {@link ClipboardTransform} only know
 * facing/axis/rotation, so rails, fences, walls, panes, vines, mushroom faces and
 * redstone came out of a rotate or flip pointing the old way.
 *
 * <p>Minecraft has no vertical mirror, so Y flips keep the hand rules, as do blocks
 * the registry doesn't know.</p>
 */
public final class MinecraftStateTransformer implements ClipboardTransform.StateTransformer {

    public static final MinecraftStateTransformer INSTANCE = new MinecraftStateTransformer();

    private MinecraftStateTransformer() {}

    @Override
    public String rotate(String blockState, ClipboardTransform.Rotation rotation) {
        BlockState state = parse(blockState);
        if (state == null) return ClipboardTransform.DEFAULT_STATES.rotate(blockState, rotation);
        return format(state.rotate(toMinecraft(rotation)));
    }

    /**
     * About X or Z: the turned properties ({@link ClipboardTransform#rotateAboutHorizontal}) if the block takes every one
     * of them; otherwise the block as it was (stairs can't face up: they keep their facing, as WorldEdit leaves them).
     */
    @Override
    public String rotate(String blockState, ClipboardTransform.RotationAxis axis, ClipboardTransform.Rotation rotation) {
        if (axis == ClipboardTransform.RotationAxis.Y) return rotate(blockState, rotation);
        String turned = ClipboardTransform.rotateAboutHorizontal(blockState, axis, rotation);
        if (turned.equals(blockState)) return blockState;
        BlockState state = parse(turned);
        if (state == null) return blockState;
        Map<String, String> wanted = new HashMap<>();
        int open = turned.indexOf('[');
        if (open >= 0) {
            for (String kv : turned.substring(open + 1, turned.length() - 1).split(",")) {
                int eq = kv.indexOf('=');
                if (eq > 0) wanted.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
        }
        Map<String, String> got = FabricBlockStates.propertiesOf(state);
        for (Map.Entry<String, String> e : wanted.entrySet()) {
            if (got.containsKey(e.getKey()) && !e.getValue().equals(got.get(e.getKey()))) return blockState;
        }
        return format(state);
    }

    @Override
    public String flip(String blockState, ClipboardTransform.FlipAxis axis) {
        BlockState state = axis == ClipboardTransform.FlipAxis.Y ? null : parse(blockState);
        if (state == null) return ClipboardTransform.DEFAULT_STATES.flip(blockState, axis);
        return format(mirror(state, axis));
    }

    private static final Map<BlockState, BlockState> UPSIDE_DOWN = new ConcurrentHashMap<>();

    /** The clipboard's mirror for a resolved material. Cache the string-based Y rule once per immutable game state. */
    static BlockState mirror(BlockState state, ClipboardTransform.FlipAxis axis) {
        return switch (axis) {
            case X -> state.mirror(BlockMirror.FRONT_BACK);
            case Z -> state.mirror(BlockMirror.LEFT_RIGHT);
            case Y -> UPSIDE_DOWN.computeIfAbsent(state, original -> {
                String before = format(original);
                String after = ClipboardTransform.DEFAULT_STATES.flip(before, axis);
                BlockState flipped = before.equals(after) ? original : parse(after);
                return flipped == null ? original : flipped;
            });
        };
    }

    /** {@code block} turned about the vertical axis, with its data. */
    public Block rotate(Block block, ClipboardTransform.Rotation rotation) {
        return change(block, state -> state.rotate(toMinecraft(rotation)));
    }

    /** {@code block} with its state changed by {@code change} and its data kept; as it is when it isn't known or nothing changes. */
    public static Block change(Block block, UnaryOperator<BlockState> change) {
        Identifier id = Identifier.tryParse(block.getId());
        if (id == null || !Registries.BLOCK.containsId(id)) return block;
        BlockState was = FabricBlockStates.withProperties(Registries.BLOCK.get(id).getDefaultState(), block.getProperties());
        BlockState now = change.apply(was);
        if (now == was) return block;
        Block out = block;
        for (Map.Entry<String, String> e : FabricBlockStates.propertiesOf(now).entrySet()) out = out.withProperty(e.getKey(), e.getValue());
        return out;
    }

    /** Clockwise as seen from above, matching ClipboardTransform's position rotation (east -> south). */
    public static BlockRotation toMinecraft(ClipboardTransform.Rotation rotation) {
        switch (rotation) {
            case CW_90:  return BlockRotation.CLOCKWISE_90;
            case CW_180: return BlockRotation.CLOCKWISE_180;
            case CW_270: return BlockRotation.COUNTERCLOCKWISE_90;
            default:     return BlockRotation.NONE;
        }
    }

    /** "id[k=v,...]" -> state, or null when the id isn't a registered block. */
    public static BlockState parse(String blockState) {
        int open = blockState.indexOf('[');
        String id = open < 0 ? blockState : blockState.substring(0, open);
        Identifier ident = Identifier.tryParse(id);
        if (ident == null || !Registries.BLOCK.containsId(ident)) return null;
        Map<String, String> props = new HashMap<>();
        if (open >= 0 && blockState.endsWith("]")) {
            for (String kv : blockState.substring(open + 1, blockState.length() - 1).split(",")) {
                int eq = kv.indexOf('=');
                if (eq > 0) props.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
        }
        return FabricBlockStates.withProperties(Registries.BLOCK.get(ident).getDefaultState(), props);
    }

    private static String format(BlockState state) {
        return FabricBlockStates.toStateString(state);
    }
}
