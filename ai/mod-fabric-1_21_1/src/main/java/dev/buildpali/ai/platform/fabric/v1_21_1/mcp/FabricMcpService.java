package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.api.spi.CoreServices;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpHttpServer;
import dev.buildpali.ai.logic.mcp.McpProposalStore;
import dev.buildpali.ai.logic.mcp.McpServerConfig;
import dev.buildpali.ai.logic.mcp.McpTokenManager;
import dev.buildpali.ai.logic.mcp.McpToolServer;
import dev.buildpali.ai.logic.mcp.McpWorldAccess;
import dev.buildpali.api.command.model.CommandSpec;
import net.minecraft.server.world.ServerWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Runtime lifecycle manager for the BuildPali Fabric MCP v1 HTTP JSON-RPC server.
 */
public class FabricMcpService {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai-mcp");

    public static final String HEADER_PLAYER = "X-BuildPali-Player";
    public static final String HEADER_SESSION = "X-BuildPali-Session";
    public static final String DEFAULT_PLAYER_ID = "mcp-operator";
    public static final String DEFAULT_SESSION_ID = "mcp-http-session";

    private final Path tokenFile;
    private final Path traceFile;
    private final CoreServices coreServices;
    private final FabricMcpWorldAccess worldAccess;
    private final FabricMcpGhostBridge ghostBridge;
    private final McpToolServer toolServer;

    private volatile ServerWorld activeWorld;
    private McpServerConfig config;
    private McpTokenManager tokenManager;
    private McpHttpServer httpServer;

    public FabricMcpService(Path configRoot) {
        this(configRoot, new FabricMcpGhostBridge(), new FabricMcpCoreServices());
    }

    FabricMcpService(Path configRoot, FabricMcpGhostBridge ghostBridge, CoreServices coreServices) {
        Objects.requireNonNull(configRoot, "configRoot");
        Path mcpDir = configRoot.resolve("mcp");
        this.tokenFile = mcpDir.resolve("mcp-token.txt");
        this.traceFile = mcpDir.resolve("mcp-trace.jsonl");
        this.config = buildConfig(McpServerConfig.DEFAULT_PORT);
        this.coreServices = Objects.requireNonNull(coreServices, "coreServices");
        this.worldAccess = new FabricMcpWorldAccess(() -> activeWorld);
        this.ghostBridge = Objects.requireNonNull(ghostBridge, "ghostBridge");
        this.toolServer = new McpToolServer(coreServices, worldAccess, config);
        this.toolServer.getProposalStore().setChangeListener(this::onProposalChanged);
    }

    public void setActiveWorld(ServerWorld world) {
        this.activeWorld = world;
    }

    public ServerWorld getActiveWorld() {
        return activeWorld;
    }

    public CoreServices getCoreServices() {
        return coreServices;
    }

    public McpWorldAccess getWorldAccess() {
        return worldAccess;
    }

    public McpToolServer getToolServer() {
        return toolServer;
    }

    public McpProposalStore getProposalStore() {
        return toolServer.getProposalStore();
    }

    public Path getTokenFile() {
        return tokenFile;
    }

    public Path getTraceFile() {
        return traceFile;
    }

    public boolean isTraceEnabled() {
        return toolServer.getTraceRecorder().isEnabled();
    }

    public void setTraceEnabled(boolean enabled) {
        toolServer.getTraceRecorder().setEnabled(enabled);
    }

    public int getTraceEntryCount() {
        return toolServer.getTraceRecorder().readEntries().size();
    }

    public synchronized boolean isRunning() {
        return httpServer != null;
    }

    public synchronized int getPort() {
        return httpServer != null ? httpServer.getPort() : config.getPort();
    }

    public synchronized String getEndpointUrl() {
        return httpServer != null
                ? httpServer.getEndpointUrl()
                : "http://" + config.getBindAddress() + ":" + config.getPort() + "/mcp";
    }

    public synchronized String getBindAddress() {
        return config.getBindAddress();
    }

    public synchronized String getTokenPreview() {
        try {
            if (tokenManager == null) {
                tokenManager = McpTokenManager.loadOrCreate(tokenFile);
            }
            String token = tokenManager.getToken();
            if (token == null || token.length() <= 8) {
                return "****";
            }
            return token.substring(0, 4) + "..." + token.substring(token.length() - 4);
        } catch (IOException e) {
            return "uninitialized";
        }
    }

    /** The runner command.run uses for /bp commands; null while no server runs. */
    public void setCommandLineRunner(dev.buildpali.ai.logic.mcp.McpCommandLineRunner runner) {
        toolServer.setCommandLineRunner(runner);
    }

    public synchronized void exposeCommands(Collection<CommandSpec> specs) {
        if (specs == null || specs.isEmpty()) {
            return;
        }
        toolServer.exposeCommands(specs);
    }

    /**
     * Starts the local HTTP MCP server on the default port ({@value McpServerConfig#DEFAULT_PORT}).
     */
    public synchronized int start() throws IOException {
        return start(McpServerConfig.DEFAULT_PORT);
    }

    /**
     * Starts the local HTTP MCP server bound to loopback ({@code 127.0.0.1}) on the requested port.
     * Passing {@code 0} binds an ephemeral OS port.
     */
    public synchronized int start(int requestedPort) throws IOException {
        if (requestedPort < 0 || requestedPort > 65535) {
            throw new IllegalArgumentException("Port out of range (0..65535): " + requestedPort);
        }
        if (httpServer != null) {
            if (requestedPort == 0 || requestedPort == httpServer.getPort()) {
                return httpServer.getPort();
            }
            stop();
        }
        if (tokenManager == null) {
            tokenManager = McpTokenManager.loadOrCreate(tokenFile);
        }
        this.config = buildConfig(requestedPort);
        McpHttpServer server = new McpHttpServer(config, toolServer, tokenManager, FabricMcpService::resolveCaller);
        server.start();
        this.httpServer = server;
        LOG.info("BuildPali MCP server listening on {}", server.getEndpointUrl());
        return server.getPort();
    }

    public synchronized boolean stop() {
        if (httpServer == null) {
            return false;
        }
        try {
            httpServer.close();
            ghostBridge.clearProposalPreview(activeWorld, null);
            LOG.info("BuildPali MCP server stopped");
        } finally {
            httpServer = null;
        }
        return true;
    }

    private void onProposalChanged(EditProposal proposal) {
        if (proposal == null) {
            return;
        }
        EditProposal.Status status = proposal.getStatus();
        if (status == EditProposal.Status.PENDING || status == EditProposal.Status.APPROVED) {
            ghostBridge.sendProposalPreview(activeWorld, proposal);
        } else if (status == EditProposal.Status.APPLIED || status == EditProposal.Status.DISCARDED) {
            ghostBridge.clearProposalPreview(activeWorld, proposal.getPlayerId());
        }
    }

    public List<EditProposal> listProposals() {
        List<EditProposal> all = toolServer.getProposalStore().listAll();
        all.sort(Comparator.comparingLong(EditProposal::getCreatedAtMillis).reversed());
        return Collections.unmodifiableList(all);
    }

    public EditProposal getProposal(String proposalId) {
        return proposalId == null ? null : toolServer.getProposalStore().get(proposalId);
    }

    public synchronized ProposalActionResult approveProposal(String proposalId) {
        EditProposal proposal = getProposal(proposalId);
        if (proposal == null) {
            return ProposalActionResult.notFound(proposalId);
        }
        if (!toolServer.getProposalStore().approve(proposalId)) {
            return ProposalActionResult.invalidState(proposalId, proposal.getStatus());
        }
        return ProposalActionResult.ok(proposalId, proposal.getChangeCount(), proposal.getStatus());
    }

    public synchronized ProposalActionResult applyProposal(String proposalId) {
        EditProposal proposal = getProposal(proposalId);
        if (proposal == null) {
            return ProposalActionResult.notFound(proposalId);
        }
        if (proposal.getStatus() == EditProposal.Status.APPLIED
                || proposal.getStatus() == EditProposal.Status.DISCARDED) {
            return ProposalActionResult.invalidState(proposalId, proposal.getStatus());
        }
        if (proposal.getStatus() == EditProposal.Status.PENDING) {
            toolServer.getProposalStore().approve(proposalId);
        }
        try {
            JsonObject args = new JsonObject();
            args.addProperty("proposalId", proposalId);
            McpCallerContext caller = McpCallerContext.operator(proposal.getPlayerId(), proposal.getSessionId());
            JsonObject result = toolServer.callTool("edit.apply", args, caller);
            int applied = result.has("appliedBlocks")
                    ? result.get("appliedBlocks").getAsInt()
                    : proposal.getChangeCount();
            return ProposalActionResult.ok(proposalId, applied, proposal.getStatus());
        } catch (McpToolServer.McpToolException e) {
            return ProposalActionResult.error(proposalId, e.getMessage());
        }
    }

    public synchronized ProposalActionResult discardProposal(String proposalId) {
        EditProposal proposal = getProposal(proposalId);
        if (proposal == null) {
            return ProposalActionResult.notFound(proposalId);
        }
        if (!toolServer.getProposalStore().discard(proposalId)) {
            return ProposalActionResult.invalidState(proposalId, proposal.getStatus());
        }
        return ProposalActionResult.ok(proposalId, proposal.getChangeCount(), proposal.getStatus());
    }

    private McpServerConfig buildConfig(int port) {
        return McpServerConfig.builder()
                .bindAddress(McpServerConfig.DEFAULT_BIND_ADDRESS)
                .port(port)
                .tokenFile(tokenFile)
                .traceOptIn(false)
                .traceFile(traceFile)
                .build();
    }

    private static McpCallerContext resolveCaller(HttpExchange exchange) {
        String playerId = firstHeader(exchange, HEADER_PLAYER, DEFAULT_PLAYER_ID);
        String sessionId = firstHeader(exchange, HEADER_SESSION, DEFAULT_SESSION_ID);
        return McpCallerContext.operator(playerId, sessionId);
    }

    private static String firstHeader(HttpExchange exchange, String name, String defaultValue) {
        if (exchange == null || exchange.getRequestHeaders() == null) {
            return defaultValue;
        }
        String value = exchange.getRequestHeaders().getFirst(name);
        return (value == null || value.trim().isEmpty()) ? defaultValue : value.trim();
    }

    public static final class ProposalActionResult {
        public enum Outcome {
            SUCCESS,
            NOT_FOUND,
            INVALID_STATE,
            ERROR
        }

        private final Outcome outcome;
        private final String proposalId;
        private final int changeCount;
        private final EditProposal.Status status;
        private final String errorMessage;

        private ProposalActionResult(
                Outcome outcome,
                String proposalId,
                int changeCount,
                EditProposal.Status status,
                String errorMessage) {
            this.outcome = outcome;
            this.proposalId = proposalId;
            this.changeCount = changeCount;
            this.status = status;
            this.errorMessage = errorMessage;
        }

        public static ProposalActionResult ok(String proposalId, int changeCount, EditProposal.Status status) {
            return new ProposalActionResult(Outcome.SUCCESS, proposalId, changeCount, status, null);
        }

        public static ProposalActionResult notFound(String proposalId) {
            return new ProposalActionResult(Outcome.NOT_FOUND, proposalId, 0, null, null);
        }

        public static ProposalActionResult invalidState(String proposalId, EditProposal.Status status) {
            return new ProposalActionResult(Outcome.INVALID_STATE, proposalId, 0, status, null);
        }

        public static ProposalActionResult error(String proposalId, String message) {
            return new ProposalActionResult(Outcome.ERROR, proposalId, 0, null, message);
        }

        public Outcome getOutcome() {
            return outcome;
        }

        public String getProposalId() {
            return proposalId;
        }

        public int getChangeCount() {
            return changeCount;
        }

        public EditProposal.Status getStatus() {
            return status;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }
}
