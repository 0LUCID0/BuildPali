/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BuildPaliCoreFabricMod}</strong> - BuildPali Core Fabric Mod Initializer 순수 모드 진입점 및 시스템 조율자로 경량화되었습니다. 세부 도메인은 ServerSelectionCoordinator, ServerSculptHandler, ServerPreflightManager, ServerC...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getPlayerSelections()</code>, <code>getPlayerSelection()</code>, <code>setPlayerPos1()</code>, <code>setPlayerPos2()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliCoreInitializer}</strong> - Initializes BuildPali Core with Fabric-specific implementations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initialize()</code>, <code>isInitialized()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1;