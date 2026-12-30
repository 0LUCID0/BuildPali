package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Thread-safe in-memory store for staged MCP {@link EditProposal} instances.
 */
public final class McpProposalStore {

    /** What one program may leave waiting for its owner. */
    public static final int MAX_WAITING = 32;
    /** Settled proposals of one program that stay listed. */
    private static final int MAX_SETTLED = 32;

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

    /** Holds a proposal; null when the caller has {@link #MAX_WAITING} waiting already. */
    public synchronized EditProposal create(
            McpCallerContext caller,
            String worldName,
            String commandLine,
            String description,
            Map<BlockPos3i, String> proposedBlocks,
            Map<BlockPos3i, String> previousBlocks,
            BlockPos3i min,
            BlockPos3i max,
            boolean alone) {
        if (makeRoom(caller.getId()) >= MAX_WAITING) return null;
        String id = "prop_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        EditProposal.Status initial = alone ? EditProposal.Status.APPROVED : EditProposal.Status.PENDING;
        EditProposal proposal = new EditProposal(
                id,
                caller,
                worldName,
                commandLine,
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

    /** Forgets the program's oldest settled proposals; returns how many still wait. */
    private int makeRoom(String callerId) {
        int waiting = 0;
        List<EditProposal> settled = new ArrayList<>();
        for (EditProposal p : proposals.values()) {
            if (!p.getCaller().getId().equals(callerId)) continue;
            if (p.getStatus() == EditProposal.Status.APPLIED || p.getStatus() == EditProposal.Status.DISCARDED) settled.add(p);
            else waiting++;
        }
        settled.sort(Comparator.comparingLong(EditProposal::getCreatedAtMillis));
        for (int i = 0; i < settled.size() - MAX_SETTLED + 1; i++) proposals.remove(settled.get(i).getProposalId());
        return waiting;
    }

    /** Drops what a removed program left waiting. */
    public synchronized void forgetCaller(String callerId) {
        for (EditProposal p : listAll()) {
            if (!p.getCaller().getId().equals(callerId)) continue;
            discard(p.getProposalId());
            proposals.remove(p.getProposalId());
        }
    }

    /** The owner says yes. */
    public synchronized boolean approve(String proposalId) {
        EditProposal proposal = proposals.get(proposalId);
        if (proposal == null || proposal.getStatus() != EditProposal.Status.PENDING) {
            return false;
        }
        proposal.ownerApproves();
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

    public List<EditProposal> listAll() {
        return new ArrayList<>(proposals.values());
    }
}
