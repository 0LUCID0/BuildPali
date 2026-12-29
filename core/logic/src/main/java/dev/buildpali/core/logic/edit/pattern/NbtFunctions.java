package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.command.syntax.QuotedLiteral;
import dev.buildpali.api.command.syntax.ValueTemplate;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.expression.ExpressionParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads the pattern functions that put blocks with data: {@code nbt(block,'SNBT',i=1..20)} and {@code sign(block,'text',...)}.
 *
 * <p>The quoted text is a {@link ValueTemplate}; ranges give one block per number (per combination, like nested loops), and the pattern around the function
 * decides where each goes. What a player may write is decided later, where the data reaches the world
 * ({@link dev.buildpali.core.logic.blockentity.BlockEntityPolicy}).</p>
 */
final class NbtFunctions {

    private static final int SIGN_LINES = 4;

    private NbtFunctions() {}

    static boolean isFunction(String name) {
        String fn = name.toLowerCase(Locale.ROOT);
        return fn.equals("nbt") || fn.equals("sign");
    }

    /** The blocks a call stands for, one per combination of its ranges, the last changing fastest; one without a range. */
    static List<Pattern> patterns(String name, String argsText, String token, PatternParser.BlockResolver r) {
        String fn = name.toLowerCase(Locale.ROOT);
        List<String> args = MaskParser.splitTop(argsText, ',', false);
        int texts = args.size();
        while (texts > 2 && isRange(args.get(texts - 1))) texts--;
        List<String> declared = args.subList(texts, args.size());
        if (declared.size() == 1 && declared.get(0).trim().startsWith("where=")) throw PatternFunctions.usage(fn, token);
        args = args.subList(0, texts);
        boolean sign = fn.equals("sign");
        if (args.size() < 2 || args.size() > (sign ? 1 + SIGN_LINES : 2)) throw PatternFunctions.usage(fn, token);
        String block = args.get(0).trim();
        List<String> templates = new ArrayList<>();
        for (String arg : args.subList(1, args.size())) templates.add(unquoted(fn, block, arg.trim(), token));

        List<String> ranges = new ArrayList<>();
        Map<String, String> choices = new LinkedHashMap<>();
        for (String declaration : declared) {
            int eq = declaration.indexOf('=');
            String namePart = declaration.substring(0, eq).trim();
            String value = declaration.substring(eq + 1).trim();
            if (!namePart.equals("where") && PositionChoices.isChoice(value)) {
                ValueTemplate.requireFree(namePart);
                if (choices.put(namePart, value) != null) throw duplicate(namePart);
            } else {
                ranges.add(declaration);
            }
        }
        List<ValueTemplate.Scope> scopes = ranges.isEmpty() ? Collections.singletonList(PositionChoices.EMPTY)
            : ValueTemplate.combinations(ranges, PositionChoices.EMPTY, ExpressionParser.VALUES);
        List<Pattern> out = new ArrayList<>();
        int count = 0;
        for (ValueTemplate.Scope scope : scopes) {
            List<ValueTemplate.Scope> variants = Collections.singletonList(scope);
            for (Map.Entry<String, String> choice : choices.entrySet()) {
                if (scope.names().contains(choice.getKey())) throw duplicate(choice.getKey());
                List<ValueTemplate.Scope> next = new ArrayList<>();
                for (ValueTemplate.Scope variant : variants) {
                    List<String> options = PositionChoices.values(choice.getValue(), variant);
                    PositionChoices.requireRoom(1, count + next.size() + options.size(), token);
                    for (String option : options) next.add(ValueTemplate.inside(variant, choice.getKey(), option));
                }
                variants = next;
            }
            List<Block> blocks = new ArrayList<>();
            for (ValueTemplate.Scope variant : variants) {
                List<String> values = new ArrayList<>();
                for (String text : templates) values.add(ValueTemplate.fill(text, variant, ExpressionParser.VALUES));
                String data = sign ? signData(values) : values.get(0).trim();
                if (!data.startsWith("{") || !data.endsWith("}")) throw PatternFunctions.usage(fn, token);
                Block b = r.resolve(block + data);
                if (b == null) throw new InputException("msg.parse.pattern.unknown_block", "Unknown block: " + block, "block", block);
                PlatformBlockInfo.get().requireDataFits(b);
                blocks.add(b);
            }
            count += blocks.size();
            out.add(blocks.size() == 1 ? new SingleBlockPattern(blocks.get(0)) : new RandomPattern(blocks));
        }
        return out;
    }

    private static InputException duplicate(String name) {
        return new InputException("msg.parse.template.taken_name", "The name " + name + " already has a meaning", "name", name);
    }

    private static boolean isRange(String arg) {
        String a = arg.trim();
        return !a.startsWith("'") && !a.startsWith("{") && a.indexOf('=') > 0;
    }

    /** The text in {@code '...'}, a doubled apostrophe single; SNBT without quotes is shown with them. */
    private static String unquoted(String fn, String block, String arg, String token) {
        if (arg.startsWith("'") && QuotedLiteral.quotedEnd(arg, 0) == arg.length()) {
            return arg.substring(1, arg.length() - 1).replace("''", "'");
        }
        if (fn.equals("nbt") && arg.startsWith("{")) {
            String fixed = "nbt(" + block + "," + quoted(arg) + ")";
            throw new InputException("msg.parse.pattern.nbt_needs_quotes",
                "Write the data in quotes: " + fixed, "fixed", fixed);
        }
        throw PatternFunctions.usage(fn, token);
    }

    private static String quoted(String text) {
        return "'" + text.replace("'", "''") + "'";
    }

    /** A sign's front: each line a text component, the missing ones empty. */
    private static String signData(List<String> lines) {
        StringBuilder out = new StringBuilder("{front_text:{messages:[");
        for (int i = 0; i < SIGN_LINES; i++) {
            if (i > 0) out.append(',');
            String json = "{\"text\":\"" + escaped(i < lines.size() ? lines.get(i) : "", '"') + "\"}";
            out.append('\'').append(escaped(json, '\'')).append('\'');
        }
        return out.append("]}}").toString();
    }

    private static String escaped(String text, char quote) {
        return text.replace("\\", "\\\\").replace(String.valueOf(quote), "\\" + quote);
    }

    /** {@code block} as a pattern that gives it again: its id, its state and, as {@code nbt(...)}, its data. */
    static String text(Block block) {
        StringBuilder out = new StringBuilder(block.getId());
        Map<String, String> state = block.getProperties();
        if (state != null && !state.isEmpty()) {
            out.append('[');
            for (Map.Entry<String, String> e : new TreeMap<>(state).entrySet()) {
                if (out.charAt(out.length() - 1) != '[') out.append(',');
                out.append(e.getKey()).append('=').append(e.getValue());
            }
            out.append(']');
        }
        String data = block.getDataKey();
        if (data == null || data.isEmpty()) return out.toString();
        return "nbt(" + out + "," + quoted(data.replace("$", "$$")) + ")";
    }
}
