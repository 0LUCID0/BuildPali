package dev.buildpali.ai.logic.pipeline;
import java.util.List;


import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pins that the build pipeline repeats until the goal is met and stops at the iteration limit when it never is. */
class BuildPipelineRecursiveTest {

    @Test
    void executesRecursivelyUntilGoalReached() {
        BuildModule module = new BuildModule() {
            @Override
            public String id() {
                return "progress";
            }

            @Override
            public String displayName() {
                return "Progress";
            }

            @Override
            public String buildSystemPrompt(BuildContext ctx) {
                return "sys";
            }

            @Override
            public String buildUserPrompt(BuildContext ctx) {
                return "usr";
            }

            @Override
            public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
                int progress = 0;
                ModuleArtifact prev = ctx.artifacts().get("progress.value");
                if (prev != null && prev.data().get("value") instanceof Integer) {
                    progress = (Integer) prev.data().get("value");
                }
                progress++;

                ModuleResult.Builder b = ModuleResult.builder(id());
                if (progress < 3) {
                    b.addCommand("@offset 0 0 0 /bp noop");
                }
                b.note("progress=" + progress);

                Map<String, Object> data = new LinkedHashMap<String, Object>();
                data.put("value", progress);
                b.artifact("progress.value", new ModuleArtifact("progress.value", data));
                return b.build();
            }
        };

        BuildPipeline pipeline = new BuildPipeline(Collections.singletonList(module),
                (sys, usr, hint) -> new ChatFn.ChatResult("ok", Collections.<String>emptyList()));

        BuildPipeline.RecursiveRun recursive = pipeline.executeRecursively(
                BuildContext.builder().goal("recursive goal").build(),
                10,
                (ctx, cycle, i) -> {
                    ModuleArtifact art = cycle.artifacts.get("progress.value");
                    if (art == null) {
                        return false;
                    }
                    Object value = art.data().get("value");
                    return value instanceof Integer && ((Integer) value) >= 3;
                }
        );

        assertTrue(recursive.goalReached);
        assertEquals(3, recursive.iterations);
        assertEquals("goal-reached", recursive.stopReason);
        assertEquals(3, recursive.cycles.size());
        assertEquals(2, recursive.commands.size());
        assertTrue(recursive.artifacts.containsKey("progress.value"));
    }

    @Test
    void stopsAtMaxIterationsWhenGoalNotReached() {
        BuildModule module = new BuildModule() {
            @Override
            public String id() {
                return "never-end";
            }

            @Override
            public String displayName() {
                return "Never End";
            }

            @Override
            public String buildSystemPrompt(BuildContext ctx) {
                return "sys";
            }

            @Override
            public String buildUserPrompt(BuildContext ctx) {
                return "usr";
            }

            @Override
            public ModuleResult parseResponse(String rawResponse, List<String> extractedCommands, BuildContext ctx) {
                return ModuleResult.builder(id())
                        .addCommand("@offset 0 0 0 /bp noop")
                        .note("keep-going")
                        .build();
            }
        };

        BuildPipeline pipeline = new BuildPipeline(Collections.singletonList(module),
                (sys, usr, hint) -> new ChatFn.ChatResult("ok", Collections.<String>emptyList()));

        BuildPipeline.RecursiveRun recursive = pipeline.executeRecursively(
                BuildContext.builder().goal("non-stop").build(),
                2,
                (ctx, cycle, i) -> false
        );

        assertFalse(recursive.goalReached);
        assertEquals(2, recursive.iterations);
        assertEquals("max-iterations", recursive.stopReason);
        assertEquals(2, recursive.cycles.size());
        assertEquals(2, recursive.commands.size());
    }
}

