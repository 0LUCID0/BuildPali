package dev.buildpali.core.logic.edit.pattern;
import java.util.Collections;


import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.edit.pattern.PatternRegistry;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.registry.AbstractStringRegistry;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Locale;

/**
 * Thread-safe lookup of named patterns by id, seeded with built-ins, that also suggests ids for a typed prefix.
 */
public class PatternRegistryImpl extends AbstractStringRegistry<Pattern> implements PatternRegistry {

    public PatternRegistryImpl() {
        // Register built-in patterns
        registerDefaults();
    }

    private void registerDefaults() {
        // Register default patterns
        // Avoid creating SingleBlockPattern with null (would NPE at runtime). Use DefaultPattern as safe placeholder.
        put("block", new DefaultPattern());
        put("default_pattern", new DefaultPattern());
        put("checkerboard", new CheckerboardPattern());
        // Add more patterns as needed
    }

    @Override
    public synchronized void register(Pattern pattern) {
        Objects.requireNonNull(pattern, "pattern");
        put(pattern.getId(), pattern);
    }

    @Override
    public synchronized void unregister(String id) {
        Objects.requireNonNull(id, "id");
        remove(id);
    }

    @Override
    public synchronized Optional<Pattern> get(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(getValue(id));
    }

    @Override
    public synchronized Collection<Pattern> getAll() {
        return Collections.unmodifiableCollection(valuesSnapshot());
    }

    public List<String> suggestPattern(String input) {
        if (input == null) input = "";
        final String q = input.toLowerCase(Locale.ROOT);
        return keysSnapshot().stream()
            .filter(id -> id.toLowerCase(Locale.ROOT).startsWith(q))
            .sorted()
            .collect(Collectors.toList());
    }

    public synchronized Collection<String> getIds() {
        return keysSnapshot();
    }

    // Default simple pattern: returns the current block (no-op)
    public static class DefaultPattern implements Pattern {
        @Override
        public String getId() {
            return "default_pattern";
        }

        @Override
        public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
            // default: return current block unchanged
            return currentBlock;
        }
    }

    // Checkerboard example pattern
    public static class CheckerboardPattern implements Pattern {
        @Override
        public String getId() {
            return "checkerboard";
        }

        @Override
        public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
            if (pos == null) return currentBlock;
            int sum = pos.getX() + pos.getY() + pos.getZ();
            // If even, return currentBlock; otherwise return currentBlock as well (placeholder)
            // Real implementation should return a different block depending on pattern.
            return currentBlock;
        }
    }

    // ParsedPattern that resolves a block via provided resolver
    public static class ParsedPattern implements Pattern {
        private final String patternString;
        private final Function<String, Block> blockResolver;

        public ParsedPattern(String patternString, Function<String, Block> blockResolver) {
            this.patternString = Objects.requireNonNull(patternString, "patternString");
            this.blockResolver = Objects.requireNonNull(blockResolver, "blockResolver");
        }

        @Override
        public String getId() {
            return patternString;
        }

        @Override
        public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
            Block b = blockResolver.apply(patternString);
            return b == null ? currentBlock : b;
        }
    }

}
