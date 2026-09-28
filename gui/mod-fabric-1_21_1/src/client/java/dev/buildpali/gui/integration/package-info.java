/**
 * Package <code>dev.buildpali.gui.integration</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.integration.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BrushCommandHelper}</strong> - Handles brush and terrain sculpt commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendTerrainBrushCommand()</code>, <code>sendTerrainApplyCommand()</code>, <code>sendTerrainGenerateCommand()</code>, <code>sendBrushCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandBuilder}</strong> - the GUI commands outside any one domain (AI prompt, fast mode, limit, sculpt); domain commands are sent from their own *CommandHelper.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCrosshairTarget()</code>, <code>sendCommand()</code>, <code>sendShapeCommand()</code>, <code>buildShapeCommandString()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link CommandContextHelper}</strong> - Shared context and transport utility for client-side command dispatching.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getCrosshairTarget()</code>, <code>crosshairCoords()</code>, <code>sanitizeCommandToken()</code>, <code>sendCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditCommandHelper}</strong> - Handles region edit, fill, mask, and block mutation commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendFillCommand()</code>, <code>sendReplaceCommand()</code>, <code>sendOverlayCommand()</code>, <code>sendNaturalizeCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GenCommandHelper}</strong> - Handles procedural generation commands (trees, ores, noise, heightmaps, caves, mazes, biomes).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendGenTreeCommand()</code>, <code>sendGenOreCommand()</code>, <code>sendGenNoiseCommand()</code>, <code>sendGenHeightmapCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionCommandHelper}</strong> - Handles selection manipulation, coordinates, and boolean selection operations.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendWandCommand()</code>, <code>sendExpandCommand()</code>, <code>sendContractCommand()</code>, <code>sendClearSelectionCommand()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeCommandHelper}</strong> - Handles generation and dispatching of 3D geometric shape commands.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>sendShapeCommand()</code>, <code>buildShapeCommandString()</code>, <code>sendHollowShapeCommand()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.integration;