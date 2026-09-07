/**
 * Package <code>dev.buildpali.ai.platform.fabric.v1_21_1.network</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.ai.platform.fabric.v1_21_1.network.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link AiAuditBridgeHandler}</strong>
 *   </li>
 *   <li><strong>{@link FabricBridgeConnection}</strong>
 *   </li>
 *   <li><strong>{@link FabricBuildScorer}</strong> - Fabric 환경에서 플레이어 데이터 및 블록 데이터를 수집하여 점수를 계산하는 PlatformBuildScorer의 Fabric 전용 구현체.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>calculateScores()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link RedBridge}</strong>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.network;