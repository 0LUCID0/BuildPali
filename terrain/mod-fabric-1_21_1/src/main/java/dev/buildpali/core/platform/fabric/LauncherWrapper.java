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
import java.util.logging.Level;
import java.util.logging.Logger;

public class LauncherWrapper {

    // 자바 내장 로깅 프레임워크 사용 (추가 의존성 불필요)
    private static final Logger LOGGER = Logger.getLogger(LauncherWrapper.class.getName());

    public static void main(String[] args) throws Throwable {
        // 1. FabricLauncherBase 진단
        try {
            Class<?> flbClass = Class.forName("net.fabricmc.loader.impl.launch.FabricLauncherBase");
            CodeSource cs = flbClass.getProtectionDomain().getCodeSource();

            if (cs != null) {
                File csFile = new File(cs.getLocation().toURI());
                LOGGER.info("FabricLauncherBase Location: " + csFile.getAbsolutePath());
            } else {
                LOGGER.warning("FabricLauncherBase CodeSource is null.");
            }
        } catch (ClassNotFoundException e) {
            LOGGER.log(Level.SEVERE, "FabricLauncherBase class not found. Please check your classpath.", e);
            throw e;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error diagnosing FabricLauncherBase", e);
        }

        // 2. Classpath 확장 로직
        String classpath = System.getProperty("java.class.path");
        if (classpath != null) {
            String[] entries = classpath.split(File.pathSeparator);
            List<String> expandedEntries = new ArrayList<>();

            for (String entry : entries) {
                File file = new File(entry);
                if (file.isFile() && file.getName().endsWith(".jar") && file.getName().startsWith("gradle-javaexec-classpath")) {
                    LOGGER.info("Pathing JAR found: " + entry);
                    try (JarFile jar = new JarFile(file)) {
                        Manifest manifest = jar.getManifest();
                        if (manifest != null) {
                            String classPathAttr = manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
                            if (classPathAttr != null) {
                                String[] urlEntries = classPathAttr.split(" ");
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
                        LOGGER.log(Level.WARNING, "Failed to parse Pathing JAR manifest: " + entry, e);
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
            LOGGER.info("Delegating to target class: " + targetClass);
            mainMethod.invoke(null, (Object) args);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to delegate to target class (" + targetClass + ")", e);
            throw e;
        }
    }
}