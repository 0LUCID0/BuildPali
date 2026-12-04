package dev.buildpali.ai.logic.synthesis;

import dev.buildpali.ai.logic.synthesis.schema.DataSchema;
import dev.buildpali.ai.logic.synthesis.schema.SpatialSchema;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Turns a data schema into /bp db and /bp registry commands and gives each spatial element a stable id in a world registry. */
public final class DataLayer {

    private final Map<String, String> worldRegistry = new HashMap<>();

    public List<String> generateDataCommands(DataSchema dataSchema, SpatialSchema spatialSchema) {
        List<String> commands = new ArrayList<String>();
        if (dataSchema == null) return commands;

        String ns = dataSchema.getRegistryNamespace();

        // 1. Create DB Tables
        for (String table : dataSchema.getDbTables()) {
            commands.add("/bp db create_table " + table);
        }

        // 2. Set Registry values for variables
        for (Map.Entry<String, String> var : dataSchema.getVariables().entrySet()) {
            commands.add(String.format("/bp registry set %s %s %s", ns, var.getKey(), var.getValue()));
            worldRegistry.put(ns + "." + var.getKey(), var.getValue());
        }

        // 3. Auto-Architecting: Assign unique IDs and register all components in World Registry
        if (spatialSchema != null) {
            int ax = spatialSchema.getAnchorX();
            int ay = spatialSchema.getAnchorY();
            int az = spatialSchema.getAnchorZ();

            for (SpatialSchema.Element el : spatialSchema.getElements()) {
                // Generate a deterministic UUID based on element's relative coordinates and type
                String seed = ns + ":" + el.getType() + ":" + el.getName() + ":" + el.getRelX() + "," + el.getRelY() + "," + el.getRelZ();
                String uniqueId;
                try {
                    uniqueId = UUID.nameUUIDFromBytes(seed.getBytes("UTF-8")).toString();
                } catch (UnsupportedEncodingException e) {
                    uniqueId = UUID.nameUUIDFromBytes(seed.getBytes()).toString();
                }
                
                int absX = ax + el.getRelX();
                int absY = ay + el.getRelY();
                int absZ = az + el.getRelZ();

                String registryKey = ns + ".element." + uniqueId;
                String registryValue = String.format("name=%s;type=%s;coords=%d,%d,%d;block=%s",
                        el.getName(), el.getType(), absX, absY, absZ, el.getBlockType());
                
                commands.add(String.format("/bp registry set %s %s \"%s\"", ns, "element." + uniqueId, registryValue));
                worldRegistry.put(registryKey, registryValue);
            }
        }

        return commands;
    }

    public Map<String, String> getWorldRegistry() {
        return worldRegistry;
    }
}
