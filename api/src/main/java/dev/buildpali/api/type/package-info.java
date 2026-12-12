/**
 * The one type registry that command arguments, alias declarations, user functions, the GUI and AI tool schemas read.
 * Owns the type contract (accepts, parse, suggestions, parent) and type expressions such as {@code integer(1..64)}.
 * Entry points: {@link dev.buildpali.api.type.TypeRegistry} and {@link dev.buildpali.api.type.ValueType}; the
 * built-in types that need core parsers are registered by core:logic.
 */
package dev.buildpali.api.type;
