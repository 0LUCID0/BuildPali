package dev.buildpali.core.logic.command.syntax;

/**
 * A command's options that cannot be read, carrying a language key and the word at fault so the player sees which
 * part to fix.
 */
public final class OptionException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String key;
    private final String word;

    public OptionException(String key, String word) {
        super(key + ": " + word);
        this.key = key;
        this.word = word;
    }

    /** Language key under {@code msg.option.}, e.g. {@code unknown_name}. */
    public String key() {
        return key;
    }

    /** The word, letter or name that was wrong. */
    public String word() {
        return word;
    }
}
