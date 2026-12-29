package dev.buildpali.api.platform;

/**
 * Permission checks for the extension modules, answered by the core, which installs its checker at start and keeps the
 * answers for a moment (a command tree asks for the same node many times).
 */
public final class PermissionUtil {
    private PermissionUtil() {}

    /** Answers whether a command source has a permission node; {@code fallbackLevel} is the OP level used without an answer. */
    public interface Checker {
        boolean hasPermission(Object source, String node, int fallbackLevel);
    }

    private static volatile Checker checker;

    /** Called once by the core of the running platform. */
    public static void install(Checker c) {
        checker = c;
    }

    /** False while no core has installed a checker. */
    public static boolean hasPermission(Object source, String node, int fallbackLevel) {
        Checker c = checker;
        return source != null && c != null && c.hasPermission(source, node, fallbackLevel);
    }
}
