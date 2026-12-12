package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditIds;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Staged edit proposal created by MCP write tools prior to approval and world application.
 */
public final class EditProposal {

    public enum Status {
        PENDING,
        APPROVED,
        APPLIED,
        DISCARDED
    }

    private final String proposalId;
    private final String playerId;
    private final String sessionId;
    private final String description;
    private final Map<BlockPos3i, String> proposedBlocks;
    private final Map<BlockPos3i, String> previousBlocks;
    private final BlockPos3i min;
    private final BlockPos3i max;
    private final long createdAtMillis;
    private volatile Status status;

    public EditProposal(
            String proposalId,
            String playerId,
            String sessionId,
            String description,
            Map<BlockPos3i, String> proposedBlocks,
            Map<BlockPos3i, String> previousBlocks,
            BlockPos3i min,
            BlockPos3i max,
            Status initialStatus,
            long createdAtMillis) {
        this.proposalId = Objects.requireNonNull(proposalId, "proposalId");
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.sessionId = Objects.requireNonNull(sessionId, "sessionId");
        this.description = description != null ? description : "mcp edit";
        this.proposedBlocks = Collections.unmodifiableMap(new LinkedHashMap<>(proposedBlocks));
        this.previousBlocks = Collections.unmodifiableMap(new LinkedHashMap<>(previousBlocks));
        this.min = min;
        this.max = max;
        this.status = initialStatus != null ? initialStatus : Status.PENDING;
        this.createdAtMillis = createdAtMillis;
    }

    public String getProposalId() {
        return proposalId;
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getHistorySourceId() {
        return McpCallerContext.MCP_SOURCE_PREFIX + sessionId;
    }

    public String getDescription() {
        return description;
    }

    public Map<BlockPos3i, String> getProposedBlocks() {
        return proposedBlocks;
    }

    public Map<BlockPos3i, String> getPreviousBlocks() {
        return previousBlocks;
    }

    public BlockPos3i getMin() {
        return min;
    }

    public BlockPos3i getMax() {
        return max;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public int getChangeCount() {
        return proposedBlocks.size();
    }

    /**
     * Converts this proposal into a replayable/undoable {@link ChangeSet}
     * tagged with {@code mcp:<sessionId>}.
     */
    public ChangeSet toChangeSet() {
        final String sourceId = getHistorySourceId();
        final String label = sourceId + ":" + proposalId + " " + description;
        return new ProposalChangeSet(sourceId, label, createdAtMillis, proposedBlocks, previousBlocks);
    }

    private static final class ProposalChangeSet implements ChangeSet {
        private final String id = EditIds.next();

        @Override public String getId() { return id; }

        private final String sourceId;
        private final String description;
        private final long timestampMillis;
        private final Map<BlockPos3i, String> after;
        private final Map<BlockPos3i, String> before;

        private ProposalChangeSet(
                String sourceId,
                String description,
                long timestampMillis,
                Map<BlockPos3i, String> after,
                Map<BlockPos3i, String> before) {
            this.sourceId = sourceId;
            this.description = description;
            this.timestampMillis = timestampMillis;
            this.after = after;
            this.before = before;
        }

        @Override
        public int size() {
            return after.size();
        }

        @Override
        public void apply(WorldAccess world) {
            applyMap(world, after);
        }

        @Override
        public void revert(WorldAccess world) {
            applyMap(world, before);
        }

        private static void applyMap(WorldAccess world, Map<BlockPos3i, String> blocks) {
            if (world instanceof McpWorldAccess) {
                McpWorldAccess mcpWorld = (McpWorldAccess) world;
                for (Map.Entry<BlockPos3i, String> entry : blocks.entrySet()) {
                    mcpWorld.setBlockId(entry.getKey(), entry.getValue());
                }
            } else {
                for (Map.Entry<BlockPos3i, String> entry : blocks.entrySet()) {
                    world.setBlock(entry.getKey(), InMemoryMcpWorldAccess.SimpleMcpBlock.of(
                            InMemoryMcpWorldAccess.normalizeBlockId(entry.getValue())));
                }
            }
            world.flush();
        }

        @Override
        public long getTimestampMillis() {
            return timestampMillis;
        }

        @Override
        public String getDescription() {
            return description;
        }

        @Override
        public String getSourceId() {
            return sourceId;
        }
    }
}
