package dev.buildpali.core.logic.command.syntax;

import dev.buildpali.api.command.syntax.ArgType;
import java.util.EnumMap;
import java.util.Map;

/**
 * Registry for argument type enums (ArgType is an enum, not a generic class).
 */
public class ArgTypeRegistry {

    private final Map<ArgType, ArgType> registry = new EnumMap<>(ArgType.class);

    public ArgTypeRegistry() {
        for (ArgType type : ArgType.values()) {
            registry.put(type, type);
        }
    }

    public ArgType get(ArgType type) {
        return registry.get(type);
    }
}
