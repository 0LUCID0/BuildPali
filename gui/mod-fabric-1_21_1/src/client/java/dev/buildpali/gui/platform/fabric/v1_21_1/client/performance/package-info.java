/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.performance</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link EventBatcher}</strong> - 이벤트 배칭 시스템 짧은 시간 내 발생하는 이벤트를 그룹화하여 배치 처리함으로써 불필요한 처리를 줄이고 성능을 개선합니다.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>type</code>, <code>priority</code>, <code>handler</code>, <code>timestamp</code></li>
 *       <li><strong>Key Methods:</strong> <code>addEvent()</code>, <code>processBatch()</code>, <code>processHighPriority()</code>, <code>getQueueSize()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link InputLatencyMonitor}</strong> - 입력 지연 측정 도구 사용자 입력부터 화면 반영까지의 시간을 측정하여 UI 반응성을 모니터링합니다.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>recordInput()</code>, <code>recordRender()</code>, <code>getAverageLatency()</code>, <code>getMinLatency()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link MemoryProfiler}</strong> - 메모리 프로파일링 모듈 힙 메모리 사용량, GC 이벤트, 메모리 누수를 추적
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>update()</code>, <code>getUsedMemory()</code>, <code>getUsedMemoryMB()</code>, <code>getTotalMemoryMB()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RenderingPerformanceMonitor}</strong> - 렌더링 성능 모니터링 모듈 FPS, 드로우 콜, 렌더링 시간 등을 추적하여 병목 지점 식별
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>startFrame()</code>, <code>endFrame()</code>, <code>recordDrawCall()</code>, <code>recordDrawCalls()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.performance;