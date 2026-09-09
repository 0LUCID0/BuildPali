package dev.buildpali.api.command.model;

import dev.buildpali.api.command.syntax.ArgType;

import java.util.Objects;

/**
 * Specification for a command argument.
 */
public final class ArgumentSpec {
    private final String name;
    private final ArgType type;
    private final boolean required;
    private final Object defaultValue;

    public ArgumentSpec(String name, ArgType type, boolean required, Object defaultValue) {
        this.name = name;
        this.type = type;
        this.required = required;
        this.defaultValue = defaultValue;
    }

    public String name() {
        return name;
    }

    public ArgType type() {
        return type;
    }

    public boolean required() {
        return required;
    }

    public Object defaultValue() {
        return defaultValue;
    }

    public String getName() {
        return name;
    }

    public ArgType getType() {
        return type;
    }

    public boolean isRequired() {
        return required;
    }

    public Object getDefaultValue() {
        return defaultValue;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ArgumentSpec)) return false;
        ArgumentSpec other = (ArgumentSpec) obj;
        return Objects.equals(name, other.name) &&
               Objects.equals(type, other.type) &&
               required == other.required &&
               Objects.equals(defaultValue, other.defaultValue);
    }

    @Override
    public int hashCode() {
        int result = name != null ? name.hashCode() : 0;
        result = 31 * result + (type != null ? type.hashCode() : 0);
        result = 31 * result + (required ? 1231 : 1237);
        result = 31 * result + (defaultValue != null ? defaultValue.hashCode() : 0);
        return result;
    }
}

