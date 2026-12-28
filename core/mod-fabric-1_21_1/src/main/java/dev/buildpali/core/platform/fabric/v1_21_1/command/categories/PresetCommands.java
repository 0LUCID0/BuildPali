package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.buildpali.core.logic.preset.PresetPack;
import dev.buildpali.core.logic.preset.PresetPackCodec;
import dev.buildpali.core.logic.preset.PresetPackManager;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.PresetPackService;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Unified preset pack command family ({@code GUI_SCREEN_SPEC.md} L37):
 * {@code /bp custom preset list | info <pack> | import [overwrite] <file|json> | export <name> [types...|all] | on <pack> | off <pack> | delete <pack>}
 */
public final class PresetCommands {

    private PresetCommands() {}

    private static final SuggestionProvider<ServerCommandSource> PACK_SUGGESTIONS = (ctx, builder) -> {
        List<PresetPack> packs = PresetPackService.getInstance().listPacks();
        return CommandSource.suggestMatching(packs.stream().map(PresetPack::getName), builder);
    };

    public static void register(LiteralArgumentBuilder<ServerCommandSource> custom, CommandDispatcher<ServerCommandSource> dispatcher) {
        assert dispatcher != null;
        LiteralArgumentBuilder<ServerCommandSource> preset = CommandManager.literal("preset")
            .executes(PresetCommands::executeList);

        preset.then(CommandManager.literal("list").executes(PresetCommands::executeList));

        preset.then(CommandManager.literal("info")
            .then(CommandManager.argument("pack", StringArgumentType.word())
                .suggests(PACK_SUGGESTIONS)
                .executes(PresetCommands::executeInfo)));

        preset.then(CommandManager.literal("import")
            .requires(src -> BuildPaliCoreFabricMod.hasPermission(src, "buildpali.preset.manage", 2))
            .then(CommandManager.literal("overwrite")
                .then(CommandManager.argument("data", StringArgumentType.greedyString())
                    .executes(ctx -> executeImport(ctx, true))))
            .then(CommandManager.argument("data", StringArgumentType.greedyString())
                .executes(ctx -> executeImport(ctx, false))));

        preset.then(CommandManager.literal("export")
            .requires(src -> BuildPaliCoreFabricMod.hasPermission(src, "buildpali.preset.manage", 2))
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> executeExport(ctx, "all"))
                .then(CommandManager.argument("types", StringArgumentType.greedyString())
                    .executes(ctx -> executeExport(ctx, StringArgumentType.getString(ctx, "types"))))));

        preset.then(CommandManager.literal("on")
            .requires(src -> BuildPaliCoreFabricMod.hasPermission(src, "buildpali.preset.manage", 2))
            .then(CommandManager.argument("pack", StringArgumentType.word())
                .suggests(PACK_SUGGESTIONS)
                .executes(ctx -> executeToggle(ctx, true))));

        preset.then(CommandManager.literal("off")
            .requires(src -> BuildPaliCoreFabricMod.hasPermission(src, "buildpali.preset.manage", 2))
            .then(CommandManager.argument("pack", StringArgumentType.word())
                .suggests(PACK_SUGGESTIONS)
                .executes(ctx -> executeToggle(ctx, false))));

        preset.then(CommandManager.literal("delete")
            .requires(src -> BuildPaliCoreFabricMod.hasPermission(src, "buildpali.preset.manage", 2))
            .then(CommandManager.argument("pack", StringArgumentType.word())
                .suggests(PACK_SUGGESTIONS)
                .executes(PresetCommands::executeRemove)));

        custom.then(preset);
    }

    private static int executeList(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        PresetPackService svc = PresetPackService.getInstance();
        List<PresetPack> packs = svc.listPacks();
        if (packs.isEmpty()) {
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.list_empty"), false);
            return 1;
        }
        src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.list_header", "count", String.valueOf(packs.size())), false);
        for (PresetPack pack : packs) {
            boolean enabled = svc.isEnabled(pack.getName());
            src.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
                enabled ? "msg.preset.list_entry_on" : "msg.preset.list_entry_off",
                "name", pack.getName(),
                "file", packSource(pack),
                "summary", pack.sectionSummary()), false);
            tellWhyOff(src, pack.getName());
        }
        return 1;
    }

    private static int executeInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "pack");
        PresetPackService svc = PresetPackService.getInstance();
        PresetPack pack = svc.getPack(name);
        if (pack == null) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.not_found", "name", name));
            return 0;
        }
        boolean enabled = svc.isEnabled(pack.getName());
        src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.info",
            "name", pack.getName(),
            "state", enabled ? "ON" : "OFF",
            "file", packSource(pack),
            "summary", pack.sectionSummary()), false);
        tellWhyOff(src, pack.getName());
        return 1;
    }

    /** A pack that starts off beside an installed mod says so, and how to switch it on. */
    private static void tellWhyOff(ServerCommandSource src, String name) {
        String mod = PresetPackService.getInstance().offBecauseOf(name);
        if (!mod.isEmpty()) src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.off_with_mod", "mod", mod, "name", name), false);
    }

    private static int executeImport(CommandContext<ServerCommandSource> ctx, boolean overwrite) {
        ServerCommandSource src = ctx.getSource();
        String data = StringArgumentType.getString(ctx, "data").trim();
        String json = data;
        String fallbackName = "imported";
        if (!data.startsWith("{")) {
            Path presetsDir = PresetPackService.getInstance().getPresetsDir();
            if (presetsDir == null) {
                presetsDir = FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("presets");
            }
            String relName = data.endsWith(".json") ? data : data + ".json";
            Path candidate = presetsDir.resolve(relName).normalize();
            if (!candidate.startsWith(presetsDir) || !Files.isRegularFile(candidate)) {
                Path legacyDir = FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("alias_exports");
                Path legacyCandidate = legacyDir.resolve(relName).normalize();
                if (legacyCandidate.startsWith(legacyDir) && Files.isRegularFile(legacyCandidate)) {
                    candidate = legacyCandidate;
                } else {
                    src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.import_no_file", "file", data));
                    return 0;
                }
            }
            fallbackName = stripExt(candidate.getFileName().toString());
            try {
                json = Files.readString(candidate, StandardCharsets.UTF_8);
            } catch (Exception e) {
                src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.import_no_file", "file", data));
                return 0;
            }
        }
        PresetPackManager.ImportResult res = PresetPackService.getInstance().importPack(json, fallbackName, overwrite);
        if (res.hasConflicts) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.import_conflict",
                "conflicts", String.join(", ", res.conflicts),
                "target", data));
            return 0;
        }
        if (!res.imported) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.import_bad"));
            return 0;
        }
        RootAliasCommands.refreshPacks(src.getServer());
        src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.import_done",
            "file", res.fileName,
            "count", String.valueOf(res.entries)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeExport(CommandContext<ServerCommandSource> ctx, String rawTypes) {
        ServerCommandSource src = ctx.getSource();
        var player = src.getPlayer();
        if (player == null) {
            src.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        Set<String> types = new LinkedHashSet<>();
        if (rawTypes != null && !rawTypes.isBlank()) {
            for (String tok : rawTypes.toLowerCase(Locale.ROOT).split("[\\s,]+")) {
                if (!tok.isEmpty()) types.add(tok);
            }
        }
        PresetPackManager.ImportResult res = PresetPackService.getInstance()
            .exportFromPlayer(player.getUuidAsString(), name, types);
        if (!res.imported) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.export_failed"));
            return 0;
        }
        PresetPack saved = PresetPackService.getInstance().getPack(name);
        String compactJson = saved != null ? PresetPackCodec.encodeCompact(saved) : "{}";
        Text copyBtn = Text.literal("[" + BuildPaliCoreFabricMod.msg("alias.export.copy").getString() + "]").styled(s -> s
            .withColor(0x55FF55)
            .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, compactJson))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal(compactJson))));
        src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.export_done",
            "file", res.fileName,
            "count", String.valueOf(res.entries)).append(" ").append(copyBtn), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeToggle(CommandContext<ServerCommandSource> ctx, boolean enable) {
        ServerCommandSource src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "pack");
        if (!PresetPackService.getInstance().setEnabled(name, enable)) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.not_found", "name", name));
            return 0;
        }
        RootAliasCommands.refreshPacks(src.getServer());
        src.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
            enable ? "msg.preset.enabled" : "msg.preset.disabled", "name", name), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int executeRemove(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource src = ctx.getSource();
        String name = StringArgumentType.getString(ctx, "pack");
        if (PresetPackService.getInstance().isBuiltIn(name)) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.built_in", "name", name));
            return 0;
        }
        if (!PresetPackService.getInstance().removePack(name)) {
            src.sendError(BuildPaliCoreFabricMod.msg("msg.preset.not_found", "name", name));
            return 0;
        }
        RootAliasCommands.refreshPacks(src.getServer());
        src.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.preset.removed", "name", name), false);
        return Command.SINGLE_SUCCESS;
    }

    private static String stripExt(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /** Where a pack comes from: its file in the presets folder, or the mod itself. */
    private static String packSource(dev.buildpali.core.logic.preset.PresetPack pack) {
        String file = pack.getSourceFile();
        return file == null || file.isEmpty() ? BuildPaliCoreFabricMod.msg("msg.preset.source_built_in").getString() : file;
    }
}
