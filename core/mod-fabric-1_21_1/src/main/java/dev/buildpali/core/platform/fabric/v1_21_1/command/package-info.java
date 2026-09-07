/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockCountEstimator}</strong> - Estimates block count based on command type and parameters. Extracted from BuildPaliCommandRegistry for modularity.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>estimate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandCategoryUtils}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>findRootBp()</code>, <code>findChild()</code>, <code>delegateSuggestions()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandConstants}</strong>
 *   </li>
 *   <li><strong>{@link CommandRegistryState}</strong> - Shared state for command registry. Extracted from BuildPaliCommandRegistry for modularity.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getAliasRegistry()</code>, <code>getConfigSupplier()</code>, <code>getHistoryService()</code>, <code>getSharedScheduler()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandServices}</strong> - Central service locator for command-related services. Independent from BuildPaliCommandRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>init()</code>, <code>getHistoryService()</code>, <code>getSharedScheduler()</code>, <code>getConfigSupplier()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandUtils}</strong> - Common utility methods for command execution. Independent from BuildPaliCommandRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>requireSelection()</code>, <code>requireCompleteSelection()</code>, <code>getPlayer()</code>, <code>getPlayerId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NavConfig}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getRaycastMax()</code>, <code>getThruMaxDist()</code>, <code>getThruAsyncThreshold()</code>, <code>getVerticalSearchDistance()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlayerNameCache}</strong> - Simple persistent cache mapping lowercase player names to UUID strings and metadata. Stored as JSON in the server config directory.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>uuid</code>, <code>lastSeenName</code>, <code>lastSeen</code></li>
 *       <li><strong>Key Methods:</strong> <code>put()</code>, <code>getUuidForName()</code>, <code>getAllEntries()</code>, <code>pruneOldEntries()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlayerWorkQueue}</strong> - Manages work queue for a player's concurrent jobs. Extracted from BuildPaliCommandRegistry for modularity.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getOrCreate()</code>, <code>get()</code>, <code>getServerActiveJobs()</code>, <code>getServerWaitingQueue()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicManagerState}</strong> - Manages schematic storage state. Independent from BuildPaliCommandRegistry.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initSchematicManager()</code>, <code>setSchematicManagerAdapter()</code>, <code>getSchematicManager()</code>, <code>getName()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SpeedEstimator}</strong> - Adaptive speed estimator using exponential moving average. Extracted from BuildPaliCommandRegistry for modularity.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>updateAndGet()</code>, <code>computeDesiredBps()</code>, <code>formatEta()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command;