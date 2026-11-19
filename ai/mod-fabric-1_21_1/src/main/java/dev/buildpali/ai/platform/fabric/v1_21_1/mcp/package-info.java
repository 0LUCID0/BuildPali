/**
 * Package {@code dev.buildpali.ai.platform.fabric.v1_21_1.mcp}.
 *
 * <h2>Information Hierarchy</h2>
 * <ul>
 *   <li><strong>Level 1 (Markdown):</strong> Refer to {@code docs/guides/ai/MCP_SERVER_DESIGN.md} for MCP v1 design details.</li>
 *   <li><strong>Level 2 (Package-Info):</strong> Runtime adapters bridging {@code ai:logic} MCP server components to Fabric 1.21.1.</li>
 *   <li><strong>Level 3 (Comments/Javadoc):</strong> Navigate into individual components for thread-safety and reflection fallback details.</li>
 * </ul>
 *
 * <h2>Responsibilities</h2>
 * <p>Provides world access, core SPI bridging, ghost block preview delivery, and lifecycle orchestration for the local MCP HTTP JSON-RPC server.</p>
 *
 * <h2>Components, Key State &amp; Methods</h2>
 * <ul>
 *   <li><strong>{@link FabricMcpWorldAccess}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> {@code getBlock()}, {@code setBlock()}, {@code getWorldName()}, {@code flush()}</li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FabricMcpCoreServices}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> {@code getSelection()}, {@code getClipboard()}, {@code getHistoryService()}, {@code getCommandRegistry()}</li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FabricMcpService}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> {@code start()}, {@code stop()}, {@code approveProposal()}, {@code applyProposal()}, {@code discardProposal()}</li>
 *     </ul>
 *   </li>
 *   <li><strong>{@link FabricMcpGhostBridge}</strong>
 *     <ul>
 *       <li><strong>Key Methods:</strong> {@code sendProposalPreview()}, {@code clearProposalPreview()}, {@code toGhostBlockMap()}</li>
 *     </ul>
 *   </li>
 * </ul>
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;
