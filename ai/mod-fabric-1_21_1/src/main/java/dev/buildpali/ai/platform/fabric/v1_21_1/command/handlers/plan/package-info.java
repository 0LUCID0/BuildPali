/**
 * Package <code>dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiPlanMultiStepHandler}</strong> - Handles multi-step plan generation, execution, advancing, feedback, and status inspection.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>large()</code>, <code>executeCurrentStep()</code>, <code>nextStep()</code>, <code>status()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link AiPlanPresentationHelper}</strong> - Helper for formatting and displaying plan messages, summaries, and step parsing.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>apiMissing()</code>, <code>extractGoalFromPrompt()</code>, <code>parsePlanIntoSteps()</code>, <code>buildPlanStartPrompt()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.command.handlers.plan;