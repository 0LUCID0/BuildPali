package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Thread-safe in-memory store for staged MCP {@link EditProposal} instances.
 */
public final class McpProposalStore {

    private final Map<String, EditProposal> proposals = new ConcurrentHashMap<>();
    private volatile Consumer<EditProposal> changeListener;

    public void setChangeListener(Consumer<EditProposal> listener) {
        this.changeListener = listener;
    }

    private void notifyChanged(EditProposal proposal) {
        Consumer<EditProposal> listener = this.changeListener;
        if (listener != null && proposal != null) {
            listener.accept(proposal);
        }
    }

    public EditProposal create(
            McpCallerContext caller,
            String description,
            Map<BlockPos3i, String> proposedBlocks,
            Map<BlockPos3i, String> previousBlocks,
            BlockPos3i min,
            BlockPos3i max,
            boolean autoApprove) {
        String id = "prop_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        EditProposal.Status initial = autoApprove ? EditProposal.Status.APPROVED : EditProposal.Status.PENDING;
        EditProposal proposal = new EditProposal(
                id,
                caller.getPlayerId(),
                caller.getSessionId(),
                description,
                proposedBlocks,
                previousBlocks,
                min,
                max,
                initial,
                System.currentTimeMillis());
        proposals.put(id, proposal);
        notifyChanged(proposal);
        return proposal;
    }

    public EditProposal get(String proposalId) {
        return proposalId != null ? proposals.get(proposalId) : null;
    }

    public synchronized boolean approve(String proposalId) {
        EditProposal proposal = proposals.get(proposalId);
        if (proposal == null || proposal.getStatus() != EditProposal.Status.PENDING) {
            return false;
        }
        proposal.setStatus(EditProposal.Status.APPROVED);
        notifyChanged(proposal);
        return true;
    }

    public synchronized boolean markApplied(String proposalId) {
        EditProposal proposal = proposals.get(proposalId);
        if (proposal == null || proposal.getStatus() != EditProposal.Status.APPROVED) {
            return false;
        }
        proposal.setStatus(EditProposal.Status.APPLIED);
        notifyChanged(proposal);
        return true;
    }

    public synchronized boolean discard(String proposalId) {
        EditProposal proposal = proposals.get(proposalId);
        if (proposal == null
                || proposal.getStatus() == EditProposal.Status.APPLIED
                || proposal.getStatus() == EditProposal.Status.DISCARDED) {
            return false;
        }
        proposal.setStatus(EditProposal.Status.DISCARDED);
        notifyChanged(proposal);
        return true;
    }

    public List<EditProposal> listBySession(String sessionId) {
        List<EditProposal> result = new ArrayList<>();
        for (EditProposal proposal : proposals.values()) {
            if (proposal.getSessionId().equals(sessionId)) {
                result.add(proposal);
            }
        }
        return result;
    }

    public List<EditProposal> listAll() {
        return new ArrayList<>(proposals.values());
    }
}
