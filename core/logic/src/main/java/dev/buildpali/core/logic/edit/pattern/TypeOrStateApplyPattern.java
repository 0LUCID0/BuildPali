package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * WorldEdit's {@code ^} patterns, which change what is there instead of replacing it:
 * <ul>
 *   <li>{@code ^spruce_stairs} — the type changes, the state (facing, half...) stays;</li>
 *   <li>{@code ^[facing=north]} — those properties change, the type stays;</li>
 *   <li>{@code ^spruce_stairs[facing=north]} — both.</li>
 * </ul>
 * Properties the new type doesn't have are dropped when the block is placed. With no
 * block to work from (air, or no world) there is nothing to change: the result is the
 * current block, which an edit session skips.
 */
public final class TypeOrStateApplyPattern implements Pattern {

    private final Block type;                      // null = keep the current type
    private final Map<String, String> properties;

    public TypeOrStateApplyPattern(Block type, Map<String, String> properties) {
        this.type = type;
        this.properties = Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }

    @Override
    public String getId() {
        return "type_or_state_apply";
    }

    @Override
    public boolean readsCurrentBlock() {
        return true;   // it changes what is there
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (currentBlock == null || isAir(currentBlock.getId())) {
            return currentBlock;
        }
        Block out;
        if (type != null) {
            out = type;
            for (Map.Entry<String, String> p : currentBlock.getProperties().entrySet()) {
                out = out.withProperty(p.getKey(), p.getValue());
            }
        } else {
            out = currentBlock;
        }
        for (Map.Entry<String, String> p : properties.entrySet()) {
            out = out.withProperty(p.getKey(), p.getValue());
        }
        return out;
    }

    private static boolean isAir(String id) {
        return id == null || id.endsWith(":air") || id.equals("air") || id.endsWith("cave_air") || id.endsWith("void_air");
    }

    @Override
    public String toString() {
        return "^" + (type == null ? "" : type.getId()) + (properties.isEmpty() ? "" : properties.toString());
    }
}
