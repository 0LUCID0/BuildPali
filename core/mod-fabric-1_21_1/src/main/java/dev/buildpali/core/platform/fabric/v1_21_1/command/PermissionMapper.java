package dev.buildpali.core.platform.fabric.v1_21_1.command;

import net.minecraft.server.command.ServerCommandSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Loads a CSV of command path -> permission node and exposes a .requires predicate generator.
 * CSV format: command_path,node
 * e.g. bp.args.global,buildpali.args.global
 */
public final class PermissionMapper {
    private PermissionMapper() {}

    private static final Map<String, String> mapping = new HashMap<>();
    private static Path csvPath = null;
    private static volatile dev.buildpali.core.logic.permission.PermissionMapper delegate = null;

    public static void init(Path configDir) {
        try {
            Path p = configDir.resolve("buildpali").resolve("permission_nodes.csv");
            csvPath = p;
            if (!Files.exists(p)) {
                // create default file with some suggested nodes
                try {
                    Files.createDirectories(p.getParent());
                    StringBuilder sb = new StringBuilder();
                    sb.append("bp.args.global,buildpali.args.global\n");
                    sb.append("bp.alias.listall,buildpali.alias.listall\n");
                    sb.append("bp.alias.global,buildpali.alias.global\n");
                    sb.append("bp.alias.unglobal,buildpali.alias.unglobal\n");
                    sb.append("bp.ai.generate,buildpali.ai.generate\n");
                    sb.append("bp.ai.chat,buildpali.ai.chat\n");
                    sb.append("bp.terrain.brush,buildpali.terrain.brush\n");
                    sb.append("bp.terrain.generate,buildpali.terrain.generate\n");
                    sb.append("bp.schem.save,buildpali.schem.save\n");
                    sb.append("bp.schem.load,buildpali.schem.load\n");
                    sb.append("bp.schem.list,buildpali.schem.list\n");
                    sb.append("bp.schem.delete,buildpali.schem.delete\n");
                    Files.writeString(p, sb.toString());
                } catch (IOException ignored) {}
            }
            load();
        } catch (Throwable ignored) {}
    }

    private static void load() {
        mapping.clear();
        if (csvPath == null) return;
        if (!Files.exists(csvPath)) return;
        try (BufferedReader r = Files.newBufferedReader(csvPath)) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] parts = line.split(",", 2);
                if (parts.length < 2) continue;
                String cmd = parts[0].trim();
                String node = parts[1].trim();
                if (!cmd.isEmpty() && !node.isEmpty()) mapping.put(cmd, node);
            }
            // create core delegate for lookups (preserves this module's mapping)
            delegate = new dev.buildpali.core.logic.permission.PermissionMapper(new HashMap<>(mapping));
        } catch (IOException ignored) {}
    }

    public static Predicate<ServerCommandSource> getRequirement(String commandPath, int fallbackLevel) {
        String node = null;
        // Prefer core delegate if available
        dev.buildpali.core.logic.permission.PermissionMapper d = delegate;
        if (d != null) {
            node = d.getPermission(commandPath).orElse(null);
        } else {
            node = mapping.get(commandPath);
        }

        if (node != null && !node.isBlank()) {
            final String nodeFinal = node;
            return src -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.hasPermission(src, nodeFinal, fallbackLevel);
        }
        // fallback: try to construct a default node from commandPath
        try {
            String candidate = commandPath.replace(' ', '.').replaceAll("\\.\\.", ".");
            if (candidate.startsWith("bp.")) candidate = "buildpali." + candidate.substring(3);
            final String candidateFinal = candidate;
            return src -> dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.hasPermission(src, candidateFinal, fallbackLevel);
        } catch (Throwable t) {
            return src -> src.hasPermissionLevel(fallbackLevel);
        }
    }
}
