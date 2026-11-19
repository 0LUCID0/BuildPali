package dev.buildpali.ai.logic.mcp;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;

/**
 * Configuration for the BuildPali MCP v1 tool server.
 *
 * <p>Enforces loopback-only binding by default so local and remote model
 * clients go through explicit host/token controls.</p>
 */
public final class McpServerConfig {

    public static final String DEFAULT_BIND_ADDRESS = "127.0.0.1";
    public static final int DEFAULT_PORT = 25580;
    public static final int DEFAULT_MAX_REGION_READ_BLOCKS = 32768;
    public static final int DEFAULT_MAX_PROPOSAL_BLOCKS = 65536;

    private final String bindAddress;
    private final int port;
    private final Path tokenFile;
    private final int maxRegionReadBlocks;
    private final int maxProposalBlocks;
    private final boolean autoApprove;
    private final boolean traceOptIn;
    private final Path traceFile;

    private McpServerConfig(Builder builder) {
        String addr = builder.bindAddress != null ? builder.bindAddress.trim() : DEFAULT_BIND_ADDRESS;
        if (!isLoopbackAddress(addr)) {
            throw new IllegalArgumentException(
                    "MCP server must bind to a loopback address (127.0.0.1 or localhost), got: " + addr);
        }
        if (builder.port < 0 || builder.port > 65535) {
            throw new IllegalArgumentException("Invalid MCP port: " + builder.port);
        }
        if (builder.maxRegionReadBlocks < 1) {
            throw new IllegalArgumentException("maxRegionReadBlocks must be >= 1");
        }
        if (builder.maxProposalBlocks < 1) {
            throw new IllegalArgumentException("maxProposalBlocks must be >= 1");
        }
        this.bindAddress = addr;
        this.port = builder.port;
        this.tokenFile = Objects.requireNonNull(builder.tokenFile, "tokenFile");
        this.maxRegionReadBlocks = builder.maxRegionReadBlocks;
        this.maxProposalBlocks = builder.maxProposalBlocks;
        this.autoApprove = builder.autoApprove;
        this.traceOptIn = builder.traceOptIn;
        this.traceFile = builder.traceFile;
    }

    public static boolean isLoopbackAddress(String address) {
        return "127.0.0.1".equals(address) || "localhost".equalsIgnoreCase(address) || "::1".equals(address);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static McpServerConfig defaults() {
        return builder().build();
    }

    public String getBindAddress() {
        return bindAddress;
    }

    public int getPort() {
        return port;
    }

    public Path getTokenFile() {
        return tokenFile;
    }

    public int getMaxRegionReadBlocks() {
        return maxRegionReadBlocks;
    }

    public int getMaxProposalBlocks() {
        return maxProposalBlocks;
    }

    public boolean isAutoApprove() {
        return autoApprove;
    }

    public boolean isTraceOptIn() {
        return traceOptIn;
    }

    public Path getTraceFile() {
        return traceFile;
    }

    public static final class Builder {
        private String bindAddress = DEFAULT_BIND_ADDRESS;
        private int port = DEFAULT_PORT;
        private Path tokenFile = Paths.get("config", "buildpali", "mcp-token");
        private int maxRegionReadBlocks = DEFAULT_MAX_REGION_READ_BLOCKS;
        private int maxProposalBlocks = DEFAULT_MAX_PROPOSAL_BLOCKS;
        private boolean autoApprove = false;
        private boolean traceOptIn = false;
        private Path traceFile = Paths.get("config", "buildpali", "mcp-traces.jsonl");

        private Builder() {}

        public Builder bindAddress(String bindAddress) {
            this.bindAddress = bindAddress;
            return this;
        }

        public Builder port(int port) {
            this.port = port;
            return this;
        }

        public Builder tokenFile(Path tokenFile) {
            this.tokenFile = tokenFile;
            return this;
        }

        public Builder maxRegionReadBlocks(int maxRegionReadBlocks) {
            this.maxRegionReadBlocks = maxRegionReadBlocks;
            return this;
        }

        public Builder maxProposalBlocks(int maxProposalBlocks) {
            this.maxProposalBlocks = maxProposalBlocks;
            return this;
        }

        public Builder autoApprove(boolean autoApprove) {
            this.autoApprove = autoApprove;
            return this;
        }

        public Builder traceOptIn(boolean traceOptIn) {
            this.traceOptIn = traceOptIn;
            return this;
        }

        public Builder traceFile(Path traceFile) {
            this.traceFile = traceFile;
            return this;
        }

        public McpServerConfig build() {
            return new McpServerConfig(this);
        }
    }
}
