package dev.buildpali.api.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Architecture boundary rules enforced at unitTest time:
 * 1) :api must not import implementation modules or platform/MC classes.
 * 2) *:logic modules must remain pure Java (no Minecraft/Loader/LWJGL imports; Brigadier only).
 * 3) core:logic must not import the modules that build on it (ai, gui, terrain, 3dio).
 */
public class ArchitectureBoundaryTest {

    private static final List<String> FORBIDDEN_PLATFORM_PREFIXES = Arrays.asList(
            "net.minecraft.",
            "net.fabricmc.",
            "net.minecraftforge.",
            "net.neoforged.",
            "org.lwjgl.",
            "com.mojang."
    );

    private static final List<String> FORBIDDEN_API_MODULE_IMPORTS = Arrays.asList(
            "dev.buildpali.core.",
            "dev.buildpali.gui.",
            "dev.buildpali.terrain.",
            "dev.buildpali.ai.",
            "dev.buildpali.io3d."
    );

    @Test
    public void apiHasNoModuleOrPlatformDependencies() throws IOException {
        Path root = findRepoRoot();
        Path apiMain = root.resolve("api/src/main/java");
        assertTrue(Files.isDirectory(apiMain), "Missing api/src/main/java at " + apiMain);

        List<String> violations = new ArrayList<>();
        scanImportLines(root, apiMain, FORBIDDEN_API_MODULE_IMPORTS, false, violations);
        scanImportLines(root, apiMain, FORBIDDEN_PLATFORM_PREFIXES, false, violations);

        assertTrue(violations.isEmpty(),
                "Architecture violations in :api:\n" + String.join("\n", violations));
    }

    @Test
    public void logicModulesStayPureJavaWithoutPlatformImports() throws IOException {
        Path root = findRepoRoot();
        List<String> logicDirs = Arrays.asList(
                "core/logic/src/main/java",
                "ai/logic/src/main/java",
                "terrain/logic/src/main/java",
                "3dio/logic/src/main/java"
        );

        List<String> violations = new ArrayList<>();
        int scannedDirs = 0;
        for (String rel : logicDirs) {
            Path dir = root.resolve(rel);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            scannedDirs++;
            scanImportLines(root, dir, FORBIDDEN_PLATFORM_PREFIXES, true, violations);
        }
        assertTrue(scannedDirs >= 1, "Expected at least one *:logic source directory under " + root);
        assertTrue(violations.isEmpty(),
                "Architecture violations in *:logic modules:\n" + String.join("\n", violations));
    }

    @Test
    public void coreLogicWorksWithoutTheOtherModules() throws IOException {
        Path root = findRepoRoot();
        List<String> violations = new ArrayList<>();
        scanImportLines(root, root.resolve("core/logic/src/main/java"), Arrays.asList(
                "dev.buildpali.gui.", "dev.buildpali.terrain.", "dev.buildpali.ai.", "dev.buildpali.io3d."), false, violations);
        assertTrue(violations.isEmpty(), "core:logic uses a module that builds on it:\n" + String.join("\n", violations));
    }

    private static void scanImportLines(
            Path root,
            Path sourceDir,
            List<String> forbiddenPrefixes,
            boolean allowBrigadier,
            List<String> violations) throws IOException {
        try (Stream<Path> walk = Files.walk(sourceDir)) {
            List<Path> javaFiles = new ArrayList<>();
            walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".java"))
                    .forEach(javaFiles::add);

            for (Path file : javaFiles) {
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String trimmed = lines.get(i).trim();
                    if (!trimmed.startsWith("import ")) {
                        continue;
                    }
                    String imported = trimmed.substring("import ".length()).trim();
                    if (imported.startsWith("static ")) {
                        imported = imported.substring("static ".length()).trim();
                    }
                    if (allowBrigadier && imported.startsWith("com.mojang.brigadier.")) {
                        continue;
                    }
                    for (String prefix : forbiddenPrefixes) {
                        if (imported.startsWith(prefix)) {
                            violations.add(root.relativize(file) + ":" + (i + 1) + " imports forbidden " + imported);
                        }
                    }
                }
            }
        }
    }

    private static Path findRepoRoot() {
        Path current = Paths.get("").toAbsolutePath();
        while (current != null) {
            if (Files.exists(current.resolve("settings.gradle.kts"))
                    && Files.isDirectory(current.resolve("api"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Could not locate BuildPali repository root from " + Paths.get("").toAbsolutePath());
    }
}
