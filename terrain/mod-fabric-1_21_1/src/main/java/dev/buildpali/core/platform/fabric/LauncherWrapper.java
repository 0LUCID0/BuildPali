package dev.buildpali.core.platform.fabric;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.regex.Pattern;

/**
 * Dev-run main class that unpacks Gradle's pathing-jar classpath so Fabric's Knot loader sees every entry, then starts Knot.
 *
 * <p>Picks {@code KnotServer} when {@code fabric.dli.env=server}, otherwise {@code KnotClient}.
 */
public class LauncherWrapper {

    private static final Pattern PATH_SEPARATOR_PATTERN = Pattern.compile(Pattern.quote(File.pathSeparator));
    private static final Pattern SPACE_PATTERN = Pattern.compile(" ");

    // the classpath and launch details: debug (they were printed on every launch)
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-terrain");

    public static void main(String[] args) throws Throwable {
        // 1. FabricLauncherBase 진단
        try {
            Class<?> flbClass = Class.forName("net.fabricmc.loader.impl.launch.FabricLauncherBase");
            CodeSource cs = flbClass.getProtectionDomain().getCodeSource();
            LOGGER.debug("FabricLauncherBase CodeSource: " + (cs != null ? cs.getLocation() : "null"));
            if (cs != null) {
                File csFile = new File(cs.getLocation().toURI());
                LOGGER.debug("FabricLauncherBase File: " + csFile.getAbsolutePath());
                LOGGER.debug("FabricLauncherBase Canonical: " + csFile.getCanonicalPath());
            }
        } catch (ClassNotFoundException e) {
            LOGGER.error("FabricLauncherBase not found in classpath", e);
            throw e;
        } catch (Exception e) {
            LOGGER.error("Error diagnosing FabricLauncherBase", e);
        }

        // 2. Classpath 확장 로직
        String classpath = System.getProperty("java.class.path");
        if (classpath != null) {
            String[] entries = PATH_SEPARATOR_PATTERN.split(classpath);
            List<String> expandedEntries = new ArrayList<>();

            for (String entry : entries) {
                File file = new File(entry);
                if (file.isFile() && file.getName().endsWith(".jar") && file.getName().startsWith("gradle-javaexec-classpath")) {
                    LOGGER.debug("Pathing JAR found: " + entry);
                    try (JarFile jar = new JarFile(file)) {
                        Manifest manifest = jar.getManifest();
                        if (manifest != null) {
                            String classPathAttr = manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
                            if (classPathAttr != null) {
                                String[] urlEntries = SPACE_PATTERN.split(classPathAttr);
                                for (String urlEntry : urlEntries) {
                                    if (urlEntry.startsWith("file:/")) {
                                        URL url = URI.create(urlEntry).toURL();
                                        expandedEntries.add(new File(url.toURI()).getAbsolutePath());
                                    } else {
                                        expandedEntries.add(new File(file.getParentFile(), urlEntry).getAbsolutePath());
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        LOGGER.warn("Failed to parse Pathing JAR manifest: " + entry, e);
                    }
                } else {
                    expandedEntries.add(entry);
                }
            }
            System.setProperty("java.class.path", String.join(File.pathSeparator, expandedEntries));
        }

        // 3. KnotClient/KnotServer 위임
        String env = System.getProperty("fabric.dli.env", "client");
        String targetClass = "server".equals(env)
                ? "net.fabricmc.loader.impl.launch.knot.KnotServer"
                : "net.fabricmc.loader.impl.launch.knot.KnotClient";

        try {
            Class<?> mainClass = Class.forName(targetClass);
            Method mainMethod = mainClass.getMethod("main", String[].class);
            LOGGER.debug("Delegating to target class: " + targetClass);
            mainMethod.invoke(null, (Object) args);
        } catch (Exception e) {
            LOGGER.error("Failed to delegate to target class (" + targetClass + ")", e);
            throw e;
        }
    }
}