package dev.buildpali.ai.logic.tools;

import dev.buildpali.ai.logic.analysis.redstone.VirtualRedstoneSimulator;

import java.util.List;
import java.util.Map;

/**
 * Agent tool for simulating redstone circuit timing delays, repeater cascades,
 * and T-flip-flop activations before committing to world construction.
 */
public class SimulateRedstoneCircuitTool implements AgentTool {

    @Override
    public String name() {
        return "simulate_redstone_circuit";
    }

    @Override
    public String description() {
        return "Simulates redstone signal propagation, tick delays (1 to 4 ticks per repeater), " +
               "and actuator triggers (pistons, doors, copper bulbs) in a virtual discrete-time testbed to verify circuit timing.";
    }

    @Override
    public String parametersSchemaJson() {
        return "{\n" +
               "  \"type\": \"object\",\n" +
               "  \"properties\": {\n" +
               "    \"components\": {\n" +
               "      \"type\": \"array\",\n" +
               "      \"items\": {\n" +
               "        \"type\": \"object\",\n" +
               "        \"properties\": {\n" +
               "          \"x\": { \"type\": \"integer\" },\n" +
               "          \"y\": { \"type\": \"integer\" },\n" +
               "          \"z\": { \"type\": \"integer\" },\n" +
               "          \"type\": { \"type\": \"string\", \"enum\": [\"source\", \"wire\", \"repeater\", \"comparator\", \"copper_bulb\", \"actuator\"] },\n" +
               "          \"delay\": { \"type\": \"integer\", \"description\": \"Delay ticks (default 1 for repeater)\" }\n" +
               "        },\n" +
               "        \"required\": [\"x\", \"y\", \"z\", \"type\"]\n" +
               "      }\n" +
               "    },\n" +
               "    \"sourcePos\": { \"type\": \"array\", \"items\": { \"type\": \"integer\" }, \"description\": \"[x, y, z] of trigger input\" },\n" +
               "    \"targetPos\": { \"type\": \"array\", \"items\": { \"type\": \"integer\" }, \"description\": \"[x, y, z] of target actuator (e.g. piston or lamp)\" },\n" +
               "    \"maxTicks\": { \"type\": \"integer\", \"description\": \"Max ticks to simulate (default 20 = 1 sec)\" }\n" +
               "  },\n" +
               "  \"required\": [\"components\", \"sourcePos\", \"targetPos\"]\n" +
               "}";
    }

    @Override
    @SuppressWarnings("unchecked")
    public ToolExecutionResult execute(Map<String, Object> arguments, ToolContext context) {
        List<Map<String, Object>> components = (List<Map<String, Object>>) arguments.get("components");
        if (components == null || components.isEmpty()) {
            return ToolExecutionResult.failure("Parameter 'components' must contain at least one circuit node.");
        }

        List<Number> sourceArr = (List<Number>) arguments.get("sourcePos");
        List<Number> targetArr = (List<Number>) arguments.get("targetPos");
        if (sourceArr == null || sourceArr.size() < 3 || targetArr == null || targetArr.size() < 3) {
            return ToolExecutionResult.failure("Invalid 'sourcePos' or 'targetPos'. Must be [x, y, z].");
        }

        int sx = sourceArr.get(0).intValue();
        int sy = sourceArr.get(1).intValue();
        int sz = sourceArr.get(2).intValue();

        int tx = targetArr.get(0).intValue();
        int ty = targetArr.get(1).intValue();
        int tz = targetArr.get(2).intValue();

        int maxTicks = getInt(arguments, "maxTicks", 20);

        VirtualRedstoneSimulator sim = new VirtualRedstoneSimulator();

        for (Map<String, Object> comp : components) {
            int x = getInt(comp, "x", 0);
            int y = getInt(comp, "y", 0);
            int z = getInt(comp, "z", 0);
            String typeStr = (String) comp.get("type");
            int delay = getInt(comp, "delay", 1);

            VirtualRedstoneSimulator.ComponentKind kind = parseKind(typeStr);
            sim.addNode(x, y, z, typeStr, kind, delay);
        }

        VirtualRedstoneSimulator.SimulationResult result = sim.simulate(sx, sy, sz, tx, ty, tz, maxTicks);

        return ToolExecutionResult.success(result.formatSummary());
    }

    private static VirtualRedstoneSimulator.ComponentKind parseKind(String s) {
        if (s == null) return VirtualRedstoneSimulator.ComponentKind.WIRE;
        String lower = s.toLowerCase();
        if (lower.contains("source") || lower.contains("lever") || lower.contains("button")) {
            return VirtualRedstoneSimulator.ComponentKind.SOURCE;
        } else if (lower.contains("repeater")) {
            return VirtualRedstoneSimulator.ComponentKind.REPEATER;
        } else if (lower.contains("comparator")) {
            return VirtualRedstoneSimulator.ComponentKind.COMPARATOR;
        } else if (lower.contains("bulb")) {
            return VirtualRedstoneSimulator.ComponentKind.COPPER_BULB;
        } else if (lower.contains("actuator") || lower.contains("piston") || lower.contains("door") || lower.contains("lamp")) {
            return VirtualRedstoneSimulator.ComponentKind.ACTUATOR;
        }
        return VirtualRedstoneSimulator.ComponentKind.WIRE;
    }

    private static int getInt(Map<String, Object> map, String key, int def) {
        Object val = map.get(key);
        if (val instanceof Number) return ((Number) val).intValue();
        if (val instanceof String) {
            try { return Integer.parseInt((String) val); } catch (NumberFormatException ignored) {}
        }
        return def;
    }
}
