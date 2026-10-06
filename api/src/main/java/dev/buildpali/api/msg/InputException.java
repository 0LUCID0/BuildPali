package dev.buildpali.api.msg;

/**
 * Something the player typed was refused (a mask, a pattern, an expression, a size). It carries a lang key and its named
 * values so the platform can show it in the player's language; {@link #getMessage()} is the English text, for logs.
 * A value may itself be an exception: the platform shows that one translated too.
 */
public class InputException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final String key;
    private final Object[] args;

    /**
     * @param key     the lang key
     * @param english the English sentence (what getMessage() returns)
     * @param args    the key's named values: name, value, name, value, ...
     */
    public InputException(String key, String english, Object... args) {
        super(english);
        this.key = key;
        this.args = args == null ? new Object[0] : args;
    }

    /** This exception with {@code cause} set, for a throw statement. */
    public InputException withCause(Throwable cause) {
        initCause(cause);
        return this;
    }

    public String getKey() {
        return key;
    }

    public Object[] getArgs() {
        return args.clone();
    }
}
