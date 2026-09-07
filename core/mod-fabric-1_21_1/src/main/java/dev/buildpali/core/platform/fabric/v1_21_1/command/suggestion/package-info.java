/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockSuggestionProvider}</strong> - 명령어 자동완성 제공자 - 모든 블록 (vanilla & modded) 지원
 *   </li>
 *   <li><strong>{@link PatternSuggestionProvider}</strong> - WorldEdit-style pattern suggestion provider. Supports patterns like: - minecraft:stone (full namespace) - custommod:block (modded blocks) - minecraft:stone,m...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPercentageSuggestions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SmartCompletionService}</strong> - Smart tab-completion helpers for BuildPali patterns. - Percentage "filler" suggestions (integer percentages) - Fuzzy block search + ranking + hierarchical co...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPercentageSuggestions()</code>, <code>getBlockRanker()</code>, <code>compare()</code>, <code>fuzzyBlockSuggestions()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion;