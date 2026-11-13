package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.Map;
import java.util.Locale;

/**
 * FastAsyncWorldEdit's {@code #typeswap[from][to]} (also #ts, #swaptype): each block's id with
 * {@code from} changed to {@code to}, its state kept — {@code #typeswap[oak][spruce]} turns oak
 * stairs into spruce stairs facing the same way. A list ({@code oak,birch} or {@code oak|birch})
 * swaps any of them. A block whose new id isn't a block stays as it is.
 */
public class TypeSwapPattern implements Pattern {

    private final String from;
    private final String to;
    private final java.util.regex.Pattern any;
    private final PatternParser.BlockResolver resolver;

    public TypeSwapPattern(String from, String to, PatternParser.BlockResolver resolver) {
        this.from = from.trim().toLowerCase(Locale.ROOT);
        this.to = to.trim().toLowerCase(Locale.ROOT);
        this.any = this.from.contains(",") || this.from.contains("|")
            ? java.util.regex.Pattern.compile(this.from.replace(",", "|")) : null;
        this.resolver = resolver;
    }

    @Override
    public String getId() {
        return "typeswap";
    }

    @Override
    public boolean readsCurrentBlock() {
        return true;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (currentBlock == null || currentBlock.getId() == null) return null;
        String id = currentBlock.getId();
        String swapped = any != null ? any.matcher(id).replaceAll(to) : id.replace(from, to);
        if (swapped.equals(id) || !PlatformBlockInfo.get().blockExists(PlatformBlockInfo.namespaced(swapped))) return null;
        Block b;
        try {
            b = resolver.resolve(swapped);
        } catch (RuntimeException e) {
            return null;
        }
        if (b == null) return null;
        Map<String, String> props = currentBlock.getProperties();
        if (props != null) {
            for (Map.Entry<String, String> p : props.entrySet()) {
                try {
                    b = b.withProperty(p.getKey(), p.getValue());
                } catch (RuntimeException ignored) {
                    // the new block hasn't that property: it keeps its own
                }
            }
        }
        return b;
    }

    @Override
    public String toString() {
        return "#typeswap[" + from + "][" + to + "]";
    }
}
