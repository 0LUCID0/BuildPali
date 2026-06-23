/**
 * {{dev.buildpali.ai.logic}}
 *
 * <h2>📦 AI Logic Module</h2>
 * <p><strong>Pure AI business logic (no Minecraft deps)</strong> | Java 8+ | LLM integration layer
 *
 * <h3>📁 Sub-packages</h3>
 * <ul>
 * <li><strong>advanced/</strong> - Advanced AI algorithms (planning, reasoning, reflection)
 * <li><strong>analysis/</strong> - Structure analysis (symmetry, patterns, material classification)
 *   <ul>
 *   <li>evaluation/ - Build quality scoring & bias-free rating system
 *   </ul>
 * <li><strong>analytics/</strong> - Metrics collection & performance tracking
 * <li><strong>cache/</strong> - LLM response cache, model metadata caching
 * <li><strong>collection/</strong> - Data collection for training & evaluation
 * <li><strong>context/</strong> - Context building (world state, player history, goals)
 * <li><strong>execution/</strong> - AI plan execution engine & multi-step command runner
 * <li><strong>feedback/</strong> - Feedback collection & quality improvement loops
 * <li><strong>global/</strong> - Global AI state, session management
 * <li><strong>metrics/</strong> - Monitoring & observability (latency, token usage, build quality)
 * <li><strong>optimization/</strong> - Prompt optimization, hyperparameter tuning
 * <li><strong>pipeline/</strong> - AI build pipeline stages (terrain → structure → detail)
 *   <ul>
 *   <li>schema/ - building generation model contracts & DTOs
 *   </ul>
 * <li><strong>prompt/</strong> - Prompt templates, parsing, generation strategies
 * <li><strong>simulation/</strong> - Simulation environment for testing designs before building
 * </ul>
 *
 * <h3>🎯 Purpose</h3>
 * <p>Core AI algorithms & LLM integration independent of Minecraft. Enables:
 * - Plan generation from natural language
 * - Structure analysis & pattern recognition
 * - Quality evaluation & bias-free scoring
 * - Training data collection
 * - Performance optimization</p>
 *
 * <h3>⚙️ Key Classes</h3>
 * <ul>
 * <li><code>BuildPaliAiExtension</code> — Mod entry point for AI subsystem
 * <li><code>AiPlan</code> — Multi-stage AI execution plan
 * <li><code>StructureAnalyzer</code> — Pattern & symmetry detection
 * <li><code>BuildQualityEvaluator</code> — Bias-free scoring system
 * <li><code>PromptBuilder</code> — Context → LLM prompt conversion
 * <li><code>PipelineExecutor</code> — Stage-by-stage plan execution
 * </ul>
 *
 */
package dev.buildpali.ai.logic;

