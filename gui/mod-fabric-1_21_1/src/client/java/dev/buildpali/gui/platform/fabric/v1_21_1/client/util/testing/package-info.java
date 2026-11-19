/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing</code>.
 *
 * <h2> Responsibilities</h2>
 * <p>In-game test harness and diagnostics for the Fabric editor client, driven by the
 * {@code -PeditorTestFlag} runtime flag. This code runs inside a live Minecraft client
 * (not JUnit), so it lives in the main client source set rather than {@code src/test}.</p>
 *
 * <h2> Component Groups</h2>
 * <ul>
 *   <li><strong>Runner / harness (root package):</strong> {@code MinecraftTestHarnessRunner},
 *       {@code EditorInteractionTestHarness}, {@code HarnessRegistry}, {@code HarnessCommandAudit},
 *       {@code HarnessReportWriter}, {@code Harness*} — bootstrap, execution loop, reporting, and shared fixtures.</li>
 *   <li><strong>Case suites (subpackages):</strong> {@code cases.core}, {@code cases.tools},
 *       {@code cases.ui}, {@code cases.system} — domain-grouped {@code *Cases} scenarios.</li>
 *   <li><strong>Benchmarks ({@code bench}):</strong> {@code EditSpeedBenchmark},
 *       {@code EditSpeedBenchmarkReport}, {@code Benchmark*} — edit-throughput measurement and reporting.</li>
 *   <li><strong>Diagnostics:</strong> {@code LayoutAudit} — dock/modal layout auditing
 *       ({@code -PeditorTestFlag=layout}).</li>
 * </ul>
 *
 * <p>Separated from the sibling {@code util} package, which holds production client utilities
 * ({@code GuiText}, {@code BuildPaliKeybindingManager}, {@code MacroManager}, etc.).</p>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;
