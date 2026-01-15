package dev.buildpali.core.logic.command.parser;

import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.syntax.ArgType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Parses command arguments based on ArgumentSpec definitions.
 */
public class CommandArgumentParser {

    private final List<ArgumentSpec> specs;

    public CommandArgumentParser(List<ArgumentSpec> specs) {
        this.specs = Objects.requireNonNull(specs, "specs");
    }

    /**
     * Parse raw string arguments into typed values.
     * @param rawArgs array of raw argument strings
     * @return map of argument name to parsed value
     */
    public Map<String, Object> parse(String[] rawArgs) {
        Map<String, Object> parsed = new HashMap<>();
        int index = 0;
        for (ArgumentSpec spec : specs) {
            String raw = index < rawArgs.length ? rawArgs[index] : null;
            if (raw == null) {
                if (spec.isRequired()) {
                    throw new IllegalArgumentException("Missing required argument: " + spec.getName());
                }
                if (spec.getDefaultValue() != null) {
                    raw = String.valueOf(spec.getDefaultValue());
                } else {
                    index++;
                    continue;
                }
            }
            ArgType type = spec.getType();
            Object value = parseByType(type, raw);
            parsed.put(spec.getName(), value);
            index++;
        }
        return parsed;
    }

    private Object parseByType(ArgType type, String raw) {
        switch (type) {
            case STRING:
            case RAW_REST:
                return raw;
            case INT:
                return Integer.parseInt(raw);
            case DOUBLE:
                return Double.parseDouble(raw);
            case BOOLEAN:
                String lowerValue = raw.toLowerCase();
                switch (lowerValue) {
                    case "true":
                    case "yes":
                    case "y":
                    case "1":
                        return true;
                    case "false":
                    case "no":
                    case "n":
                    case "0":
                        return false;
                    default:
                        throw new IllegalArgumentException("Invalid boolean value: " + raw);
                }
            default:
                return raw; // TODO: hook into ArgType registry when available
        }
    }
}
