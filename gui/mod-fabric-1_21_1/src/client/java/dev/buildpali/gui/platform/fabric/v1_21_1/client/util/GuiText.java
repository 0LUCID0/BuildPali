package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Language;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GUI text whose translation formats numbers: {@code %d}, {@code %,d} (1,000,000 or configured notation), {@code %.1f}.
 * <p>
 * Vanilla's {@code Text.translatable} knows only {@code %s}: any other specifier throws inside it, and the text shows its
 * raw pattern. Every GUI string written with {@code %d} read "%d블록", "Region: %d×%d×%d (%,d)", "Pos1 → %d, %d, %d".
 * This formats the current language's pattern with Java's formatter instead (Locale.ROOT: 1,000,000 and 1.5 whatever the
 * machine's locale), routing {@code %,d} through {@link LargeNumberFormatter}, and falls back to {@code Text.translatable}
 * if the pattern doesn't format.
 */
public final class GuiText {
    private static final Pattern FORMAT_SPECIFIER =
        Pattern.compile("%%|%(\\d+\\$)?([-#+ 0,(<]*)(\\d+)?(\\.\\d+)?([a-zA-Z])");

    private GuiText() {}

    /**
     * A stored label as it is shown: a lang key, with "|"-separated values when a number goes in ("gui.x.name|3"),
     * translated; anything else (a name the player typed) as it is.
     */
    public static String label(String stored) {
        if (stored == null) return "";
        int bar = stored.indexOf('|');
        String key = bar < 0 ? stored : stored.substring(0, bar);
        if (!Language.getInstance().hasTranslation(key)) return stored;
        Object[] values = bar < 0 ? new Object[0] : stored.substring(bar + 1).split("\\|");
        return tr(key, values).getString();
    }

    /**
     * Whether {@code s} has a character the game's 8-pixel Latin font doesn't draw (Hangul, CJK, symbols such as  or
     * ), so it comes from the unicode font: 16-pixel glyphs drawn at 8, which keep their strokes only at even pixel
     * sizes (GUI scale 2 or 4 at 1×; never at 0.75×: 시간 drew as 시긴 at scale 2, the bench.text_lab shots).
     */
    public static boolean needsUnicodeFont(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x0250) return true;   // past Latin Extended-B: the Latin bitmaps end there
        }
        return false;
    }

    public static MutableText tr(String key, Object... args) {
        String pattern = Language.getInstance().get(key);
        Object[] plain = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            plain[i] = args[i] instanceof Text t ? t.getString() : args[i];   // a Text's own words, not its toString()
        }
        try {
            if (plain.length > 0 && pattern.indexOf(',') >= 0 && pattern.indexOf('d') >= 0) {
                List<Object> outArgs = new ArrayList<>(Arrays.asList(plain));
                StringBuilder outPat = new StringBuilder();
                Matcher m = FORMAT_SPECIFIER.matcher(pattern);
                int nextArgIdx = 0;
                int lastArgIdx = -1;
                boolean rewritten = false;
                while (m.find()) {
                    String full = m.group(0);
                    if ("%%".equals(full)) {
                        continue;
                    }
                    String pos = m.group(1);
                    String flags = m.group(2) != null ? m.group(2) : "";
                    String width = m.group(3) != null ? m.group(3) : "";
                    String prec = m.group(4) != null ? m.group(4) : "";
                    String conv = m.group(5);
                    if ("n".equals(conv) || "N".equals(conv)) {
                        continue;
                    }
                    int argIdx;
                    if (flags.indexOf('<') >= 0) {
                        argIdx = lastArgIdx;
                    } else if (pos != null && !pos.isEmpty()) {
                        argIdx = Integer.parseInt(pos.substring(0, pos.length() - 1)) - 1;
                    } else {
                        argIdx = nextArgIdx++;
                    }
                    lastArgIdx = argIdx;
                    if (flags.indexOf(',') >= 0 && "d".equals(conv)
                        && argIdx >= 0 && argIdx < plain.length && plain[argIdx] instanceof Number num) {
                        outArgs.add(LargeNumberFormatter.format(num.longValue()));
                        m.appendReplacement(outPat, Matcher.quoteReplacement("%" + outArgs.size() + "$s"));
                        rewritten = true;
                    } else if ((pos == null || pos.isEmpty()) && argIdx >= 0) {
                        String cleanFlags = flags.replace("<", "");
                        m.appendReplacement(outPat, Matcher.quoteReplacement(
                            "%" + (argIdx + 1) + "$" + cleanFlags + width + prec + conv));
                    }
                }
                if (rewritten) {
                    m.appendTail(outPat);
                    return Text.literal(String.format(Locale.ROOT, outPat.toString(), outArgs.toArray()));
                }
            }
            return Text.literal(String.format(Locale.ROOT, pattern, plain));
        } catch (IllegalFormatException e) {
            return Text.translatable(key, args);
        }
    }
}
