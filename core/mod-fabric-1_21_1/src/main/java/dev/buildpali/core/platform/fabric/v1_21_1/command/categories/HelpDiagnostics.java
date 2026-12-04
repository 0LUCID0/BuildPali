package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import net.minecraft.server.command.ServerCommandSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.CATEGORY_HELP;
import java.util.LinkedHashMap;

/**
 * Self-checks for the in-game help: broken flow links between pages, pages without flows, and commands with no description.
 */
final class HelpDiagnostics {

    private HelpDiagnostics() {}

    static List<String> flowProblems(ServerCommandSource source) {
        List<String> out = new ArrayList<>();
        Map<String, HelpRegistry.Flow> flows;
        synchronized (HelpRegistry.FLOWS) {
            flows = new LinkedHashMap<>(HelpRegistry.FLOWS);
        }
        for (Map.Entry<String, HelpRegistry.Flow> e : flows.entrySet()) {
            String key = e.getKey();
            HelpTreeResolver.Target k = HelpTreeResolver.resolve(source, HelpTreeResolver.words(key));
            if (k == null || !HelpTreeResolver.address(k).equals(key)) {
                out.add(key + ": no such page" + (k == null ? "" : " (it is " + HelpTreeResolver.address(k) + ")"));
                continue;
            }
            Set<String> above = HelpTreeResolver.above(source, k);
            List<String> all = new ArrayList<>(e.getValue().prev());
            all.addAll(e.getValue().next());
            all.addAll(e.getValue().related());
            for (String a : all) {
                HelpTreeResolver.Target t = HelpTreeResolver.resolve(source, HelpTreeResolver.words(a));
                if (t == null || !HelpTreeResolver.address(t).equals(a)) out.add(key + " -> " + a + ": no such page" + (t == null ? "" : " (it is " + HelpTreeResolver.address(t) + ")"));
                else if (a.equals(key) || above.contains(a)) out.add(key + " -> " + a + ": itself or what it sits in");
            }
        }
        return out;
    }

    static List<String> flowCoverage(ServerCommandSource source) {
        List<String> without = new ArrayList<>();
        int[] count = {0};
        Map<String, HelpTreeResolver.Links> back = HelpTreeResolver.backLinks(source);
        for (String cat : HelpTreeResolver.categories(source)) countFlows(source, cat, new ArrayList<>(List.of(cat)), back, count, without);
        List<String> out = new ArrayList<>();
        out.add(String.valueOf(count[0] - without.size()));
        out.add(String.valueOf(count[0]));
        out.addAll(without);
        return out;
    }

    private static void countFlows(ServerCommandSource source, String category, List<String> at,
                                   Map<String, HelpTreeResolver.Links> back,
                                   int[] count, List<String> without) {
        for (String child : HelpTreeResolver.namedChildren(source, at).keySet()) {
            List<String> path = new ArrayList<>(at);
            path.add(child);
            if (String.join(" ", path).equals("tool brush")) continue;
            if (!HelpTreeResolver.isSingle(source, path)) {
                countFlows(source, category, path, back, count, without);
                continue;
            }
            count[0]++;
            if (HelpTreeResolver.flowsOf(source, new HelpTreeResolver.Target(HelpTreeResolver.Kind.COMMAND, category, List.of(), CATEGORY_HELP.get(category), path), back).isEmpty()) {
                without.add(String.join(" ", path));
            }
        }
    }

    static List<String> undescribed(ServerCommandSource source) {
        List<String> out = new ArrayList<>();
        for (String cat : HelpTreeResolver.categories(source)) listUndescribed(source, cat, new ArrayList<>(List.of(cat)), out);
        return out;
    }

    private static void listUndescribed(ServerCommandSource source, String category, List<String> at, List<String> out) {
        for (String child : HelpTreeResolver.namedChildren(source, at).keySet()) {
            List<String> path = new ArrayList<>(at);
            path.add(child);
            if (String.join(" ", path).equals("tool brush")) continue;
            HelpTreeResolver.Target t = HelpTreeResolver.resolve(source, path);
            if (t != null && t.kind() == HelpTreeResolver.Kind.COMMAND && HelpTreeResolver.descKey(source, category, path) == null) out.add(String.join(" ", path));
            listUndescribed(source, category, path, out);
        }
    }
}
