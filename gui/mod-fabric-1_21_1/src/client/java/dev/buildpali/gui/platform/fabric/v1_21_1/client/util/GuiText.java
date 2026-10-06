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
