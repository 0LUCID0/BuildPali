package dev.buildpali.core.platform.fabric;
import java.lang.reflect.Method;
import java.net.URI;
import java.security.CodeSource;


import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Pattern;

/**
 * Dev-run main class that unpacks Gradle's pathing-jar classpath so Fabric's Knot loader sees every entry, then starts Knot.
 *
 * <p>Picks {@code KnotServer} when {@code fabric.dli.env=server}, otherwise {@code KnotClient}.
 */
public class LauncherWrapper {

    /** Runs before the game's logging is set up (stdout only); its classpath details shown with -Dbuildpali.launcher.debug=true. */
    private static final boolean DEBUG = Boolean.getBoolean("buildpali.launcher.debug");

    private static void debug(String line) {
        if (DEBUG) System.out.println(line);
    }


    private static final Pattern PATH_SEPARATOR_PATTERN = Pattern.compile(Pattern.quote(File.pathSeparator));
    private static final Pattern SPACE_PATTERN = Pattern.compile(" ");

    public static void main(String[] args) throws Throwable {
        // Diagnose FabricLauncherBase CodeSource
        try {
            Class<?> flbClass = Class.forName("net.fabricmc.loader.impl.launch.FabricLauncherBase");
            CodeSource cs = flbClass.getProtectionDomain().getCodeSource();
            debug("[LauncherWrapper] FabricLauncherBase CodeSource: " + (cs != null ? cs.getLocation() : "null"));
            if (cs != null) {
                File csFile = new File(cs.getLocation().toURI());
                debug("[LauncherWrapper] FabricLauncherBase File: " + csFile.getAbsolutePath());
                debug("[LauncherWrapper] FabricLauncherBase Canonical: " + csFile.getCanonicalPath());
            }
        } catch (Exception e) {
            System.err.println("[LauncherWrapper] Failed to diagnose FabricLauncherBase CodeSource:");
            e.printStackTrace();
        }

        String classpath = System.getProperty("java.class.path");
        debug("[LauncherWrapper] Original java.class.path: " + classpath);
        if (classpath != null) {
            String[] entries = PATH_SEPARATOR_PATTERN.split(classpath);
            List<String> expandedEntries = new ArrayList<>();
            for (String entry : entries) {
                File file = new File(entry);
                if (file.isFile() && file.getName().endsWith(".jar") && file.getName().startsWith("gradle-javaexec-classpath")) {
                    debug("[LauncherWrapper] Found pathing JAR: " + entry);
                    try (JarFile jar = new JarFile(file)) {
                        Manifest manifest = jar.getManifest();
                        if (manifest != null) {
                            String classPathAttr = manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
                            debug("[LauncherWrapper] Class-Path attribute: " + classPathAttr);
                            if (classPathAttr != null) {
                                String[] urlEntries = SPACE_PATTERN.split(classPathAttr);
                                for (String urlEntry : urlEntries) {
                                    if (urlEntry.startsWith("file:/")) {
                                        URL url = URI.create(urlEntry).toURL();
                                        expandedEntries.add(new File(url.toURI()).getAbsolutePath());
                                    } else {
                                        File parentDir = file.getParentFile();
                                        File absoluteFile = new File(parentDir, urlEntry);
                                        expandedEntries.add(absoluteFile.getAbsolutePath());
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("[LauncherWrapper] Failed to parse pathing JAR manifest Class-Path: " + entry);
                        e.printStackTrace();
                    }
                } else {
                    expandedEntries.add(entry);
                }
            }
            String newClasspath = String.join(File.pathSeparator, expandedEntries);
            debug("[LauncherWrapper] New java.class.path: " + newClasspath);
            System.setProperty("java.class.path", newClasspath);
        }

        // Delegate directly to KnotClient or KnotServer in the injected environment
        String env = System.getProperty("fabric.dli.env");
        String targetClass = "net.fabricmc.loader.impl.launch.knot.KnotClient";
        if ("server".equals(env)) {
            targetClass = "net.fabricmc.loader.impl.launch.knot.KnotServer";
        }

        try {
            Class<?> mainClass = Class.forName(targetClass);
            Method mainMethod = mainClass.getMethod("main", String[].class);
            mainMethod.invoke(null, (Object) args);
        } catch (Exception e) {
            System.err.println("[LauncherWrapper] Failed to delegate to target class " + targetClass);
            throw e;
        }
    }
}
