/**
 * Package {@code dev.buildpali.ai.logic.mcp}.
 *
 * <p>Pure-Java 8 BuildPali MCP v1 tool server adapter over {@link dev.buildpali.api.spi.CoreServices}:</p>
 * <ul>
 *   <li>{@link dev.buildpali.ai.logic.mcp.McpToolServer} - JSON-RPC 2.0 tool dispatcher with permission, volume, proposal/approval, and session history isolation.</li>
 *   <li>{@link dev.buildpali.ai.logic.mcp.McpSchemaGenerator} - Versioned v1 tool schema generator and {@link dev.buildpali.api.command.model.CommandSpec} adapter.</li>
 *   <li>{@link dev.buildpali.ai.logic.mcp.McpHttpServer} - Local loopback-only Streamable HTTP transport with bearer token authentication.</li>
 * </ul>
 */
package dev.buildpali.ai.logic.mcp;
