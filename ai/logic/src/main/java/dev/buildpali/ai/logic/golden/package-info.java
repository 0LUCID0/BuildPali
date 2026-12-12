/**
 * The "intent → command" golden set: natural-language build requests with the {@code /bp} commands that answer them,
 * so the AI's first-try success can be measured the same way before and after the command redesign (ROADMAP 1.5, 5.5).
 *
 * <p>Boundary: data, loading and scoring only; it never calls a model or runs a command. The measuring runner lives
 * in the platform module, which owns the prompt and the live command tree. Entry classes: {@link
 * dev.buildpali.ai.logic.golden.GoldenSet} (load) and {@link dev.buildpali.ai.logic.golden.GoldenScorer} (score).</p>
 */
package dev.buildpali.ai.logic.golden;
