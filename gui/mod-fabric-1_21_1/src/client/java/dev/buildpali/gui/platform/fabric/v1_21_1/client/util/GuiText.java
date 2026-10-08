package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Language;

import java.util.IllegalFormatException;
import java.util.Locale;

/**
 * GUI text whose translation formats numbers: {@code %d}, {@code %,d} (1,000,000), {@code %.1f}.
 * <p>
 * Vanilla's {@code Text.translatable} knows only {@code %s}: any other specifier throws inside it, and the text shows its
 * raw pattern. Every GUI string written with {@code %d} read "%d블록", "Region: %d×%d×%d (%,d)", "Pos1 → %d, %d, %d".
 * This formats the current language's pattern with Java's formatter instead (Locale.ROOT: 1,000,000 and 1.5 whatever the
 * machine's locale), and falls back to {@code Text.translatable} if the pattern doesn't format.
 */
public final class GuiText {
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
     * Whether {@code s} has a character the game's 8-pixel Latin font doesn't draw (Hangul, CJK, symbols such as ⌛ or
     * ⚙), so it comes from the unicode font: 16-pixel glyphs drawn at 8, which keep their strokes only at even pixel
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
            return Text.literal(String.format(Locale.ROOT, pattern, plain));
        } catch (IllegalFormatException e) {
            return Text.translatable(key, args);
        }
    }
}
