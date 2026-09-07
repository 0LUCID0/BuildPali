/**
 * Package <code>dev.buildpali.core.platform.fabric.v1_21_1.network</code>.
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
 * <p>Provides core components, state managers, and service contracts for dev.buildpali.core.platform.fabric.v1_21_1.network.</p>
 *
 * <h2>📋 Components, Key State & Methods</h2>
 * <ul>
 *   <li><strong>{@link BlockStateCodec}</strong> - Utility to encode/decode BlockState to an integer id suitable for network transport. Current strategy: encode the block's registry raw id and decode to the b...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>encode()</code>, <code>decode()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link BuildPaliBridge}</strong> - Fabric 플랫폼 환경의 마인크래프트 서버와 공통 웹소켓 클라이언트(CommonBridgeClient) 간 가교 역할을 수행하는 클래스.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>connect()</code>, <code>sync()</code>, <code>disconnect()</code>, <code>isConnected()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SculptActionPayload}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link SelectionCustomPayloads}</strong>
 *   </li>
 *   <li><strong>{@link SelectionPackets}</strong> - Simple packet serializers for the Visualizer protocol. Contains helpers to write/read selection and ghost-block packets using PacketByteBuf.
 *     <ul>
 *       <li><strong>Key State / Fields:</strong> <code>id</code>, <code>pos1</code>, <code>pos2</code>, <code>regionType</code></li>
 *       <li><strong>Key Methods:</strong> <code>of()</code>, <code>writeSelection()</code>, <code>readSelection()</code>, <code>writeGhostBlockMap()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VisualizerHandshakePayload}</strong> - Visualizer 핸드셰이크 커스텀 페이로드 (14 Bytes 정밀 구조체)  [패킷 필드 구성 - 총 14 Bytes] - version   : int   (4 Bytes) — 모드 프로토콜 버전 - timestamp : long  (8 Bytes) — 세션 생성 타임스탬프 -...
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link VisualizerNetworkHandler}</strong> - Server-side network helper for Visualizer protocol using CustomPayload API.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>markPlayerAsMod()</code>, <code>sendSelectionToPlayer()</code>, <code>sendGhostBlockMap()</code>, <code>clearVerification()</code></li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link WandActionPayload}</strong> - Shared network payload for wand actions. Used by both client and server for packet encoding/decoding.
 *     <ul>
 *       <li><strong>Key Methods:</strong> <code>getId()</code></li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.core.platform.fabric.v1_21_1.network;