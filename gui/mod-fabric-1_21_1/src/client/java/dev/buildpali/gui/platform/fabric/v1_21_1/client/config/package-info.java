/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.config</code>.
 *
 * <h2>🧭 Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/STRUCTURE.md} and module {@code README.md} for macro architecture.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> High-level role, key components, state, and methods listed below.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual {@link ...} components for micro implementation details.</li>
 * </ul>
 *
 * <h2>📦 Responsibilities</h2>
 * <p>Provides client configuration persistence and disk serialization services for editor settings and keybindings.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link EditorConfigPersistenceManager}</strong> - Manages JSON serialization/deserialization for EditorSettingsState and keybindings.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>saveSettings()</code>, <code>autoSaveSettings()</code>, <code>loadSettings()</code>, <code>resetSettings()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.config;