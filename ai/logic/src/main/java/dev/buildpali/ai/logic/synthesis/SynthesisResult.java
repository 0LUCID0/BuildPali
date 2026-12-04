package dev.buildpali.ai.logic.synthesis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Outcome of one synthesis: commands, schema JSON, logs, world registry, missing fields, and whether mods were isolated. */
public final class SynthesisResult {
    private final boolean success;
    private final List<String> commands;
    private final String schemaJson;
    private final List<String> logs;
    private final Map<String, String> worldRegistry;
    private final boolean selfHealed;
    private final List<String> missingFields;

    public SynthesisResult(boolean success, List<String> commands, String schemaJson, List<String> logs,
                           Map<String, String> worldRegistry, boolean selfHealed, List<String> missingFields) {
        this.success = success;
        this.commands = commands != null ? commands : new ArrayList<String>();
        this.schemaJson = schemaJson != null ? schemaJson : "";
        this.logs = logs != null ? logs : new ArrayList<String>();
        this.worldRegistry = worldRegistry != null ? worldRegistry : new HashMap<String, String>();
        this.selfHealed = selfHealed;
        this.missingFields = missingFields != null ? missingFields : new ArrayList<String>();
    }

    public boolean isSuccess() { return success; }
    public List<String> getCommands() { return commands; }
    public String getSchemaJson() { return schemaJson; }
    public List<String> getLogs() { return logs; }
    public Map<String, String> getWorldRegistry() { return worldRegistry; }
    public boolean isSelfHealed() { return selfHealed; }
    public List<String> getMissingFields() { return missingFields; }
}
