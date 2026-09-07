/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.command.categories</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.command.categories.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AliasCommands}</strong> - Alias command registration - /bp alias add/list/remove/share/unshare
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ArgsCommands}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BrushCommands}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ClipCommands}</strong> - Clipboard commands with full argument support. Structure: /bp clip   ... Subcommands: - copy, cut: Copy/cut selection to clipboard - paste: Paste clipboard -...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link EditCommands}</strong> - Edit commands - operations that require a selection. Structure: /bp edit   ... All commands in this category operate on the player's current selection. Optio...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link GenCommands}</strong> - Advanced generation commands grouped under /bp gen (maze, heightmap, layers, generate, generatebiome). 📍 모든 gen 명령어는 선택적으로 마지막에 [x y z] 좌표를 받을 수 있습니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HelpCommands}</strong> - Optimized hierarchical help system with 3-level structure: Category -> SubCategory (optional) -> Commands Features: - Builder pattern for clean registration ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>showRootHelp()</code>, <code>showIncompleteCommandHelp()</code>, <code>showIncompleteSubCommandHelp()</code>, <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HelpRegistry}</strong> - Central registry for help data (categories, commands, examples). Extracted from HelpCommands to keep rendering logic lean.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>builder()</code>, <code>desc()</code>, <code>prev()</code>, <code>next()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link HistoryCommands}</strong> - History commands - unified history management for all operations. Structure: /bp history   ... Subcommands: - undo, redo: Block edit history - clear: Clear a...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link JobControlCommands}</strong> - Job control commands - manage async block editing jobs. Structure: /bp job   ... Subcommands: - status: Show current job queue status - pause [id|all]: Pause...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>handleStatus()</code>, <code>handleList()</code>, <code>handleStopAll()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link LegacyAliasCommands}</strong> - WorldEdit/FAWE style compatibility aliases using leading "//" commands. These forward to the existing /bp implementations while keeping familiar syntax.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MacroCommands}</strong> - 매크로 명령어 카테고리 명령어 시퀀스를 녹화하고 재생할 수 있습니다. 명령어: - /bp macro record   : 녹화 시작 - /bp macro stop : 녹화 중지 및 저장 - /bp macro play   : 매크로 재생 - /bp macro list : 매크로 목록 ...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ModCommandRegister}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link NavCommands}</strong> - Navigation commands - player movement utilities. Structure: /bp nav   ... Subcommands: - jumpto: Teleport to target block - thru: Pass through walls - ascend...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchemCommands}</strong> - Schematic commands. Actual load/save implementation provided by the 3dio module. materials sub-command is implemented here.
 *   </li>
 *   <li><strong>{@link SelCommands}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>getSelMode()</code>, <code>handleInteractiveClick()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShapeCommands}</strong> - Shape commands with full argument support for tab-completion. Structure: /bp shape   ... Subcommands: sphere, cylinder (cyl), pyramid, cone, torus, dome, ell...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SysCommands}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ToolCommands}</strong> - Tool commands - manage all WorldEdit-style tools. Structure: /bp tool   ... Subcommands: - none: Unbind tool from current item - info: Show tool info for cur...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link UtilCommands}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>isFastMode()</code>, <code>getPlayerLimit()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;