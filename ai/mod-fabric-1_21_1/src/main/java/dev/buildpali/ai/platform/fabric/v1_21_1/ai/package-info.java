/**
 * Package <code>dev.buildpali.ai.platform.fabric.v1_21_1.ai</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.platform.fabric.v1_21_1.ai.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiCommandHistory}</strong> - AI-specific command history manager. Tracks commands executed by AI so users can undo/redo AI changes.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>command</code>, <code>timestamp</code>, <code>description</code></li>
 *       <li><strong>Key Methods:</strong> <code>getFormattedTime()</code>, <code>toString()</code>, <code>record()</code>, <code>peekUndo()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiConfig}</strong> - Configuration for the AI bridge. Supports both OpenAI API and local LLM (Ollama, LM Studio, etc.)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getOpenAiApiKey()</code>, <code>setOpenAiApiKey()</code>, <code>getModel()</code>, <code>setModel()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiConfigLoader}</strong> - Loads AI config from disk (config/buildpali/ai/config.json).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>load()</code>, <code>save()</code>, <code>getConfigPath()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiResponse}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>rawMessage()</code>, <code>commands()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiRuntime}</strong> - Holds AI config, sessions, and pending executions.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getConfig()</code>, <code>reload()</code>, <code>saveConfig()</code>, <code>getLoader()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiService}</strong> - Minimal OpenAI/local LLM chat client for generating BuildPali commands.
 *   </li>
 *   <li><strong>{@link AiSession}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>addUserMessage()</code>, <code>addAssistantMessage()</code>, <code>snapshot()</code>, <code>clear()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiSessionMessage}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>role()</code>, <code>content()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStrategySnapshotReader}</strong> - Reads strategy snapshot JSONL data and computes recent trend metrics.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>rows</code>, <code>averageSuccessRate</code>, <code>averageReward</code>, <code>averageP95LatencyMs</code></li>
 *       <li><strong>Key Methods:</strong> <code>readRecentTrend()</code>, <code>empty()</code>, <code>hasData()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiStrategySnapshotWriter}</strong> - Appends strategy runtime snapshots to a JSONL file.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getOutputFile()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClarificationManager}</strong> - Manages pending clarification suggestions for each player
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>storeSuggestions()</code>, <code>getOriginalPrompt()</code>, <code>clearSuggestions()</code>, <code>hasPendingSuggestions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlanState}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>get()</code>, <code>fromNbt()</code>, <code>writeNbt()</code>, <code>hasPlan()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PromptClarification}</strong> - Handles ambiguous prompt detection and suggestion generation
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code>, <code>getTitle()</code>, <code>getDescription()</code>, <code>getRefinedPrompt()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.ai;