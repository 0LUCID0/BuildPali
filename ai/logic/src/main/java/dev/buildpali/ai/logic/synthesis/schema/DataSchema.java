package dev.buildpali.ai.logic.synthesis.schema;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Data part of a synthesized system: registry namespace, variables to store, and database tables to create. */
public final class DataSchema {
    private final Map<String, String> variables;
    private final List<String> dbTables;
    private final String registryNamespace;

    public DataSchema(Map<String, String> variables, List<String> dbTables, String registryNamespace) {
        this.variables = variables != null ? variables : new HashMap<String, String>();
        this.dbTables = dbTables != null ? dbTables : new ArrayList<String>();
        this.registryNamespace = registryNamespace != null ? registryNamespace : "global";
    }

    public Map<String, String> getVariables() { return variables; }
    public List<String> getDbTables() { return dbTables; }
    public String getRegistryNamespace() { return registryNamespace; }
}
