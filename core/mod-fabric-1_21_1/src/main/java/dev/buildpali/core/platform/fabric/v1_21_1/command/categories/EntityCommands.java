package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.service.system.FabricLandProtectionService;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PositionChoices;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.CommandOptions.Kind;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.service.DisplayEdits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EntityHistory;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import net.minecraft.text.Texts;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/**
 * The {@code /bp entity} commands: displays, armor stands and markers placed and edited by command as in the editor.
 *
 * <p>Parts:
 * <ul>
 *   <li>the tree: list, place, set, move, rotate, scale, clone, reset, edit, delete</li>
 *   <li>the options of {@code place} and {@code edit}, named as in the entity's data, and their checks</li>
 *   <li>the runs: the targets the editor can change, and what is said back</li>
 * </ul>
 *
 * <p>The edits themselves are {@link DisplayEdits}', so a command and the editor's panel cannot differ.</p>
 */
public final class EntityCommands {
    private EntityCommands() {}

    /** The most entities one command changes; each one's data is kept for undo. */
    private static final int MAX_TARGETS = DisplayEdits.MAX_ROTATED_DISPLAYS;
    private static final int LISTED = 10;

    private static final Map<String, Kind> ANY_DISPLAY = OptionsArgument.declare(
        "billboard", Kind.VALUE, "brightness", Kind.VALUE, "view_range", Kind.NUMBER);
    private static final Map<String, Kind> TEXT = OptionsArgument.declare(
        "alignment", Kind.VALUE, "background", Kind.VALUE, "line_width", Kind.WHOLE, "shadow", Kind.BOOLEAN, "see_through", Kind.BOOLEAN);
    private static final Map<String, Kind> STAND_SWITCHES = OptionsArgument.declare(
        "arms", Kind.BOOLEAN, "base_plate", Kind.BOOLEAN, "small", Kind.BOOLEAN, "invisible", Kind.BOOLEAN, "gravity", Kind.BOOLEAN);
    /** Option to pose part, turned by {@code x,y,z} degrees. */
    private static final Map<String, String> POSE = pose();

    private static final Map<String, Kind> PLACE = OptionsArgument.declare("at", Kind.WHOLE, "scale", Kind.NUMBER, "yaw", Kind.NUMBER, "seed", Kind.WHOLE);
    private static final Map<String, Kind> PLACE_DISPLAY = together(PLACE, ANY_DISPLAY);
    private static final Map<String, Kind> PLACE_TEXT = together(PLACE_DISPLAY, TEXT);
    private static final Map<String, Kind> PLACE_STAND = together(
        OptionsArgument.declare("at", Kind.WHOLE, "yaw", Kind.NUMBER, "seed", Kind.WHOLE), STAND_SWITCHES, poseOptions());
    private static final Map<String, Kind> EDIT = together(ANY_DISPLAY, TEXT, STAND_SWITCHES, poseOptions());

    private static final String[] BILLBOARDS = {"fixed", "vertical", "horizontal", "center"};
    private static final String[] ALIGNMENTS = {"left", "center", "right"};
    private static final Map<String, String[]> VALUES = Map.of("billboard", BILLBOARDS, "alignment", ALIGNMENTS,
        "background", new String[]{"standard", "none", "80000000"}, "brightness", new String[]{"world", "15"});

    private static Map<String, String> pose() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("head", "Head");
        m.put("body", "Body");
        m.put("left_arm", "LeftArm");
        m.put("right_arm", "RightArm");
        m.put("left_leg", "LeftLeg");
        m.put("right_leg", "RightLeg");
        return m;
    }

    private static Map<String, Kind> poseOptions() {
        Map<String, Kind> m = new LinkedHashMap<>();
        for (String part : POSE.keySet()) m.put(part, Kind.NUMBER);
        return m;
    }

    @SafeVarargs
    private static Map<String, Kind> together(Map<String, Kind>... parts) {
        Map<String, Kind> all = new LinkedHashMap<>();
        for (Map<String, Kind> part : parts) all.putAll(part);
        return all;
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent) {
        LiteralArgumentBuilder<ServerCommandSource> entity = CommandManager.literal("entity")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "entity"));

        // /bp entity list [radius] [at=]
        entity.then(CommandManager.literal("list")
            .executes(ctx -> list(ctx, 16, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.searchRadius()),
                OptionsArgument.AT, (ctx, o) -> list(ctx, NumberArguments.searchRadius(ctx, "radius"), o)))
            .then(OptionsArgument.slot(OptionsArgument.AT, (ctx, o) -> list(ctx, 16, o))));

        // /bp entity place block <block> | item <item> | text "<line>" ... | armorstand [options]
        entity.then(literal("place")
            .then(CommandManager.literal("block").then(OptionsArgument.attach(block(), PLACE_DISPLAY, VALUES,
                (ctx, o) -> place(ctx, "block", PatternArgumentType.getPattern(ctx, "block"), o))))
            .then(CommandManager.literal("item").then(OptionsArgument.attach(item(), PLACE_DISPLAY, VALUES,
                (ctx, o) -> place(ctx, "item", IdentifierArgumentType.getIdentifier(ctx, "item").toString(), o))))
            .then(CommandManager.literal("text").then(lines(PLACE_TEXT, (ctx, text, o) -> place(ctx, "text", text, o))))
            .then(OptionsArgument.attach(CommandManager.literal("armorstand"), PLACE_STAND, EntityCommands::placeStand)));

        // /bp entity set block <targets> <block> | item <targets> <item> | text <targets> "<line>" ...: what a display shows
        entity.then(literal("set")
            .then(CommandManager.literal("block").then(targets().then(block()
                .executes(ctx -> set(ctx, "block", PatternArgumentType.getPattern(ctx, "block"))))))
            .then(CommandManager.literal("item").then(targets().then(item()
                .executes(ctx -> set(ctx, "item", IdentifierArgumentType.getIdentifier(ctx, "item").toString())))))
            .then(CommandManager.literal("text").then(targets().then(lines(null, (ctx, text, o) -> set(ctx, "text", text))))));

        // /bp entity move <targets> <dx> <dy> <dz>, clone <targets> [dx dy dz]
        entity.then(literal("move").then(targets().then(offset(EntityCommands::move))));
        entity.then(literal("clone").then(targets()
            .executes(ctx -> copy(ctx, 0.5, 0, 0))
            .then(offset(EntityCommands::copy))));

        // /bp entity rotate <targets> <angle> [axis]: several turn about their middle, the way edit rotate turns blocks
        entity.then(literal("rotate").then(targets()
            .then(CommandManager.argument("angle", DoubleArgumentType.doubleArg(-360, 360))
                .suggests((ctx, b) -> CommandSource.suggestMatching(List.of("90", "180", "270", "-90", "22.5"), b))
                .executes(ctx -> rotate(ctx, "y"))
                .then(CommandManager.argument("axis", AxisArgumentType.axis())
                    .executes(ctx -> rotate(ctx, AxisArgumentType.getAxis(ctx, "axis")))))));

        // /bp entity scale <targets> <x> [y z]: times the size now; several grow about their middle
        entity.then(literal("scale").then(targets()
            .then(factor("x").executes(ctx -> scale(ctx, number(ctx, "x"), number(ctx, "x"), number(ctx, "x")))
                .then(factor("y").then(factor("z")
                    .executes(ctx -> scale(ctx, number(ctx, "x"), number(ctx, "y"), number(ctx, "z"))))))));

        entity.then(literal("reset").then(targets().executes(EntityCommands::reset)));
        entity.then(literal("delete").then(targets().executes(EntityCommands::delete)));

        // /bp entity edit <targets> name=value ...
        entity.then(literal("edit").then(targets().then(OptionsArgument.slot(EDIT, VALUES, EntityCommands::edit))));

        parent.then(entity);
    }

    private static LiteralArgumentBuilder<ServerCommandSource> literal(String op) {
        return CommandManager.literal(op).executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "entity", op));
    }

    private static RequiredArgumentBuilder<ServerCommandSource, ?> targets() {
        return CommandManager.argument("targets", EntityArgumentType.entities());
    }

    private static RequiredArgumentBuilder<ServerCommandSource, String> block() {
        return CommandManager.argument("block", PatternArgumentType.pattern());
    }

    private static RequiredArgumentBuilder<ServerCommandSource, ?> item() {
        return CommandManager.argument("item", IdentifierArgumentType.identifier())
            .suggests((ctx, b) -> CommandSource.suggestIdentifiers(Registries.ITEM.getIds(), b));
    }

    private static RequiredArgumentBuilder<ServerCommandSource, Double> factor(String name) {
        return CommandManager.argument(name, DoubleArgumentType.doubleArg(0.05, 16));
    }

    private static double number(CommandContext<ServerCommandSource> ctx, String name) {
        return DoubleArgumentType.getDouble(ctx, name);
    }

    @FunctionalInterface
    private interface Offset {
        int run(CommandContext<ServerCommandSource> ctx, double dx, double dy, double dz) throws CommandSyntaxException;
    }

    private static RequiredArgumentBuilder<ServerCommandSource, Double> offset(Offset run) {
        return CommandManager.argument("dx", DoubleArgumentType.doubleArg(-256, 256))
            .then(CommandManager.argument("dy", DoubleArgumentType.doubleArg(-256, 256))
                .then(CommandManager.argument("dz", DoubleArgumentType.doubleArg(-256, 256))
                    .executes(ctx -> run.run(ctx, number(ctx, "dx"), number(ctx, "dy"), number(ctx, "dz")))));
    }

    @FunctionalInterface
    private interface Lines {
        int run(CommandContext<ServerCommandSource> ctx, String text, CommandOptions options) throws CommandSyntaxException;
    }

    /** Up to four quoted lines, as {@code near sign} takes them, then the options (none when {@code declared} is null). */
    private static RequiredArgumentBuilder<ServerCommandSource, String> lines(Map<String, Kind> declared, Lines run) {
        RequiredArgumentBuilder<ServerCommandSource, String> all = null;
        for (int i = 4; i >= 1; i--) {
            var line = CommandManager.argument("line" + i, StringArgumentType.string());
            if (all != null) line.then(all);   // before the options slot: a quoted line is not an option
            final int count = i;
            OptionsArgument.Run each = (ctx, o) -> {
                StringJoiner text = new StringJoiner("\n");
                for (int n = 1; n <= count; n++) text.add(StringArgumentType.getString(ctx, "line" + n));
                return run.run(ctx, text.toString(), o);
            };
            all = declared == null ? line.executes(ctx -> each.run(ctx, CommandOptions.none()))
                : OptionsArgument.attach(line, declared, VALUES, each);
        }
        return all;
    }

    // ---- runs

    @FunctionalInterface
    private interface Edit {
        int run() throws CommandSyntaxException;
    }

    /**
     * Runs {@code edit} behind the player's earlier edits. An undo waits in that queue and takes back the newest step
     * when its turn comes: an entity changed at once in the meantime lost that change instead.
     */
    private static int inTurn(CommandContext<ServerCommandSource> ctx, Edit edit) throws CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        return PlayerWorkQueue.getOrCreate(source.getPlayerOrThrow().getUuidAsString()).runInTurn(source.getServer(), JobFootprint.NO_BLOCKS, "entity", () -> {
            try {
                return edit.run();
            } catch (InputException e) {
                source.sendError(BuildPaliCoreFabricMod.msg(e.getKey(), e.getArgs()));
                return 0;
            } catch (CommandSyntaxException e) {
                source.sendError(Texts.toText(e.getRawMessage()));
                return 0;
            }
        });
    }

    private static int list(CommandContext<ServerCommandSource> ctx, int radius, CommandOptions options) throws CommandSyntaxException {
        ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        Vec3d centre = at == null ? player.getPos() : Vec3d.ofCenter(new BlockPos(at[0], at[1], at[2]));
        double reach = Math.min(radius, EditLimits.of(player).maxSearchRadius());
        List<Entity> found = new ArrayList<>(player.getServerWorld().getOtherEntities(null, Box.of(centre, reach * 2, reach * 2, reach * 2),
            e -> DisplayEdits.isManagedEntity(e) && e.squaredDistanceTo(centre) <= reach * reach));
        found.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(centre)));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.entity.list", "count", found.size(), "radius", (int) reach), false);
        for (Entity e : found.subList(0, Math.min(LISTED, found.size()))) {
            String id = e.getUuidAsString();
            player.sendMessage(Text.empty().append("- ").append(e.getDisplayName())
                .append(String.format(Locale.ROOT, " %.1f %.1f %.1f", e.getX(), e.getY(), e.getZ()))
                .styled(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/bp entity edit " + id + " "))), false);
        }
        return found.size();
    }

    /** The cell {@code at=} names, or the placement point; null after telling the player what is wrong. */
    private static BlockPos cell(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity player, CommandOptions options) {
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return null;
        if (at != null) return new BlockPos(at[0], at[1], at[2]);
        BlockPos3i p = Placement.resolve(player);
        return new BlockPos(p.getX(), p.getY(), p.getZ());
    }

    /** A placement resolves choices once at its final cell and reports a generated seed only after it succeeds. */
    private record PlacementValues(CommandOptions options, Long generatedSeed) {
        static PlacementValues resolve(CommandOptions options, BlockPos at) {
            String written = options.value("seed", null);
            boolean chooses = options.values().values().stream().anyMatch(PositionChoices::isChoice);
            if (written == null && !chooses) return new PlacementValues(options, null);
            long seed;
            try {
                seed = written == null ? PositionRandom.freshSeed() : Long.parseLong(written);
            } catch (NumberFormatException e) {
                throw new InputException("msg.engine.bad_seed", "Invalid seed: " + written, "word", written);
            }
            BlockPos3i pos = BlockPos3i.of(at.getX(), at.getY(), at.getZ());
            CommandOptions resolved = options.mapValues((name, value) -> PositionChoices.isChoice(value)
                ? PositionChoices.at(value, name, seed, pos) : value);
            return new PlacementValues(resolved, written == null ? seed : null);
        }

        int placed(CommandContext<ServerCommandSource> ctx) {
            int count = said(ctx, "msg.entity.placed", 1);
            if (generatedSeed != null) ctx.getSource().sendFeedback(() -> Text.literal("seed=" + generatedSeed), false);
            return count;
        }
    }

    private static int place(CommandContext<ServerCommandSource> ctx, String kind, String content, CommandOptions options)
            throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            BlockPos at = cell(ctx, player, options);
            if (at == null) return 0;
            PlacementValues values = PlacementValues.resolve(options, at);
            Double scale = number(ctx, values.options(), "scale", 1, 0.05, 16);
            Double yaw = scale == null ? null : number(ctx, values.options(), "yaw", 0, -360, 360);
            String look = yaw == null ? null : look(ctx, values.options());
            if (look == null || !DisplayEdits.spawn(player, at, kind, content, scale.floatValue(), yaw.floatValue(), look)) return 0;
            return values.placed(ctx);
        });
    }

    private static int placeStand(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
            BlockPos at = cell(ctx, player, options);
            if (at == null) return 0;
            PlacementValues values = PlacementValues.resolve(options, at);
            Double yaw = number(ctx, values.options(), "yaw", 0, -360, 360);
            NbtCompound nbt = yaw == null ? null : stand(ctx, values.options());
            if (nbt == null) return 0;
            if (!FabricLandProtectionService.mayPlace(player, at)) return 0;
            nbt.putString("id", "minecraft:armor_stand");
            Entity e = EntityType.loadEntityWithPassengers(nbt, player.getServerWorld(), made -> {
                made.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw.floatValue(), 0f);
                return made;
            });
            if (e == null || !player.getServerWorld().spawnNewEntityAndPassengers(e)) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.display.place_failed"));
                return 0;
            }
            EntityHistory.record(player, "Place armor stand", List.of(new EntityHistory.Change(e.getUuid(), null, EntityHistory.snapshot(e))));
            return values.placed(ctx);
        });
    }

    private static int set(CommandContext<ServerCommandSource> ctx, String kind, String content) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            List<Entity> found = found(ctx);
            if (found.isEmpty()) return 0;
            int changed = DisplayEdits.fill(ctx.getSource().getPlayerOrThrow(), found, kind, content);
            return changed < 0 ? 0 : said(ctx, "msg.entity.set", changed);
        });
    }

    private static int move(CommandContext<ServerCommandSource> ctx, double dx, double dy, double dz) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            return transform(ctx, found(ctx), "pos=" + dx + "," + dy + "," + dz, "msg.entity.moved");
        });
    }

    private static int copy(CommandContext<ServerCommandSource> ctx, double dx, double dy, double dz) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            List<Entity> found = found(ctx);
            return found.isEmpty() ? 0 : said(ctx, "msg.entity.cloned", DisplayEdits.copy(ctx.getSource().getPlayerOrThrow(), found, dx, dy, dz));
        });
    }

    private static int rotate(CommandContext<ServerCommandSource> ctx, String axis) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            double angle = number(ctx, "angle");
            List<Entity> found = found(ctx);
            return transform(ctx, found, "rot=" + ("x".equals(axis) ? angle : 0) + "," + ("y".equals(axis) ? angle : 0) + ","
                + ("z".equals(axis) ? angle : 0) + middle(found), "msg.entity.rotated");
        });
    }

    private static int scale(CommandContext<ServerCommandSource> ctx, double x, double y, double z) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            List<Entity> found = displays(ctx);
            return transform(ctx, found, "scale=" + x + "," + y + "," + z + middle(found), "msg.entity.scaled");
        });
    }

    private static int reset(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            return transform(ctx, displays(ctx), "reset=1", "msg.entity.reset");
        });
    }

    private static int transform(CommandContext<ServerCommandSource> ctx, List<Entity> found, String spec, String said)
            throws CommandSyntaxException {
        return found.isEmpty() ? 0 : said(ctx, said, DisplayEdits.transform(ctx.getSource().getPlayerOrThrow(), found, spec));
    }

    private static int delete(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            List<Entity> found = found(ctx);
            if (found.isEmpty()) return 0;
            return said(ctx, "msg.entity.deleted", DisplayEdits.delete(ctx.getSource().getPlayerOrThrow(), found));
        });
    }

    private static int edit(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws CommandSyntaxException {
        return inTurn(ctx, () -> {
            String look = look(ctx, options);
            NbtCompound stand = look == null ? null : stand(ctx, options);
            if (stand == null) return 0;
            List<Entity> found = found(ctx);
            return found.isEmpty() ? 0
                : said(ctx, "msg.entity.edited", DisplayEdits.options(ctx.getSource().getPlayerOrThrow(), found, look, stand));
        });
    }

    /** The targets the editor can change; empty after telling the player there is none, or too many. */
    private static List<Entity> found(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        List<Entity> found = new ArrayList<>();
        for (Entity e : EntityArgumentType.getEntities(ctx, "targets")) {
            // the player's undo works in the world the player is in
            if (DisplayEdits.isManagedEntity(e) && e.getWorld() == ctx.getSource().getPlayerOrThrow().getWorld()) found.add(e);
        }
        if (!found.isEmpty() && found.size() <= MAX_TARGETS) return found;
        ctx.getSource().sendError(found.isEmpty() ? BuildPaliCoreFabricMod.msg("msg.entity.none")
            : BuildPaliCoreFabricMod.msg("msg.entity.too_many", "count", found.size(), "max", MAX_TARGETS));
        return List.of();
    }

    private static List<Entity> displays(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        List<Entity> all = found(ctx);
        List<Entity> found = all.stream().filter(DisplayEntity.class::isInstance).toList();
        if (found.isEmpty() && !all.isEmpty()) ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.entity.not_for_these"));
        return found;
    }

    /** The point several entities turn and grow about, as the edits read it; nothing for one, which stays in its place. */
    private static String middle(List<Entity> found) {
        if (found.size() < 2) return "";
        Box box = null;
        for (Entity e : found) {
            Box at = new Box(e.getPos(), e.getPos());
            box = box == null ? at : box.union(at);
        }
        Vec3d c = box.getCenter();
        return ";pivot=" + c.x + "," + c.y + "," + c.z;
    }

    private static int said(CommandContext<ServerCommandSource> ctx, String key, int count) {
        if (count == 0) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.entity.not_for_these"));
            return 0;
        }
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg(key, "count", count), false);
        return count;
    }

    // ---- options

    /** The display options given, as {@link DisplayEdits} reads them; null after telling the player what is wrong. */
    private static String look(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        StringJoiner spec = new StringJoiner(";");
        if (options.has("billboard")) {
            String v = OptionsArgument.choice(ctx, options, "billboard", null, BILLBOARDS);
            if (v == null) return null;
            spec.add("billboard=" + v);
        }
        if (options.has("alignment")) {
            String v = OptionsArgument.choice(ctx, options, "alignment", null, ALIGNMENTS);
            if (v == null) return null;
            spec.add("align=" + v);
        }
        if (options.has("brightness")) {
            String v = options.value("brightness", "");
            if (!v.matches("world|\\d|1[0-5]")) return refused(ctx, "brightness", v, "world, 0..15");
            String level = "world".equals(v) ? "-1" : v;
            spec.add("bright_b=" + level).add("bright_s=" + level);
        }
        if (options.has("background")) {
            String v = options.value("background", "").toLowerCase(Locale.ROOT);
            if (!v.matches("standard|none|([0-9a-f]{2})?[0-9a-f]{6}")) return refused(ctx, "background", v, "standard, none, RRGGBB, AARRGGBB");
            spec.add("background=" + ("none".equals(v) ? "0" : v.length() == 6 ? "ff" + v : v));
        }
        for (String range : new String[]{"view_range", "line_width"}) {
            if (!options.has(range)) continue;
            boolean width = "line_width".equals(range);
            Double v = number(ctx, options, range, 0, width ? 20 : 0.05, width ? 600 : 16);
            if (v == null) return null;
            spec.add(range + "=" + (width ? String.valueOf(Math.round(v)) : String.valueOf(v)));
        }
        for (String toggle : new String[]{"shadow", "see_through"}) {
            if (options.has(toggle)) spec.add(toggle + "=" + (options.flag(toggle) ? "1" : "0"));
        }
        return spec.toString();
    }

    /** The armor stand's data the options give; null after telling the player what is wrong. */
    private static NbtCompound stand(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        NbtCompound nbt = new NbtCompound();
        if (options.has("arms")) nbt.putBoolean("ShowArms", options.flag("arms"));
        if (options.has("base_plate")) nbt.putBoolean("NoBasePlate", !options.flag("base_plate"));
        if (options.has("small")) nbt.putBoolean("Small", options.flag("small"));
        if (options.has("invisible")) nbt.putBoolean("Invisible", options.flag("invisible"));
        if (options.has("gravity")) nbt.putBoolean("NoGravity", !options.flag("gravity"));
        NbtCompound pose = new NbtCompound();
        for (Map.Entry<String, String> part : POSE.entrySet()) {
            if (!options.has(part.getKey())) continue;
            String v = options.value(part.getKey(), "");
            String[] turns = v.split(",", -1);
            NbtList list = new NbtList();
            try {
                for (String turn : turns) {
                    float degrees = Float.parseFloat(turn.trim());
                    if (Math.abs(degrees) <= 360) list.add(NbtFloat.of(degrees));   // false for NaN
                }
            } catch (NumberFormatException e) {
                list.clear();
            }
            if (turns.length != 3 || list.size() != 3) {
                refused(ctx, part.getKey(), v, "x,y,z (-360..360)");
                return null;
            }
            pose.put(part.getValue(), list);
        }
        if (!pose.isEmpty()) nbt.put("Pose", pose);
        return nbt;
    }

    private static Double number(CommandContext<ServerCommandSource> ctx, CommandOptions options, String name, double fallback,
                                 double min, double max) {
        if (!options.has(name)) return fallback;
        String raw = options.value(name, "");
        try {
            double v = Double.parseDouble(raw);
            if (v >= min && v <= max) return v;
        } catch (NumberFormatException ignored) {
            // told below, with the range
        }
        refused(ctx, name, raw, String.format(Locale.ROOT, "%s..%s", trimmed(min), trimmed(max)));
        return null;
    }

    private static String trimmed(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static String refused(CommandContext<ServerCommandSource> ctx, String name, String value, String allowed) {
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", name + "=" + value, "allowed", allowed));
        return null;
    }
}
