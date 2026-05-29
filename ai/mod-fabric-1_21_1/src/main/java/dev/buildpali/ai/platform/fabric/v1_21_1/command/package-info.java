/**
 * {{dev.buildpali.ai.platform.fabric.v1_21_1.command}}
 *
 * <h2>📦 AI Command Module (Brigadier Routing & Handlers)</h2>
 * <p><strong>Minecraft Fabric command system integration</strong> | Java 21 | Brigadier + LLM orchestration
 *
 * <h2>🏗️ Architecture (Phase 8 Refactored)</h2>
 *
 * <h3>Main Components</h3>
 * <ul>
 * <li><strong>AiCommandExecutor</strong> (~1,400 lines) — Brigadier command registration + thin delegates
 * <li><strong>ModuleCommands</strong> — Module/pipeline/prompt management commands
 * <li><strong>support/</strong> — Shared utilities & logic extraction
 * <li><strong>handlers/</strong> — Feature-specific command groups
 * </ul>
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>support/</strong> (~1,500 lines total)
 *   <ul>
 *   <li><code>AiTextSupport.java</code> — Message formatting (time of day, progress, ground level)
 *   <li><code>AiContextSupport.java</code> — Context building for LLM (locale, chat history, player selection, anchor resolution)
 *   <li><code>AiCommandRunner.java</code> — Command execution pipeline (7 stages) + PlayerWorkQueue interface
 *   <li><code>AiStructureSupport.java</code> — Structure analysis (StructureInfo container, symmetry, pattern detection)
 *   <li><code>LocalModelCache.java</code> — Ollama model cache + Brigadier suggestion provider
 *   <li><code>AiPromptSupport.java</code> — Prompt parsing & generation (8 parser/builder methods + large verbatim blocks)
 *   </ul>
 * <li><strong>handlers/</strong> (~800 lines total)
 *   <ul>
 *   <li><code>AiAgentHandler.java</code> — 6 methods: status / approve / chat / agent / select / agentWithPrompt
 *   <li><code>AiConfigHandler.java</code> — 14 config management methods
 *   <li><code>AiHistoryHandler.java</code> — 6 history interaction methods
 *   <li><code>AiPlanHandler.java</code> — Plan execution + analysis (9 executePlan* variants, extractor, large-direct executor)
 *   </ul>
 * </ul>
 *
 * <h3>📊 Line Count Evolution (Refactoring Progress)</h3>
 * <table>
 * <tr><th>Phase</th><th>AiCommandExecutor</th><th>Reduction</th></tr>
 * <tr><td>Initial</td><td>3,550 lines</td><td>—</td></tr>
 * <tr><td>Phase 4</td><td>~3,160 lines</td><td>-11%</td></tr>
 * <tr><td>Phase 5</td><td>~2,860 lines</td><td>-19%</td></tr>
 * <tr><td>Phase 6</td><td>~2,650 lines</td><td>-25%</td></tr>
 * <tr><td>Phase 7</td><td>~1,990 lines</td><td>-44%</td></tr>
 * <tr><td>Phase 8 (Current)</td><td><strong>1,406 lines</strong></td><td><strong>-60%</strong></td></tr>
 * </table>
 *
 * <h3>🎯 Design Strategy</h3>
 * <ul>
 * <li><strong>Single Entry Point</strong> — Brigadier register() lambda tree (400 lines) stays in AiCommandExecutor for Minecraft compatibility
 * <li><strong>Thin Delegates</strong> — 30+ wrapper methods route to handlers/support (minimizes external call breakage)
 * <li><strong>Pure Logic in Modules</strong> — All business logic moved to support/ and handlers/
 * <li><strong>Staged Growth</strong> — Support classes extracted in phases, then consolidated into handlers
 * </ul>
 *
 * <h3>⚙️ Key Classes</h3>
 * <ul>
 * <li><code>AiCommandExecutor</code> — Brigadier router + thin delegate factory
 * <li><code>ModuleCommands</code> — Module management (enable/disable/list)
 * <li><code>AiContextSupport</code> — LLM prompt context builder
 * <li><code>AiPromptSupport</code> — Prompt template & parsing
 * <li><code>AiStructureSupport</code> — Structure analysis adapter
 * <li><code>AiCommandRunner</code> — Multi-step execution pipeline
 * <li><code>AiAgentHandler</code> — Agent status & chat commands
 * <li><code>AiPlanHandler</code> — Plan execution orchestrator
 * <li><code>AiConfigHandler</code> — Configuration management
 * <li><code>AiHistoryHandler</code> — Command history tracking
 * </ul>
 *
 * <h3>📈 Next Refactoring Steps</h3>
 * <ol>
 * <li>Move <code>executePlan*</code> (9 methods, ~700 lines) → AiPlanHandler body
 * <li>Move <code>extractGoalFromPrompt</code> & <code>executePlanLargeDirectly</code> → AiPlanHandler
 * <li>Move <code>executeAnalyzeTree</code> → dedicated handler or AiAgentHandler
 * <li>Remove all thin delegates (keep register() + 5-10 core routing methods)
 * <li><strong>Target:</strong> AiCommandExecutor < 500 lines (pure Brigadier registration)
 * </ol>
 *
 * <h3>🔗 Related Documentation</h3>
 * <ul>
 * <li>See <code>ai/logic/package-info.java</code> for AI business logic architecture
 * <li>Build verification: <code>./gradlew :ai:logic:build :ai:mod-fabric-1_21_1:compileJava</code>
 * <li>Last verified: Phase 8 (4/18/2026) — ✅ BUILD SUCCESSFUL (0 new errors)
 * </ul>
 *
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.command;

