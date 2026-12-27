package dev.buildpali.ai.logic.mcp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.buildpali.api.command.model.ArgumentSpec;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.command.syntax.ArgType;

import java.util.List;

/**
 * Generates versioned ({@code v1}) MCP tool schemas and converts {@link CommandSpec}
 * metadata into MCP-compatible JSON Schema definitions.
 */
public final class McpSchemaGenerator {

    public static final String SCHEMA_VERSION = "v1";
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private McpSchemaGenerator() {}

    /**
     * Builds the canonical v1 schema bundle containing schema version and all built-in tools.
     */
    public static JsonObject generateV1ToolsSchema() {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);

        JsonArray tools = new JsonArray();

        // MCP-01: selection.get / selection.set
        tools.add(tool(
                "selection.get",
                "Read the caller's current cuboid selection points, bounds, and block volume.",
                "buildpali.selection",
                false,
                objectSchema(new JsonObject())));

        JsonObject selSetProps = new JsonObject();
        selSetProps.add("pos1", posSchema("First corner position {x, y, z}."));
        selSetProps.add("pos2", posSchema("Second corner position {x, y, z}."));
        selSetProps.add("clear", prop("boolean", "When true, clears the current selection instead of setting positions."));
        tools.add(tool(
                "selection.set",
                "Update pos1/pos2 or clear the caller's selection without altering world blocks.",
                "buildpali.selection",
                false,
                objectSchema(selSetProps)));

        // MCP-02: region.read
        JsonObject regionReadProps = new JsonObject();
        regionReadProps.add("min", posSchema("Minimum corner {x, y, z}; defaults to current selection min."));
        regionReadProps.add("max", posSchema("Maximum corner {x, y, z}; defaults to current selection max."));
        regionReadProps.add("includeBlocks", prop("boolean", "Include YZX palette index array (default true)."));
        tools.add(tool(
                "region.read",
                "Read block palette, counts, and bounded YZX block array for a region.",
                "buildpali.region.read",
                false,
                objectSchema(regionReadProps)));

        // MCP-03: region.inspect
        JsonObject inspectProps = new JsonObject();
        inspectProps.add("min", posSchema("Minimum corner {x, y, z}; defaults to current selection min."));
        inspectProps.add("max", posSchema("Maximum corner {x, y, z}; defaults to current selection max."));
        tools.add(tool(
                "region.inspect",
                "Summarize structural metrics, non-air ratio, height range, and block distribution for a region.",
                "buildpali.region.read",
                false,
                objectSchema(inspectProps)));

        // MCP-04: edit.propose
        JsonObject proposeProps = new JsonObject();
        proposeProps.add("description", prop("string", "Human-readable summary of the proposed edit."));
        proposeProps.add("changes", changesArraySchema());
        proposeProps.add("min", posSchema("Region fill minimum corner {x, y, z}; defaults to selection min."));
        proposeProps.add("max", posSchema("Region fill maximum corner {x, y, z}; defaults to selection max."));
        proposeProps.add("block", prop("string", "Target block ID for region fill."));
        proposeProps.add("replaceOnlyBlock", prop("string", "Optional filter block ID to replace within the region."));
        tools.add(tool(
                "edit.propose",
                "Stage block modifications or a region fill as a previewable edit proposal without modifying the world.",
                "buildpali.edit",
                true,
                objectSchema(proposeProps)));

        // MCP-05: edit.apply / edit.discard
        JsonObject proposalIdProps = new JsonObject();
        proposalIdProps.add("proposalId", prop("string", "Identifier returned by edit.propose or clipboard.paste."));
        tools.add(tool(
                "edit.apply",
                "Apply an approved edit proposal to the world and record an undoable mcp:<session> history entry.",
                "buildpali.edit",
                true,
                objectSchema(proposalIdProps, "proposalId")));

        JsonObject discardProps = new JsonObject();
        discardProps.add("proposalId", prop("string", "Identifier of the proposal to discard."));
        tools.add(tool(
                "edit.discard",
                "Discard a staged or approved edit proposal before application.",
                "buildpali.edit",
                false,
                objectSchema(discardProps, "proposalId")));

        // MCP-06: clipboard.copy / clipboard.paste
        JsonObject copyProps = new JsonObject();
        copyProps.add("min", posSchema("Minimum corner {x, y, z}; defaults to selection min."));
        copyProps.add("max", posSchema("Maximum corner {x, y, z}; defaults to selection max."));
        copyProps.add("origin", posSchema("Clipboard origin {x, y, z}; defaults to min."));
        tools.add(tool(
                "clipboard.copy",
                "Copy blocks from the bounded region or current selection into the caller's clipboard.",
                "buildpali.clipboard",
                false,
                objectSchema(copyProps)));

        JsonObject pasteProps = new JsonObject();
        pasteProps.add("at", posSchema("World anchor position {x, y, z} where clipboard origin is placed."));
        pasteProps.add("description", prop("string", "Optional label for the staged paste proposal."));
        tools.add(tool(
                "clipboard.paste",
                "Stage pasting the caller's clipboard at a target position as an approval-gated edit proposal.",
                "buildpali.clipboard",
                true,
                objectSchema(pasteProps, "at")));

        // MCP-07: history.list / history.undo
        JsonObject histListProps = new JsonObject();
        histListProps.add("max", prop("integer", "Maximum number of mcp:<session> history entries to list (default 20)."));
        tools.add(tool(
                "history.list",
                "List recent undoable history entries recorded by the active MCP session.",
                "buildpali.history",
                false,
                objectSchema(histListProps)));

        JsonObject histUndoProps = new JsonObject();
        histUndoProps.add("times", prop("integer", "Number of mcp:<session> edits to undo (default 1)."));
        histUndoProps.add("sourceId", prop("string", "Must match mcp:<session>; non-MCP sources are rejected."));
        tools.add(tool(
                "history.undo",
                "Undo recent edits created by the caller's MCP session.",
                "buildpali.history",
                true,
                objectSchema(histUndoProps)));

        // MCP-08: command.list / command.run
        tools.add(tool(
                "command.list",
                "List registered BuildPali commands and their generated JSON input schemas.",
                "buildpali.command",
                false,
                objectSchema(new JsonObject())));

        JsonObject cmdRunProps = new JsonObject();
        cmdRunProps.add("name", prop("string", "Command name registered in CommandRegistry."));
        cmdRunProps.add("arguments", prop("object", "Named arguments matching the command's ArgumentSpec entries."));
        cmdRunProps.add("rawCommand", prop("string", "Raw command line string passed through CommandContext."));
        tools.add(tool(
                "command.run",
                "Execute a registered BuildPali command after verifying command-level permissions and required arguments.",
                "buildpali.command",
                true,
                objectSchema(cmdRunProps, "name")));

        JsonObject planProps = new JsonObject();
        planProps.add("origin", posSchema("Anchor point {x, y, z} for $origin/$ox/$oy/$oz in plan variables and steps."));
        JsonObject planVars = new JsonObject();
        planVars.addProperty("type", "object");
        planVars.addProperty("description", "Named plan variables; a value may use the ones declared before it: $calc($oy - 60).");
        planProps.add("vars", planVars);
        JsonObject planSteps = new JsonObject();
        planSteps.addProperty("type", "array");
        planSteps.addProperty("description", "Ordered list of /bp command steps; $name is a value, $calc($oy + 4) a calculation, $$ a plain dollar.");
        JsonObject stepItem = new JsonObject();
        stepItem.addProperty("type", "string");
        planSteps.add("items", stepItem);
        planProps.add("steps", planSteps);

        JsonObject cmdValidateProps = new JsonObject();
        cmdValidateProps.add("command", prop("string", "Raw /bp command line to validate without executing."));
        cmdValidateProps.add("name", prop("string", "Command name registered in CommandRegistry (with optional arguments object)."));
        cmdValidateProps.add("arguments", prop("object", "Named arguments matching the command's ArgumentSpec entries."));
        JsonObject planObj = objectSchema(planProps, "steps");
        planObj.addProperty("description", "Multi-step command plan with origin, vars, and steps to resolve and validate.");
        cmdValidateProps.add("plan", planObj);
        tools.add(tool(
                "command.validate",
                "Validate a /bp command line or multi-step plan without modifying the world, returning error position, expected tokens, and a fix example.",
                "buildpali.command",
                false,
                objectSchema(cmdValidateProps)));

        root.add("tools", tools);
        return root;
    }

    /**
     * Builds an MCP JSON tool definition directly from a BuildPali {@link CommandSpec}.
     */
    public static JsonObject toCommandToolSchema(CommandSpec spec) {
        CommandMeta meta = spec.getMeta();
        String name = meta != null ? meta.getName() : "";
        String description = meta != null && meta.description() != null ? meta.description() : "";
        String permission = meta != null && meta.permission() != null ? meta.permission() : "";

        JsonObject props = new JsonObject();
        JsonArray required = new JsonArray();
        List<ArgumentSpec> args = spec.getArguments();
        if (args != null) {
            for (ArgumentSpec arg : args) {
                JsonObject argSchema = new JsonObject();
                argSchema.addProperty("type", mapArgType(arg.getType()));
                argSchema.addProperty("description", "Argument " + arg.getName() + " (" + arg.getType() + ")");
                if (arg.getDefaultValue() != null) {
                    argSchema.addProperty("default", String.valueOf(arg.getDefaultValue()));
                }
                props.add(arg.getName(), argSchema);
                if (arg.isRequired()) {
                    required.add(arg.getName());
                }
            }
        }

        JsonObject inputSchema = new JsonObject();
        inputSchema.addProperty("type", "object");
        inputSchema.add("properties", props);
        if (required.size() > 0) {
            inputSchema.add("required", required);
        }
        inputSchema.addProperty("additionalProperties", false);

        JsonObject out = new JsonObject();
        out.addProperty("name", name);
        out.addProperty("description", description);
        out.addProperty("permission", permission);
        if (meta != null && meta.usage() != null) {
            out.addProperty("usage", meta.usage());
        }
        out.add("inputSchema", inputSchema);
        return out;
    }

    public static String toCanonicalJson(JsonObject schemaRoot) {
        return PRETTY_GSON.toJson(schemaRoot);
    }

    private static String mapArgType(ArgType type) {
        if (type == null) {
            return "string";
        }
        switch (type) {
            case INT:
            case INTEGER:
                return "integer";
            case DOUBLE:
                return "number";
            case BOOLEAN:
                return "boolean";
            default:
                return "string";
        }
    }

    private static JsonObject tool(
            String name,
            String description,
            String permission,
            boolean approvalRequired,
            JsonObject inputSchema) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", name);
        obj.addProperty("description", description);
        obj.addProperty("permission", permission);
        obj.addProperty("approvalRequired", approvalRequired);
        obj.add("inputSchema", inputSchema);
        return obj;
    }

    private static JsonObject objectSchema(JsonObject properties, String... requiredNames) {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", "object");
        obj.add("properties", properties);
        if (requiredNames != null && requiredNames.length > 0) {
            JsonArray req = new JsonArray();
            for (String r : requiredNames) {
                req.add(r);
            }
            obj.add("required", req);
        }
        obj.addProperty("additionalProperties", false);
        return obj;
    }

    private static JsonObject posSchema(String description) {
        JsonObject coords = new JsonObject();
        coords.add("x", prop("integer", "X block coordinate"));
        coords.add("y", prop("integer", "Y block coordinate"));
        coords.add("z", prop("integer", "Z block coordinate"));
        JsonObject schema = objectSchema(coords, "x", "y", "z");
        schema.addProperty("description", description);
        return schema;
    }

    private static JsonObject changesArraySchema() {
        JsonObject itemProps = new JsonObject();
        itemProps.add("x", prop("integer", "X block coordinate"));
        itemProps.add("y", prop("integer", "Y block coordinate"));
        itemProps.add("z", prop("integer", "Z block coordinate"));
        itemProps.add("block", prop("string", "Target block ID"));

        JsonObject arr = new JsonObject();
        arr.addProperty("type", "array");
        arr.addProperty("description", "Explicit list of per-block edits.");
        arr.add("items", objectSchema(itemProps, "x", "y", "z", "block"));
        return arr;
    }

    private static JsonObject prop(String type, String description) {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", type);
        obj.addProperty("description", description);
        return obj;
    }
}
