package dev.buildpali.ai.logic.mcp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.buildpali.ai.logic.command.CommandAstValidator;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandContext;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandRegistry;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.command.syntax.CommandValidation;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.api.world.BlockPos3i;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handles MCP {@code command.list}, {@code command.run}, and {@code command.validate} tool calls.
 */
final class McpCommandTools {

    interface Host {
        CoreServices coreServices();
        Map<String, CommandSpec> exposedCommands();
        McpCommandLineRunner commandLineRunner();
        McpWorldAccess world(McpCallerContext caller);
        EditProposal holdCommandProposal(McpCallerContext caller, McpWorldAccess world, String line);
        Player commandPlayer(McpCallerContext caller, List<String> messages);
        void requireLevel(McpCallerContext caller, AccessLevel least);
        void requirePermission(McpCallerContext caller, String node);
    }

    private McpCommandTools() {}

    static JsonObject handleCommandList(Host host) {
        List<CommandSpec> sorted = new ArrayList<>(host.exposedCommands().values());
        sorted.sort(Comparator.comparing(s -> s.getMeta().getName()));

        JsonArray commands = new JsonArray();
        for (CommandSpec spec : sorted) {
            commands.add(McpSchemaGenerator.toCommandToolSchema(spec));
        }

        JsonObject out = new JsonObject();
        out.add("commands", commands);
        return out;
    }

    static JsonObject handleCommandRun(JsonObject args, McpCallerContext caller, Host host) {
        McpCommandLineRunner runner = host.commandLineRunner();
        CommandSpec exposed = host.exposedCommands().get(McpToolJson.requireString(args, "name"));
        if (runner != null && exposed != null && exposed.getMeta().getName().startsWith("bp ")) {
            JsonObject given = args.has("arguments") && args.get("arguments").isJsonObject()
                    ? args.getAsJsonObject("arguments") : new JsonObject();
            String line = commandLine(exposed, given);
            if (!runsAlone(runner, caller, line)) {
                host.requireLevel(caller, AccessLevel.PROPOSE);
                return McpToolJson.serializeProposal(host.holdCommandProposal(caller, host.world(caller), line));
            }
            return commandResult(line, runner.run(caller, line, false));
        }
        host.requireLevel(caller, AccessLevel.OWNER);   // nothing tells what these change
        CommandRegistry registry = host.coreServices().getCommandRegistry();
        if (registry == null) {
            throw new McpToolServer.McpToolException("SERVICE_UNAVAILABLE", "CommandRegistry unavailable", -32000);
        }
        String name = McpToolJson.requireString(args, "name");
        CommandSpec spec = registry.getCommand(name);
        CommandHandler handler = registry.getHandler(name);
        if (spec == null || handler == null) {
            throw new McpToolServer.McpToolException("UNKNOWN_COMMAND", "Command not registered: " + name, -32602);
        }

        CommandMeta meta = spec.getMeta();
        if (meta != null && meta.permission() != null && !meta.permission().isEmpty()) {
            host.requirePermission(caller, meta.permission());
        }

        Map<String, Object> parsedArgs = new LinkedHashMap<>();
        JsonObject argObj = args.has("arguments") && args.get("arguments").isJsonObject()
                ? args.getAsJsonObject("arguments")
                : new JsonObject();
        for (Map.Entry<String, JsonElement> entry : argObj.entrySet()) {
            parsedArgs.put(entry.getKey(), McpToolJson.jsonToJava(entry.getValue()));
        }

        if (spec.getArguments() != null) {
            for (ArgumentSpec argSpec : spec.getArguments()) {
                if (!parsedArgs.containsKey(argSpec.getName())) {
                    if (argSpec.isRequired()) {
                        throw new McpToolServer.McpToolException(
                                "INVALID_PARAMS",
                                "Missing required command argument: " + argSpec.getName(),
                                -32602);
                    }
                    if (argSpec.getDefaultValue() != null) {
                        parsedArgs.put(argSpec.getName(), argSpec.getDefaultValue());
                    }
                }
            }
        }

        String rawCommand = args.has("rawCommand") && args.get("rawCommand").isJsonPrimitive()
                ? args.get("rawCommand").getAsString()
                : ("/" + name);
        final List<String> messages = new ArrayList<>();
        Player mcpPlayer = host.commandPlayer(caller, messages);
        CommandContext context = new CommandContext() {
            @Override public Player getPlayer() { return mcpPlayer; }
            @Override
            public <T> T getArgument(String argName, Class<T> type) {
                Object val = parsedArgs.get(argName);
                if (val == null) return null;
                if (type.isInstance(val)) return type.cast(val);
                if (type == Integer.class && val instanceof Number) return type.cast(((Number) val).intValue());
                if (type == Double.class && val instanceof Number) return type.cast(((Number) val).doubleValue());
                if (type == String.class) return type.cast(String.valueOf(val));
                return null;
            }
            @Override public Map<String, Object> getArguments() { return Collections.unmodifiableMap(parsedArgs); }
            @Override public String getRawCommand() { return rawCommand; }
            @Override public CommandSpec getCommandSpec() { return spec; }
        };

        int exitCode;
        try {
            exitCode = handler.execute(context);
        } catch (Exception e) {
            throw new McpToolServer.McpToolException("COMMAND_FAILED", "Command execution failed: " + e.getMessage(), -32000);
        }

        JsonArray msgArr = new JsonArray();
        for (String m : messages) {
            msgArr.add(m);
        }
        JsonObject out = new JsonObject();
        out.addProperty("command", name);
        out.addProperty("exitCode", exitCode);
        out.add("messages", msgArr);
        return out;
    }

    static JsonObject handleCommandValidate(JsonObject args, McpCallerContext caller, Host host) {
        if (args.has("plan") && args.get("plan").isJsonObject()) {
            JsonObject planObj = args.getAsJsonObject("plan");
            int[] origin = null;
            if (planObj.has("origin") && !planObj.get("origin").isJsonNull()) {
                BlockPos3i p = McpToolJson.parsePos(planObj.getAsJsonObject("origin"), "origin");
                origin = new int[]{p.getX(), p.getY(), p.getZ()};
            }
            Map<String, String> vars = new LinkedHashMap<>();
            if (planObj.has("vars") && planObj.get("vars").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : planObj.getAsJsonObject("vars").entrySet()) {
                    if (e.getValue() != null && e.getValue().isJsonPrimitive()) {
                        vars.put(e.getKey(), e.getValue().getAsString());
                    }
                }
            }
            if (!planObj.has("steps") || !planObj.get("steps").isJsonArray()) {
                throw new McpToolServer.McpToolException("INVALID_PARAMS", "plan.steps array is required", -32602);
            }
            List<String> steps = new ArrayList<>();
            for (JsonElement el : planObj.getAsJsonArray("steps")) {
                steps.add(el != null && el.isJsonPrimitive() ? el.getAsString() : "");
            }
            CommandValidation.PlanResult pr = CommandValidation.validatePlan(
                origin, vars, steps, line -> validateSingleLine(caller, line, host));
            JsonObject out = new JsonObject();
            out.addProperty("valid", pr.valid);
            JsonArray stepsArr = new JsonArray();
            for (CommandValidation.StepResult sr : pr.steps) {
                JsonObject item = McpToolJson.validationToJson(sr.validation);
                item.addProperty("index", sr.index);
                item.addProperty("rawCommand", sr.rawCommand);
                item.addProperty("resolvedCommand", sr.resolvedCommand);
                stepsArr.add(item);
            }
            out.add("steps", stepsArr);
            JsonArray errArr = new JsonArray();
            for (String err : pr.errors) errArr.add(err);
            out.add("errors", errArr);
            return out;
        }

        if (args.has("command") && args.get("command").isJsonPrimitive()) {
            return McpToolJson.validationToJson(validateSingleLine(caller, args.get("command").getAsString(), host));
        }
        if (args.has("name") && args.get("name").isJsonPrimitive()) {
            String cmdName = args.get("name").getAsString();
            CommandSpec exposed = host.exposedCommands().get(cmdName);
            JsonObject given = args.has("arguments") && args.get("arguments").isJsonObject()
                ? args.getAsJsonObject("arguments") : new JsonObject();
            if (exposed == null) {
                return McpToolJson.validationToJson(CommandValidation.Result.fail(
                    cmdName, 0, "Unknown command: " + cmdName, Collections.<String>emptyList(), "/bp help"));
            }
            try {
                String line = commandLine(exposed, given);
                return McpToolJson.validationToJson(validateSingleLine(caller, line, host));
            } catch (McpToolServer.McpToolException e) {
                List<String> expectedArgs = new ArrayList<>();
                if (exposed.getArguments() != null) {
                    for (ArgumentSpec a : exposed.getArguments()) {
                        expectedArgs.add(a.getName() + ":" + a.getType());
                    }
                }
                return McpToolJson.validationToJson(CommandValidation.Result.fail(
                    cmdName, 0, e.getMessage(), expectedArgs, "/" + exposed.getMeta().getName()));
            }
        }
        throw new McpToolServer.McpToolException("INVALID_PARAMS", "Provide 'command', 'name', or 'plan'", -32602);
    }

    private static boolean runsAlone(McpCommandLineRunner runner, McpCallerContext caller, String line) {
        if (caller.getLevel() == AccessLevel.OWNER) return true;
        for (String each : runner.lines(caller, line)) if (!caller.getLevel().runsAlone(each)) return false;
        return true;
    }

    static JsonObject commandResult(String line, McpCommandLineRunner.Result r) {
        JsonArray msgArr = new JsonArray();
        for (String m : r.messages) msgArr.add(m);
        JsonObject out = new JsonObject();
        out.addProperty("command", line);
        out.addProperty("exitCode", r.exitCode);
        out.add("messages", msgArr);
        return out;
    }

    private static CommandValidation.Result validateSingleLine(McpCallerContext caller, String line, Host host) {
        McpCommandLineRunner runner = host.commandLineRunner();
        if (runner != null) {
            return runner.validate(caller, line);
        }
        String clean = line == null ? "" : line.trim();
        if (clean.startsWith("/")) clean = clean.substring(1).trim();
        if (clean.isEmpty()) {
            return CommandValidation.Result.fail("", 0, "Empty command", Collections.<String>emptyList(), "/bp help");
        }
        CommandAstValidator.ValidationReport report = new CommandAstValidator().validate(clean, "1.21.1");
        if (report.isValid()) {
            return CommandValidation.Result.ok(clean);
        }
        String why = report.getErrors().isEmpty() ? "Invalid command" : report.getErrors().get(0);
        String suggestion = report.getSuggestedCommand() != null ? report.getSuggestedCommand() : "";
        return CommandValidation.Result.fail(clean, 0, why, Collections.<String>emptyList(), suggestion);
    }

    /**
     * The command line for an exposed /bp command: its path, then the given values in the order command.list lists
     * the arguments. A required argument left out, an unknown name, or a value after a left-out one is refused here;
     * everything else (types, ranges, permissions) is the game parser's to check.
     */
    static String commandLine(CommandSpec spec, JsonObject given) {
        List<ArgumentSpec> declared = spec.getArguments() == null ? Collections.<ArgumentSpec>emptyList() : spec.getArguments();
        Set<String> names = new HashSet<String>();
        for (ArgumentSpec a : declared) names.add(a.getName());
        for (String key : given.keySet()) {
            if (!names.contains(key)) {
                throw new McpToolServer.McpToolException("INVALID_PARAMS", "Unknown argument '" + key + "' for " + spec.getMeta().getName()
                        + "; it takes " + names, -32602);
            }
        }
        StringBuilder line = new StringBuilder(spec.getMeta().getName());
        String leftOut = null;
        for (ArgumentSpec a : declared) {
            JsonElement v = given.get(a.getName());
            if (v == null || v.isJsonNull()) {
                if (a.isRequired()) {
                    throw new McpToolServer.McpToolException("INVALID_PARAMS", "Missing required command argument: " + a.getName(), -32602);
                }
                if (leftOut == null) leftOut = a.getName();
                continue;
            }
            if (leftOut != null) {
                throw new McpToolServer.McpToolException("INVALID_PARAMS", "Give '" + leftOut + "' before '" + a.getName() + "'", -32602);
            }
            line.append(' ').append(argumentText(a.getName(), v));
        }
        return line.toString();
    }

    private static String argumentText(String name, JsonElement v) {
        if (!v.isJsonPrimitive()) {
            throw new McpToolServer.McpToolException("INVALID_PARAMS", "Argument '" + name + "' must be a string, number or boolean", -32602);
        }
        com.google.gson.JsonPrimitive p = v.getAsJsonPrimitive();
        if (p.isNumber()) {
            BigDecimal d = p.getAsBigDecimal();
            return d.stripTrailingZeros().scale() <= 0 ? d.toBigInteger().toString() : d.stripTrailingZeros().toPlainString();
        }
        String text = p.getAsString().trim();
        if (text.isEmpty()) throw new McpToolServer.McpToolException("INVALID_PARAMS", "Argument '" + name + "' is empty", -32602);
        return text;
    }
}
