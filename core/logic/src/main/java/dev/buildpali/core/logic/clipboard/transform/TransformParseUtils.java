package dev.buildpali.core.logic.clipboard.transform;

import java.util.Arrays;
import java.util.Locale;

/**
 * Common parsing helpers for clipboard transform parsers.
 */
final class TransformParseUtils {

    private TransformParseUtils() {}

    static boolean isBlank(String raw) {
        return raw == null || raw.trim().isEmpty();
    }

    static String requireArgs(String transformName, String arguments, String message) {
        if (isBlank(arguments)) {
            throw new IllegalArgumentException(message);
        }
        return arguments.trim();
    }

    static int parseInt(String transformName, String raw, String errorMessage) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(errorMessage);
        }
    }

    static int parsePositiveInt(String transformName, String raw, int minValue, String errorMessage) {
        int value = parseInt(transformName, raw, errorMessage);
        if (value < minValue) {
            throw new IllegalArgumentException(errorMessage);
        }
        return value;
    }

    static int parseRequiredInt(String transformName, String arguments, String requiredMessage,
                                String invalidMessage) {
        String args = requireArgs(transformName, arguments, requiredMessage);
        return parseInt(transformName, args, invalidMessage);
    }

    static int parseRequiredPositiveInt(String transformName, String arguments, int minValue,
                                        String requiredMessage, String invalidMessage) {
        String args = requireArgs(transformName, arguments, requiredMessage);
        return parsePositiveInt(transformName, args, minValue, invalidMessage);
    }

    static String parseAxis(String arguments, String defaultAxis, String... allowed) {
        if (isBlank(arguments)) {
            return defaultAxis;
        }
        String axis = arguments.trim().toLowerCase(Locale.ROOT);
        for (String candidate : allowed) {
            if (candidate.equals(axis)) {
                return axis;
            }
        }
        throw new IllegalArgumentException(
            "Invalid axis: " + axis + " (allowed: " + Arrays.toString(allowed) + ")");
    }

    static int[] parseOffset(String arguments) {
        String args = requireArgs("offset", arguments, "offset requires three integers: dx,dy,dz");
        String[] parts = args.split(",");
        if (parts.length != 3) {
            throw new IllegalArgumentException("offset expects three comma-separated values");
        }
        return new int[] {
            parseInt("offset", parts[0], "Invalid offset args: " + arguments),
            parseInt("offset", parts[1], "Invalid offset args: " + arguments),
            parseInt("offset", parts[2], "Invalid offset args: " + arguments)
        };
    }
}