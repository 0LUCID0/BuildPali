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
 *       <li><strong>Key Methods:</strong> <code>hasDefault()</code>, <code>toString()</code>, <code>getName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandAliasServiceImpl}</strong> - Default implementation of CommandAliasService. Manages command aliases with in-memory storage.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>expand()</code>, <code>reload()</code>, <code>getAliases()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AliasArgs}</strong> - 별칭 템플릿을 입력한 인자로 채우는 단 한 곳. 두 실행 경로(/이름, /bp 이름)가 같은 함수를 쓴다. 이름/타입/기본값, 이름 붙인 인자(name=value), 위치 인자({0}), 상황 값({@pos} 등), 따옴표 인자, 누락·초과·타입 오류와 사용법 문자열.</li>
 * </ul>
 */
package dev.buildpali.core.logic.command.alias;