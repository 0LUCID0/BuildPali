package dev.buildpali;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Bootstraps Minecraft once per test JVM before any test class, so a class that touches the registries first cannot
 * leave them failed to initialise for every later test (the JVM keeps a failed static initialiser).
 *
 * <p>JUnit loads this extension through the application class loader, while fabric-loader-junit loads the tests and
 * Minecraft through Fabric's loader (with access wideners applied). So Minecraft is reached by reflection through the
 * test class's own loader, never linked from here.
 */
public final class MinecraftBootstrapExtension implements BeforeAllCallback {

    private static volatile boolean done;

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        if (done) return;
        synchronized (MinecraftBootstrapExtension.class) {
            if (done) return;
            ClassLoader loader = context.getRequiredTestClass().getClassLoader();
            Class.forName("net.minecraft.SharedConstants", true, loader).getMethod("createGameVersion").invoke(null);
            Class.forName("net.minecraft.Bootstrap", true, loader).getMethod("initialize").invoke(null);
            done = true;
        }
    }
}
