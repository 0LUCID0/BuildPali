package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.api.msg.InputException;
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
        throw new InputException("msg.parse.transform.invalid_axis_allowed", "Invalid axis: " + axis + " (allowed: " + Arrays.toString(allowed) + ")", "axis", axis, "allowed", Arrays.toString(allowed));
    }

    static int[] parseOffset(String arguments) {
        String args = requireArgs("offset", arguments, "offset requires three integers: dx,dy,dz");
        int c1 = args.indexOf(',');
        int c2 = c1 >= 0 ? args.indexOf(',', c1 + 1) : -1;
        if (c1 < 0 || c2 < 0 || args.indexOf(',', c2 + 1) >= 0) {
            throw new InputException("msg.parse.transform.offset_expects_three_comma_separated_val", "offset expects three comma-separated values");
        }
        return new int[] {
            parseInt("offset", args.substring(0, c1), "Invalid offset args: " + arguments),
            parseInt("offset", args.substring(c1 + 1, c2), "Invalid offset args: " + arguments),
            parseInt("offset", args.substring(c2 + 1), "Invalid offset args: " + arguments)
        };
    }
}