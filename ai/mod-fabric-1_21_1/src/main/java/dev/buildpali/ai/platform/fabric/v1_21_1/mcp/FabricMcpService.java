package dev.buildpali.ai.platform.fabric.v1_21_1.mcp;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.LocalizationService;
import dev.buildpali.api.spi.CoreServices;
import com.google.gson.JsonObject;
import dev.buildpali.ai.logic.mcp.AccessKeys;
import dev.buildpali.ai.logic.mcp.AccessLevel;
import dev.buildpali.ai.logic.mcp.EditProposal;
import dev.buildpali.ai.logic.mcp.McpCallerContext;
import dev.buildpali.ai.logic.mcp.McpHttpServer;
import dev.buildpali.ai.logic.mcp.McpProposalStore;
import dev.buildpali.ai.logic.mcp.McpServerConfig;
import dev.buildpali.ai.logic.mcp.McpToolServer;
import dev.buildpali.ai.logic.mcp.McpWorldAccess;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.command.KnownBuilders;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Runtime lifecycle manager for the BuildPali Fabric MCP v1 HTTP JSON-RPC server.
 */
public class FabricMcpService {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-ai-mcp");

    private final Path keyFile;
    private final Path traceFile;
    private final CoreServices coreServices;
    private final FabricMcpWorldAccess worldAccess;
    private final FabricMcpGhostBridge ghostBridge;
    private final McpToolServer toolServer;

    private volatile MinecraftServer server;
    private McpServerConfig config;
    /** Null when the file could not be read: then nobody gets in, and no change overwrites it. */
    private final AccessKeys keys;
    private McpHttpServer httpServer;

    public FabricMcpService(Path configRoot) {
        this(configRoot, new FabricMcpGhostBridge(), new FabricMcpCoreServices());
    }

    FabricMcpService(Path configRoot, FabricMcpGhostBridge ghostBridge, CoreServices coreServices) {
        Objects.requireNonNull(configRoot, "configRoot");
        Path mcpDir = configRoot.resolve("buildpali").resolve("mcp");
        this.keyFile = mcpDir.resolve("keys.json");
        this.traceFile = mcpDir.resolve("mcp-trace.jsonl");
        this.config = buildConfig(McpServerConfig.DEFAULT_PORT);
        this.coreServices = Objects.requireNonNull(coreServices, "coreServices");
        this.worldAccess = new FabricMcpWorldAccess(() -> server);
        this.ghostBridge = Objects.requireNonNull(ghostBridge, "ghostBridge");
        this.toolServer = new McpToolServer(coreServices, worldAccess, config);
        this.toolServer.getProposalStore().setChangeListener(this::onProposalChanged);
        AccessKeys read = null;
        try {
            read = AccessKeys.load(keyFile);
            for (AccessKeys.Entry e : read.all()) introduce(e);
        } catch (IOException e) {
            LOG.error("The keys of outside programs could not be read; none of them gets in until the file is repaired or deleted", e);
        }
        this.keys = read;
    }

    /** Makes the program known to the game: its name in the history, its owner and where it may write alone. */
    private static void introduce(AccessKeys.Entry e) {
        KnownBuilders.Reach reach = switch (e.level()) {
            case LOOK, PROPOSE -> KnownBuilders.Reach.NOWHERE;   // what the owner approves reaches everywhere
            case SELECTION -> KnownBuilders.Reach.OWNERS_SELECTION;
            case OWNER -> KnownBuilders.Reach.EVERYWHERE;
        };
        KnownBuilders.register(new KnownBuilders.Known(e.id(), e.name(), e.owner(), reach));
    }

    /** The keys, or an {@link IOException} saying why there are none. */
    private AccessKeys keys() throws IOException {
        if (keys == null) throw new IOException("unreadable: " + keyFile);
        return keys;
    }

    /** Lets a program in for {@code owner}; null when the name is taken or the owner has too many. */
    public AccessKeys.Created addKey(UUID owner, String ownerName, String program, AccessLevel level) throws IOException {
        AccessKeys.Created made = keys().add(owner, ownerName, program, level);
        if (made != null) introduce(made.entry);
        return made;
    }

    public List<AccessKeys.Entry> keysOf(UUID owner) throws IOException {
        return keys().ofOwner(owner);
    }

    /** {@code owner}'s program by its short name ({@code claude}) or its full one. */
    public AccessKeys.Entry keyOf(UUID owner, String program) throws IOException {
        for (AccessKeys.Entry e : keysOf(owner)) {
            if (e.name().equalsIgnoreCase(program) || e.program().equalsIgnoreCase(program)) return e;
        }
        return null;
    }

    public void setLevel(AccessKeys.Entry entry, AccessLevel level) throws IOException {
        AccessKeys.Entry changed = keys().setLevel(entry.id(), level);
        if (changed == null) return;
        introduce(changed);
        if (level == AccessLevel.LOOK) getProposalStore().forgetCaller(entry.id().toString());
    }

    /** Shuts the program out at once; what it built stays, and stays undoable by radius. */
    public void removeKey(AccessKeys.Entry entry) throws IOException {
        if (!keys().remove(entry.id())) return;
        getProposalStore().forgetCaller(entry.id().toString());
        KnownBuilders.forget(entry.id());
    }

    /** Takes back the program's last edits for its owner, wherever they are. */
    public int undo(AccessKeys.Entry entry, int times) {
        MinecraftServer s = server;
        HistoryService history = coreServices.getHistoryService();
        OwnedBuilder builder = s == null ? null : OwnedBuilder.of(s, entry.id());
        if (builder == null || history == null || !KnownBuilders.settle(entry.id())) return -1;
        KnownBuilders.approve(entry.id());
        try {
            return history.undoChangeSets(entry.id().toString(), times,
                FabricWorldAccess.forPlayer(builder.getServerWorld(), entry.id().toString())).size();
        } finally {
            KnownBuilders.settle(entry.id());
        }
    }

    /** Who calls with {@code key}, or null: the level and the owner's rights are the ones of this moment. */
    McpCallerContext caller(String key) {
        AccessKeys.Entry e = keys == null ? null : keys.byKey(key);
        return e == null ? null : caller(e);
    }

    private McpCallerContext caller(AccessKeys.Entry e) {
        return new McpCallerContext(e.id().toString(), e.name(), e.owner().toString(), e.level(),
            node -> askOwner(e, owner -> PermissionService.hasPermission(owner.getCommandSource(), node, 2)),
            () -> askOwner(e, owner -> true) ? null : "Your owner is not in the game");
    }

    public void setServer(MinecraftServer server) {
        this.server = server;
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

    public Path getKeyFile() {
        return keyFile;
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
        keys();   // no port is opened when nobody could get in
        this.config = buildConfig(requestedPort);
        McpHttpServer server = new McpHttpServer(config, toolServer, this::caller);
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
            for (EditProposal p : getProposalStore().listAll()) {
                if (p.getStatus() == EditProposal.Status.PENDING) ghostBridge.clearProposalPreview(server, p.getCaller().getOwnerId());
            }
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
            ghostBridge.sendProposalPreview(server, proposal);
            if (status == EditProposal.Status.PENDING) tellOwner(proposal);
        } else if (status == EditProposal.Status.APPLIED || status == EditProposal.Status.DISCARDED) {
            ghostBridge.clearProposalPreview(server, proposal.getCaller().getOwnerId());
        }
    }

    /** Asks the owner in chat, with the answers one click away. */
    private void tellOwner(EditProposal p) {
        MinecraftServer s = server;
        if (s == null) return;
        s.execute(() -> {
            ServerPlayerEntity owner = s.getPlayerManager().getPlayer(UUID.fromString(p.getCaller().getOwnerId()));
            if (owner == null) return;
            Text what = p.getCommandLine() != null ? Text.literal("/" + p.getCommandLine())
                : LocalizationService.translated("ai.mcp.proposed.blocks", p.getDescription(), String.valueOf(p.getChangeCount()));
            owner.sendMessage(LocalizationService.translated("ai.mcp.proposed", p.getCaller().getName(), what)
                .append(" ").append(button("ai.mcp.proposed.apply", "/bp ai mcp apply " + p.getProposalId(), Formatting.GREEN))
                .append(" ").append(button("ai.mcp.proposed.reject", "/bp ai mcp reject " + p.getProposalId(), Formatting.RED)), false);
        });
    }

    private static Text button(String key, String command, Formatting color) {
        return LocalizationService.translated(key).styled(st -> st.withColor(color)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal(command))));
    }

    /** What the programs of {@code owner} proposed, newest first. */
    public List<EditProposal> listProposals(UUID owner) {
        List<EditProposal> all = toolServer.getProposalStore().listAll();
        all.removeIf(p -> !p.getCaller().getOwnerId().equals(String.valueOf(owner)));
        all.sort(Comparator.comparingLong(EditProposal::getCreatedAtMillis).reversed());
        return Collections.unmodifiableList(all);
    }

    /** The proposal, when it is for {@code owner} to decide; else null, as if there were none. */
    public EditProposal getProposal(UUID owner, String proposalId) {
        EditProposal p = proposalId == null ? null : toolServer.getProposalStore().get(proposalId);
        return p != null && p.getCaller().getOwnerId().equals(String.valueOf(owner)) ? p : null;
    }

    public synchronized ProposalActionResult approveProposal(UUID owner, String proposalId) {
        EditProposal proposal = getProposal(owner, proposalId);
        if (proposal == null) {
            return ProposalActionResult.notFound(proposalId);
        }
        if (!toolServer.getProposalStore().approve(proposalId)) {
            return ProposalActionResult.invalidState(proposalId, proposal.getStatus());
        }
        return ProposalActionResult.ok(proposalId, proposal.getChangeCount(), proposal.getStatus());
    }

    public synchronized ProposalActionResult applyProposal(UUID owner, String proposalId) {
        EditProposal proposal = getProposal(owner, proposalId);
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
            AccessKeys.Entry entry = keys == null ? null : keys.byId(UUID.fromString(proposal.getCaller().getId()));
            if (entry == null) return ProposalActionResult.notFound(proposalId);
            JsonObject result = toolServer.callTool("edit.apply", args, caller(entry));
            int applied = result.has("appliedBlocks")
                    ? result.get("appliedBlocks").getAsInt()
                    : proposal.getChangeCount();
            if (!result.getAsJsonObject("result").get("ok").getAsBoolean()) {
                return ProposalActionResult.error(proposalId, String.valueOf(result.get("messages")));
            }
            return ProposalActionResult.ok(proposalId, applied, proposal.getStatus());
        } catch (McpToolServer.McpToolException e) {
            return ProposalActionResult.error(proposalId, e.getMessage());
        }
    }

    public synchronized ProposalActionResult discardProposal(UUID owner, String proposalId) {
        EditProposal proposal = getProposal(owner, proposalId);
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
                .traceOptIn(false)
                .traceFile(traceFile)
                .build();
    }

    /** Asks something of the entry's owner on the server thread; false when they are not in the game. */
    boolean askOwner(AccessKeys.Entry e, Predicate<ServerPlayerEntity> question) {
        MinecraftServer s = server;
        if (s == null) return false;
        return ServerThread.call(s, () -> {
            ServerPlayerEntity owner = s.getPlayerManager().getPlayer(e.owner());
            return owner != null && question.test(owner);
        });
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
