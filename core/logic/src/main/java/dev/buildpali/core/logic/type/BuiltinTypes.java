package dev.buildpali.core.logic.type;

import dev.buildpali.api.type.BasicTypes;
import dev.buildpali.api.type.TypeRegistry;
import dev.buildpali.api.type.ValueType;
import java.util.regex.Pattern;

/**
 * The types BuildPali ships beyond the basic ones, registered once into the shared registry so every reader sees the
 * same set; only types the command designs keep are here (the direction, axis, point, and keyword sets).
 *
 * <p>Pattern and mask accept by shape only (one word, brackets and quotes balanced): reading them needs block names,
 * which are bound at execution ({@code MaskBinding}), so a slot never asks the world while words are assigned.
 */
public final class BuiltinTypes {

    private BuiltinTypes() {}

    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-fA-F]+(-[0-9a-fA-F]+){4}");
    private static final Pattern SELECTOR = Pattern.compile("@[aenprs](\\[.*])?");
    private static final Pattern POINT_WORD = Pattern.compile("me|aim|pos1|pos2");
    private static final Pattern COORDS = Pattern.compile("([~^]?-?[0-9.]*)\\s+([~^]?-?[0-9.]*)\\s+([~^]?-?[0-9.]*)");
    private static final Pattern ID_TEXT = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    /** What to place: a block, a mix or a pattern function ({@code stone}, {@code stone,dirt}, {@code noise(...)}). */
    public static final ValueType PATTERN = new Shaped("pattern");

    /** Where to apply: a mask ({@code stone|dirt}, {@code !air}, {@code y(64..128)}). */
    public static final ValueType MASK = new Shaped("mask");

    /** A player name or a vanilla selector ({@code Steve}, {@code @s}); whether the player is online is checked later. */
    public static final ValueType PLAYER = new BasicTypes.Simple("player", BasicTypes.WORD) {
        @Override public boolean accepts(String text) {
            return text != null && (PLAYER_NAME.matcher(text).matches() || SELECTOR.matcher(text).matches());
        }
        @Override protected Object read(String text) { return text; }
    };

    /** Entities: a vanilla selector ({@code @e[type=block_display]}), a UUID or a player name. */
    public static final ValueType ENTITIES = new BasicTypes.Simple("entities", BasicTypes.WORD) {
        @Override public boolean accepts(String text) {
            return text != null && (PLAYER_NAME.matcher(text).matches() || SELECTOR.matcher(text).matches() || UUID_TEXT.matcher(text).matches());
        }
        @Override protected Object read(String text) { return text; }
    };

    /** A block position: {@code me}, {@code aim}, {@code pos1}, {@code pos2} or coordinates ({@code 10 64 -3}, {@code ~ ~1 ~}). */
    public static final ValueType POINT = new BasicTypes.Simple("point", BasicTypes.STRING) {
        @Override public boolean accepts(String text) {
            return text != null && (POINT_WORD.matcher(text).matches() || COORDS.matcher(text.trim()).matches());
        }
        @Override protected Object read(String text) { return text.trim(); }
    };

    /** A namespaced id ({@code minecraft:stone}, {@code oak_log}). */
    public static final ValueType ID = new BasicTypes.Simple("id", BasicTypes.WORD) {
        @Override public boolean accepts(String text) { return text != null && ID_TEXT.matcher(text).matches(); }
        @Override protected Object read(String text) { return text; }
    };

    /** A number expression ({@code 2*pi}, {@code sqrt(16)}); checked by the expression parser when it runs. */
    public static final ValueType EXPRESSION = new BasicTypes.Simple("expression", BasicTypes.STRING) {
        @Override public boolean accepts(String text) { return text != null && !text.trim().isEmpty(); }
        @Override protected Object read(String text) { return text; }
    };

    /** A command's {@code name=value} options and flags ({@code seed=4 -h}); read against what the command declares. */
    public static final ValueType OPTIONS = new BasicTypes.Simple("options", BasicTypes.STRING) {
        @Override public boolean accepts(String text) { return text != null; }
        @Override protected Object read(String text) { return text; }
    };

    private static volatile TypeRegistry shared;

    /** The registry with the basic and built-in types; built on first use and shared. */
    public static TypeRegistry registry() {
        TypeRegistry r = shared;
        if (r == null) {
            synchronized (BuiltinTypes.class) {
                r = shared;
                if (r == null) {
                    r = TypeRegistry.withBasics();
                    r.register(PATTERN);
                    r.register(MASK);
                    r.register(PLAYER);
                    r.register(ENTITIES);
                    r.register(POINT);
                    r.register(ID);
                    r.register(EXPRESSION);
                    r.register(OPTIONS);
                    r.register(Direction.SET);
                    r.register(Axis.SET);
                    r.register(dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.SET);
                    r.register(dev.buildpali.core.logic.edit.NoiseKind.SET);
                    shared = r;
                }
            }
        }
        return r;
    }

    /** One word whose quotes and ( ) [ ] { } are balanced; the value is the text, read later by its own parser. */
    private static final class Shaped extends BasicTypes.Simple {
        Shaped(String name) {
            super(name, BasicTypes.WORD);
        }

        @Override public boolean accepts(String text) {
            if (!BasicTypes.WORD.accepts(text)) return false;
            int depth = 0;
            boolean quoted = false;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '\'') quoted = !quoted;
                else if (quoted) continue;
                else if (c == '(' || c == '[' || c == '{') depth++;
                else if (c == ')' || c == ']' || c == '}') {
                    if (--depth < 0) return false;
                }
            }
            return depth == 0 && !quoted;
        }

        @Override protected Object read(String text) { return text; }
    }
}
