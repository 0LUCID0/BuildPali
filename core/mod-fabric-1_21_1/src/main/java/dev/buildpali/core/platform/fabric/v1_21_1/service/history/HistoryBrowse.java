package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import com.mojang.authlib.GameProfile;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.command.KnownBuilders;
import net.minecraft.server.world.ServerWorld;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.DiskBackedChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * FastAsyncWorldEdit's {@code //history list} and {@code //history find}: a player's history
 * entries, newest first, and whose edits touched blocks near you. Both only read history.
 */
public final class HistoryBrowse {

    /** Entries on one page of {@code history list}. */
    public static final int PAGE = 10;

    private HistoryBrowse() {}

    /** "12s", "3m", "2h", "4d". */
    public static String age(long millis) {
        long s = Math.max(0, millis / 1000);
        if (s < 60) return s + "s";
        if (s < 3600) return (s / 60) + "m";
        if (s < 86_400) return (s / 3600) + "h";
        return (s / 86_400) + "d";
    }

    /** The player or outside builder a command names, or null when the server knows none. */
    public static UUID idOf(MinecraftServer server, String name) {
        var builder = KnownBuilders.named(name);
        if (builder != null) return builder.id();
        var online = server.getPlayerManager().getPlayer(name);
        if (online != null) return online.getUuid();
        return server.getUserCache() == null ? null : server.getUserCache().findByName(name).map(GameProfile::getId).orElse(null);
    }

    /** Whether the edits of {@code id} are {@code caller}'s to undo: their own, or those of a builder they own. */
    public static boolean isOwn(ServerPlayerEntity caller, UUID id) {
        var builder = KnownBuilders.known(id);
        return caller.getUuid().equals(builder != null ? builder.owner() : id);
    }

    /** The name of the player a history source belongs to, or the source id itself. */
    public static String nameOf(MinecraftServer server, String sourceId) {
        try {
            UUID id = UUID.fromString(sourceId);
            ServerPlayerEntity online = server.getPlayerManager().getPlayer(id);
            if (online != null) return online.getGameProfile().getName();
            if (KnownBuilders.known(id) != null) return KnownBuilders.known(id).name();
            if (server.getUserCache() != null) {
                var known = server.getUserCache().getByUuid(id);
                if (known.isPresent()) return known.get().getName();
            }
        } catch (IllegalArgumentException notAPlayer) {
            // a system source: shown by its id
        }
        return sourceId;
    }

    /**
     * {@code history list}: page {@code page} (from 1) of {@code sourceId}'s entries, newest first,
     * each with its block count, age and description, and a next-page link.
     */
    public static int list(ServerPlayerEntity viewer, String sourceId, String name, boolean own, int page) {
        var history = CommandServices.getHistoryService();
        if (history == null) return 0;
        List<ChangeSet> all = history.undoList(sourceId, 100_000);
        if (all.isEmpty()) {
            viewer.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.list.empty", "player", name), false);
            return 0;
        }
        int pages = (all.size() + PAGE - 1) / PAGE;
        int p = Math.max(1, Math.min(page, pages));
        long now = System.currentTimeMillis();
        MutableText out = BuildPaliCoreFabricMod.msg("msg.history.list.title", "player", name,
            "count", String.valueOf(all.size()), "page", String.valueOf(p), "pages", String.valueOf(pages));
        for (int i = (p - 1) * PAGE; i < Math.min(all.size(), p * PAGE); i++) {
            ChangeSet cs = all.get(i);
            String desc = cs.getDescription() == null || cs.getDescription().isBlank() ? "-" : cs.getDescription();
            out.append(Text.literal("\n")).append(BuildPaliCoreFabricMod.msg("msg.history.list.entry",
                "index", String.valueOf(i + 1), "blocks", String.valueOf(cs.size()),
                "age", age(now - cs.getTimestampMillis()), "desc", desc));
        }
        if (p < pages) {
            String cmd = "/bp history list " + (own ? "" : name + " ") + (p + 1);
            out.append(Text.literal("\n")).append(BuildPaliCoreFabricMod.msg("msg.history.list.next")
                .formatted(Formatting.AQUA)
                .styled(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal(cmd)))));
        }
        viewer.sendMessage(out, false);
        return all.size();
    }

    /** One player's edits near a place: how many entries, how many of their blocks, the newest. */
    public record Hit(String sourceId, int entries, int blocks, long newest) {}

    /** Whose edits of the last {@code minutes} changed blocks within {@code radius} of {@code at}, newest first. */
    public static List<Hit> find(ServerWorld world, BlockPos3i at, int radius, int minutes, Predicate<String> sources) {
        var history = CommandServices.getHistoryService();
        List<Hit> hits = new ArrayList<>();
        if (history == null) return hits;
        long since = System.currentTimeMillis() - minutes * 60_000L;
        for (String source : history.sources()) {
            if (!sources.test(source)) continue;
            int entries = 0, blocks = 0;
            long newest = 0;
            for (ChangeSet cs : history.undoList(source, 100_000)) {   // newest first
                if (cs.getTimestampMillis() < since) break;
                if (cs instanceof DiskBackedChangeSet disk
                        && !disk.intersectsSphere(at.getX(), at.getY(), at.getZ(), radius)) {
                    continue;
                }
                int[] n = {0};
                try {
                    HistoryRollback.forEachChange(world, cs, (p, change) -> {
                        if (HistoryRollback.near(p, at, radius)) n[0]++;
                    });
                } catch (InputException unreadable) {
                    continue;   // its file is broken (logged there): the others still show
                }
                if (n[0] == 0) continue;
                entries++;
                blocks += n[0];
                newest = Math.max(newest, cs.getTimestampMillis());
            }
            if (entries > 0) hits.add(new Hit(source, entries, blocks, newest));
        }
        hits.sort((a, b) -> Long.compare(b.newest(), a.newest()));
        return hits;
    }

    /** {@code history find}: the hits in chat, each with a rollback of just those blocks to click into the chat box. */
    public static int showFind(ServerPlayerEntity viewer, int radius, int minutes, boolean everyone) {
        return showFind(viewer, radius, minutes, everyone, null);
    }

    /** As above, around {@code center} (null: the viewer); each rollback link names that centre. */
    public static int showFind(ServerPlayerEntity viewer, int radius, int minutes, boolean everyone, BlockPos3i center) {
        BlockPos3i at = center != null ? center : BlockPos3i.of(viewer.getBlockX(), viewer.getBlockY(), viewer.getBlockZ());
        String place = center == null ? "" : " at=" + center.getX() + "," + center.getY() + "," + center.getZ();
        String me = viewer.getUuidAsString();
        List<Hit> hits = find(viewer.getServerWorld(), at, radius, minutes, s -> everyone || s.equals(me));
        if (hits.isEmpty()) {
            viewer.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.find.none",
                "radius", String.valueOf(radius), "minutes", String.valueOf(minutes)), false);
            return 0;
        }
        long now = System.currentTimeMillis();
        MutableText out = BuildPaliCoreFabricMod.msg("msg.history.find.title",
            "radius", String.valueOf(radius), "minutes", String.valueOf(minutes));
        for (Hit h : hits) {
            String name = nameOf(viewer.getServer(), h.sourceId());
            String cmd = "/bp history rollback " + name + " " + minutes + " " + radius + place;
            out.append(Text.literal("\n")).append(BuildPaliCoreFabricMod.msg("msg.history.find.entry",
                "player", name, "entries", String.valueOf(h.entries()), "blocks", String.valueOf(h.blocks()),
                "age", age(now - h.newest())));
            out.append(Text.literal(" ")).append(BuildPaliCoreFabricMod.msg("msg.history.find.rollback")
                .formatted(Formatting.AQUA)
                .styled(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, cmd))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal(cmd)))));
        }
        viewer.sendMessage(out, false);
        return hits.size();
    }
}
