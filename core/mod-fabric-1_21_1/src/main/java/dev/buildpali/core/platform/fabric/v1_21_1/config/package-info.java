/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.config</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.config.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliConfig}</strong> - Configuration class for BuildPali. Manages all settings for the mod.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getWandItemId()</code>, <code>setWandItemId()</code>, <code>getRayTraceDistance()</code>, <code>isIncludeFluids()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliConfigLoader}</strong> - Loads and persists BuildPali configuration from JSON.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>load()</code>, <code>save()</code>, <code>getConfigPath()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ConfigManager}</strong> - Manages loading and saving of server and player configurations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initialize()</code>, <code>getServerConfig()</code>, <code>loadServerConfig()</code>, <code>saveServerConfig()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link PlayerConfig}</strong> - Per-player configuration for BuildPali. Each player can customize these settings independently. Saved to: config/buildpali/players/{uuid}.json
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getWandItemId()</code>, <code>setWandItemId()</code>, <code>getWandRayDistance()</code>, <code>setWandRayDistance()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ServerConfig}</strong> - Server-wide configuration for BuildPali. These settings affect all players and require admin privileges to modify. Saved to: config/buildpali-server.json
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getTickTimeBudgetMs()</code>, <code>setTickTimeBudgetMs()</code>, <code>getMaxConcurrentJobs()</code>, <code>setMaxConcurrentJobs()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.config;