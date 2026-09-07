/**
 * Package <code>dev.buildpali.core.logic.command.alias</code>.
 *
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.logic.command.alias.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AliasMemoryStore}</strong> - Manages the in-memory storage, ownership namespaces, and permission sharing for command aliases.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>normalizeAlias()</code>, <code>registerAlias()</code>, <code>removeAlias()</code>, <code>clearAliases()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AliasParameterParser}</strong> - Handles parsing, validation, and substitution of alias parameter templates.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>substituteParameters()</code>, <code>substitutePositionalArgs()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AliasStorage}</strong> - Persistent storage for command aliases. Saves aliases to JSON file so they persist across server restarts.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>aliasName</code>, <code>commandPhrase</code>, <code>ownerId</code>, <code>ownerName</code></li>
 *       <li><strong>Key Methods:</strong> <code>save()</code>, <code>load()</code>, <code>reload()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandAliasRegistry}</strong> - Command alias system for BuildPali. Allows users to create shortcuts for full command phrases.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>type</code>, <code>rawTypeName</code>, <code>defaultValue</code></li>
 *       <li><strong>Key Methods:</strong> <code>hasDefault()</code>, <code>isCustomArg()</code>, <code>toString()</code>, <code>getName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandAliasServiceImpl}</strong> - Default implementation of CommandAliasService. Manages command aliases with in-memory storage.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>expand()</code>, <code>reload()</code>, <code>getAliases()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CustomArgRegistry}</strong> - 커스텀 argument 타입 레지스트리. 사용자가 정의한 argument 타입을 관리하고, alias에서 사용할 수 있게 함. 예시: /bp args create myBlocks pattern         - 커스텀 arg 생성 (기본 타입: pattern) /bp args va...
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>name</code>, <code>baseType</code>, <code>allowedValues</code>, <code>defaultValue</code></li>
 *       <li><strong>Key Methods:</strong> <code>hasAllowedValues()</code>, <code>isValueAllowed()</code>, <code>withValues()</code>, <code>withDefault()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.logic.command.alias;