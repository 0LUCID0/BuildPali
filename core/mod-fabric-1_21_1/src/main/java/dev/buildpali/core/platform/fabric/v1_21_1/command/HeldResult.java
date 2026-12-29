package dev.buildpali.core.platform.fabric.v1_21_1.command;

import net.minecraft.command.ReturnValueConsumer;
import net.minecraft.server.command.ServerCommandSource;

/**
 * A command's result for {@code /execute store}, given when its edit has ended: an edit takes a tick or more, and the
 * game asks for the result at once, before any block has changed. All on the server thread.
 */
public final class HeldResult implements ReturnValueConsumer {

    private final ReturnValueConsumer to;
    private boolean edits;
    private int running;
    private boolean asked;
    private boolean failed;
    private long sum;

    private HeldResult(ReturnValueConsumer to) {
        this.to = to;
    }

    /** {@code source}, able to give its result late; as it is when nobody wants the result. */
    public static ServerCommandSource on(ServerCommandSource source) {
        ReturnValueConsumer to = source.getReturnValueConsumer();
        return to == ReturnValueConsumer.EMPTY || to instanceof HeldResult ? source : source.withReturnValueConsumer(new HeldResult(to));
    }

    /** An edit of {@code source}'s command starts: its result is the edit's, given with {@link #ended}. Null without a taker. */
    public static HeldResult startOf(ServerCommandSource source) {
        if (!(source.getReturnValueConsumer() instanceof HeldResult held)) return null;
        held.edits = true;
        held.running++;
        return held;
    }

    /** One edit has ended with {@code count} blocks; several of one command are added up. */
    public void ended(boolean ok, long count) {
        running--;
        failed |= !ok;
        sum += count;
        giveIfDone();
    }

    /** The game's own call, as soon as the command returned. */
    @Override
    public void onResult(boolean ok, int value) {
        if (!edits) {
            to.onResult(ok, value);
            return;
        }
        asked = true;
        giveIfDone();
    }

    private void giveIfDone() {
        if (!asked || running > 0) return;
        to.onResult(!failed, failed ? 0 : (int) Math.min(Integer.MAX_VALUE, sum));
    }
}
