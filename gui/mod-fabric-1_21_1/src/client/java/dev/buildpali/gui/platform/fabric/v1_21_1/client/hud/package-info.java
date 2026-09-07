/**
 * Package <code>dev.buildpali.gui.platform.fabric.v1_21_1.client.hud</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.gui.platform.fabric.v1_21_1.client.hud.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link EditorHudRenderer}</strong> - 게임 HUD 오버레이 렌더러.  표시 내용     선택 영역 크기 / Pos1·Pos2 / 블록 수   미러 모드 활성 표시   스포이드 모드 표시   토스트 알림 (명령 결과 피드백)
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>render()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicProgressHud}</strong> - HUD overlay showing schematic verification progress (top-right corner).
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>register()</code>, <code>setVisible()</code>, <code>isVisible()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SchematicProgressTracker}</strong> - Tracks schematic verification progress in real time.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>missing</code></li>
 *       <li><strong>Key Methods:</strong> <code>completionPercent()</code>, <code>isComplete()</code>, <code>getProgress()</code>, <code>invalidate()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link ShortcutHudRenderer}</strong> - 게임 화면 단축키 HUD 오버레이.  GUI가 닫혀 있을 때 화면 좌측 하단에 BuildPali 단축키를 표시한다. Axiom의 "tool hint" 기능과 동일한 UX.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>render()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.gui.platform.fabric.v1_21_1.client.hud;