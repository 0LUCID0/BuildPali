package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.alias;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import com.google.gson.GsonBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.AliasCommands;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Aliases from one server to another: {@code /bp system alias export <names...|all>} gives one line of JSON
 * ({"buildpali_aliases":1,"aliases":{name: template}}) to click and copy, and saves it as a file in
 * config/buildpali/alias_exports; {@code /bp system alias import <json|file name>} takes either (a chat command is cut at
 * 256 characters: a long set goes by file).
 */
public final class AliasTransfer {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();   // "=" written as itself, not as an escape

    private AliasTransfer() {}

    static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("alias_exports");
    }

    /** The JSON for {@code aliases} (name -> template). */
    public static String encode(Map<String, String> aliases) {
        JsonObject root = new JsonObject();
        root.addProperty("buildpali_aliases", 1);
        root.add("aliases", GSON.toJsonTree(aliases));
        return GSON.toJson(root);
    }

    /** name -> template from the JSON; null when it is not such a line. */
    public static Map<String, String> decode(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("aliases")) return null;
            Map<String, String> out = new LinkedHashMap<>();
            for (var e : root.getAsJsonObject("aliases").entrySet()) out.put(e.getKey(), e.getValue().getAsString());
            return out;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static int executeExport(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) return 0;
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        String pid = player.getUuidAsString();
        String names = StringArgumentType.getString(ctx, "names").trim();
        Map<String, String> picked = new LinkedHashMap<>();
        var own = registry.getAliasesByOwnerView(pid);
        if (names.equalsIgnoreCase("all")) {
            picked.putAll(new TreeMap<>(own));
        } else {
            for (String n : names.split("[\\s,]+")) {
                var found = AliasCommands.lookup(source, registry, n);
                if (found == null) {
                    source.sendError(BuildPaliCoreFabricMod.msg("alias.not_found", "alias", n));
                    return 0;
                }
                picked.put(found.aliasName, found.template);
            }
        }
        if (picked.isEmpty()) {
            source.sendError(BuildPaliCoreFabricMod.msg("alias.export.none"));
            return 0;
        }
        String json = encode(picked);
        String file = "aliases-" + player.getName().getString() + "-" + System.currentTimeMillis() / 1000 + ".json";
        try {
            Files.createDirectories(dir());
            Files.writeString(dir().resolve(file), json, StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOG.warn("Could not save the alias export {}", file, e);
            file = "-";
        }
        String f = file;
        Text click = Text.literal("[" + BuildPaliCoreFabricMod.msg("alias.export.copy").getString() + "]").styled(s -> s
            .withColor(0x55FF55)
            .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, json))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.literal(json))));
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.export.done", "count", String.valueOf(picked.size()),
            "file", f).append(" ").append(click), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int executeImport(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        var player = source.getPlayer();
        if (player == null) return 0;
        String data = StringArgumentType.getString(ctx, "data").trim();
        String json = data;
        if (!data.startsWith("{")) {
            // a file name in config/buildpali/alias_exports or config/buildpali/presets (no path traversal)
            String rel = data.endsWith(".json") ? data : data + ".json";
            Path f = dir().resolve(rel).normalize();
            if (!f.startsWith(dir()) || !Files.isRegularFile(f)) {
                Path presetsDir = FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("presets");
                Path presetCandidate = presetsDir.resolve(rel).normalize();
                if (presetCandidate.startsWith(presetsDir) && Files.isRegularFile(presetCandidate)) {
                    f = presetCandidate;
                } else {
                    source.sendError(BuildPaliCoreFabricMod.msg("alias.import.no_file", "file", data));
                    return 0;
                }
            }
            try {
                json = Files.readString(f, StandardCharsets.UTF_8);
            } catch (Exception e) {
                LOG.warn("Could not read the alias import {}", f, e);
                source.sendError(BuildPaliCoreFabricMod.msg("alias.import.no_file", "file", data));
                return 0;
            }
        }
        Map<String, String> aliases = decode(json);
        if (aliases == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("alias.import.bad"));
            return 0;
        }
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        String pid = player.getUuidAsString(), pname = player.getName().getString();
        int added = 0;
        List<String> skipped = new ArrayList<>();
        for (var e : aliases.entrySet()) {
            String name = e.getKey().toLowerCase(Locale.ROOT);
            if (CommandUtils.isReservedCommandName(name) || !name.matches("[a-z0-9_\\-]+")) {
                skipped.add(name);
                continue;
            }
            try {
                AliasTemplate.parse(e.getValue());
            } catch (InputException refused) {
                // the reason inside our own line, without a second "[BP]"
                Object[] args = Arrays.copyOf(refused.getArgs(), refused.getArgs().length + 2);
                args[args.length - 2] = "prefix";
                args[args.length - 1] = "";
                source.sendError(BuildPaliCoreFabricMod.msg("alias.import.refused", "name", name,
                    "reason", BuildPaliCoreFabricMod.msg(refused.getKey(), args).getString().trim()));
                skipped.add(name);
                continue;
            }
            if (AliasCommands.refuseLoop(source, registry, name, e.getValue())) {
                skipped.add(name);
                continue;
            }
            if (registry.registerAlias(pid, pname, name, e.getValue())) {
                DynamicRootCommandManager.mountAlias(source.getServer(), name, e.getValue(), pid);
                added++;
            } else {
                skipped.add(name);   // you have one of that name already
            }
        }
        if (added > 0) BuildPaliCoreFabricMod.saveAliases();
        int a = added;
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("alias.import.done", "count", String.valueOf(a),
            "skipped", skipped.isEmpty() ? "-" : String.join(", ", skipped)), false);
        return a > 0 ? Command.SINGLE_SUCCESS : 0;
    }

}
