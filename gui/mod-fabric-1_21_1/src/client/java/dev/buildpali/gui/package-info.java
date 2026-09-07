/**
 * Package <code>dev.buildpali.gui</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link GuiManager}</strong> - Central manager for BuildPali GUI system.  메인 화면을 BuildPaliOwoMainScreen (BaseOwoScreen 기반)으로 교체. 기존 BuildPaliCommandScreen 은 하위 호환성 유지를 위해 보존. 레거시 BuildPali...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>initialize()</code>, <code>getInstance()</code>, <code>openMainGui()</code>, <code>closeGui()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui;