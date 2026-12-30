package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.object.ObjectFilter;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.formatCount;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.kinds;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.object.ObjectScanCommandHandler.say;

/** Runs the object commands that name a type instead of one object: select, delete or keep all trees, buildings and so on. */
public final class ObjectGroupCommandHandler {

    /** Narrows the type: the species or material, who made it, and whether guesses count. */
    public static final Map<String, CommandOptions.Kind> WHICH = OptionsArgument.declare(
        "kind", CommandOptions.Kind.VALUE, "made", CommandOptions.Kind.VALUE, "unsure", CommandOptions.Kind.BOOLEAN);
    public static final Map<String, String[]> VALUES = Map.of("made", new String[] {"natural", "built", "all"});

    private ObjectGroupCommandHandler() {}

    public static CompletableFuture<Suggestions> suggestTypes(CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        return CommandSource.suggestMatching(ObjectFilter.TYPES.keySet(), builder);
    }

    /** The filter the words mean, or null once the player has been told what is wrong with them. */
    private static ObjectFilter filter(CommandContext<ServerCommandSource> ctx, String type, CommandOptions o) {
        if (!ObjectFilter.isType(type)) {
            say(ctx.getSource(), "msg.object.type_unknown", "word", type, "words", String.join(", ", ObjectFilter.TYPES.keySet()));
            return null;
        }
        String made = OptionsArgument.choice(ctx, o, "made", "", "", "natural", "built", "all");
        return made == null ? null : new ObjectFilter(type, o.value("kind", ""), made, o.flag("unsure"));
    }

    /** What a filter picks among a player's objects, and how many it left out. */
    private static final class Picked {
        final List<String> keys = new ArrayList<>();
        int built, unsure;

        static Picked of(Map<String, VoxelObject> objects, ObjectFilter filter) {
            Picked p = new Picked();
            objects.forEach((key, o) -> {
                switch (filter.match(o)) {
                    case YES: p.keys.add(key); break;
                    case BUILT: p.built++; break;
                    case UNSURE: p.unsure++; break;
                    default:
                }
            });
            return p;
        }

        void sayLeftOut(ServerCommandSource to) {
            if (built > 0) say(to, "msg.object.left_built", "count", formatCount(built));
            if (unsure > 0) say(to, "msg.object.left_unsure", "count", formatCount(unsure));
        }
    }

    /** {@code object use}: one object by its id or number, or all of a type. */
    public static int use(CommandContext<ServerCommandSource> ctx, String word, CommandOptions o) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        if (!ObjectFilter.isType(word)) {
            if (!o.values().isEmpty()) {
                say(ctx.getSource(), "msg.object.options_need_type");
                return 0;
            }
            return ObjectSelectionCommandHandler.inTurn(ctx, () -> ObjectSelectionCommandHandler.executeSelect(ctx, word));
        }
        ObjectFilter filter = filter(ctx, word, o);
        if (filter == null) return 0;
        return ObjectSelectionCommandHandler.inTurn(ctx, () -> {
            VoxelObjectSessionManager all = VoxelObjectSessionManager.getInstance();
            Map<String, VoxelObject> objects = all.here(player);
            Picked picked = Picked.of(objects, filter);
            if (picked.keys.isEmpty()) {
                if (objects.isEmpty()) sayNoneHere(ctx.getSource(), player);
                else say(ctx.getSource(), "msg.object.none_match");
            } else {
                all.select(player.getUuidAsString(), picked.keys);
                say(ctx.getSource(), "msg.object.selected_many", "count", formatCount(picked.keys.size()),
                    "kinds", kinds(picked.keys.stream().map(objects::get).toList()));
            }
            picked.sayLeftOut(ctx.getSource());
            return picked.keys.size();
        });
    }

    /** There is no object in the player's dimension: names the one they are in, or says there are none. */
    private static void sayNoneHere(ServerCommandSource to, ServerPlayerEntity player) {
        VoxelObjectSessionManager all = VoxelObjectSessionManager.getInstance();
        String dimension = all.elsewhere(player, all.getObjects(player.getUuidAsString()).keySet());
        if (dimension != null) say(to, "msg.object.elsewhere", "dimension", dimension);
        else say(to, "msg.object.none");
    }

    /** {@code object delete <type>}: all scanned objects of that type; the trees somebody built only when asked for. */
    public static int delete(CommandContext<ServerCommandSource> ctx, String type, CommandOptions o) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        ObjectFilter filter = player == null ? null : filter(ctx, type, o);
        if (filter == null) return 0;
        ServerCommandSource src = ctx.getSource();
        Picked[] picked = {null};
        boolean[] none = {false};
        VoxelObjectSessionManager.getInstance().remove(player, objects -> {
            none[0] = objects.isEmpty();
            return (picked[0] = Picked.of(objects, filter)).keys;
        }, gone -> {
            if (none[0]) sayNoneHere(src, player);
            else if (gone.objects() == 0) say(src, "msg.object.none_match");
            else say(src, "msg.object.deleted", "objects", formatCount(gone.objects()), "count", formatCount(gone.blocks()));
            ObjectModificationCommandHandler.sayLeft(src, gone);
            picked[0].sayLeftOut(src);
        });
        return 1;
    }

    /** {@code object keep <type>}: takes the scanned objects of other types away; land and guesses stay. */
    public static int keep(CommandContext<ServerCommandSource> ctx, String type, CommandOptions o) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        ObjectFilter filter = player == null ? null : filter(ctx, type, o);
        if (filter == null) return 0;
        ServerCommandSource src = ctx.getSource();
        int[] n = new int[3];   // all, kept for the type, left as unsure
        VoxelObjectSessionManager.getInstance().remove(player, objects -> {
            n[0] = objects.size();
            List<String> gone = new ArrayList<>();
            objects.forEach((key, obj) -> {
                switch (filter.keep(obj)) {
                    case NO: gone.add(key); break;
                    case UNSURE: if (obj.objectType() != VoxelObjectType.TERRAIN_FEATURE) n[2]++; break;
                    default: n[1]++;
                }
            });
            if (n[1] == 0) gone.clear();   // nothing to keep: a slip, not a wish to clear the place
            return gone;
        }, gone -> {
            if (n[0] == 0) sayNoneHere(src, player);
            else if (n[1] == 0) say(src, "msg.object.none_match");
            else if (gone.objects() == 0) say(src, "msg.object.nothing_to_remove");
            else say(src, "msg.object.kept", "type", type, "kept", formatCount(n[1]), "objects", formatCount(gone.objects()),
                "count", formatCount(gone.blocks()));
            ObjectModificationCommandHandler.sayLeft(src, gone);
            if (n[2] > 0) say(src, "msg.object.left_unsure", "count", formatCount(n[2]));
        });
        return 1;
    }
}
