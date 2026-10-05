package dev.buildpali.core.platform.fabric.v1_21_1;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Appender;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * BuildPali's log levels by area, set at launch: {@code -Dbuildpali.log=history:trace,edit:debug} ({@code *:debug} for
 * every BuildPali logger). An area is a logger's name after {@code buildpali-} (history, edit, command, jobs, gui,
 * camera, ...). The game's log setup sends only INFO and up to latest.log and the console (DEBUG to debug.log in a dev
 * run, nowhere in a release); an area set here writes to all of them at its level, so its lines show without editing
 * the game's log config.
 *
 * <p>Levels: ERROR a requested operation failed or data may be lost; WARN it failed and a fallback took over (once per
 * cause); INFO a few lines per session (start, world join, loaded counts); DEBUG one line per user action (editor
 * opened, job done); TRACE per batch, chunk, packet or tick.
 */
public final class LogLevels {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-core");
    private static final String PROPERTY = "buildpali.log";

    private LogLevels() {}

    /** The property's levels, applied (again: loggers made since, for {@code *}). Nothing when it is unset. */
    public static void apply() {
        String spec = System.getProperty(PROPERTY, "").trim();
        if (spec.isEmpty()) return;
        Map<String, Level> wanted = parse(spec);
        if (wanted.isEmpty()) return;
        try {
            LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
            Configuration cfg = ctx.getConfiguration();
            Level all = wanted.remove("*");
            if (all != null) {
                for (org.apache.logging.log4j.core.Logger l : ctx.getLoggers()) {
                    String n = l.getName();
                    if (n.startsWith("buildpali") && !wanted.containsKey(n)) wanted.put(n, all);
                }
            }
            for (Map.Entry<String, Level> e : wanted.entrySet()) set(cfg, e.getKey(), e.getValue());
            ctx.updateLoggers();
            LOG.info("Log levels from -D{}: {}", PROPERTY, spec);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Could not apply -D{}={}", PROPERTY, spec, e);
        }
    }

    /** "history:trace, edit:debug" to {buildpali-history: TRACE, buildpali-edit: DEBUG}; "*" kept as is. */
    static Map<String, Level> parse(String spec) {
        Map<String, Level> out = new LinkedHashMap<>();
        for (String part : spec.split(",")) {
            String[] kv = part.trim().split(":");
            if (kv.length != 2) continue;
            String area = kv[0].trim();
            Level level = Level.toLevel(kv[1].trim().toUpperCase(Locale.ROOT), null);
            if (area.isEmpty() || level == null) {
                LOG.warn("Ignoring '{}' in -D{} (area:level, level one of trace debug info warn error)", part.trim(), PROPERTY);
                continue;
            }
            String name = area.equals("*") || area.startsWith("buildpali") ? area : "buildpali-" + area;
            out.put(name, level);
        }
        return out;
    }

    private static void set(Configuration cfg, String name, Level level) {
        LoggerConfig existing = cfg.getLoggerConfig(name);
        LoggerConfig lc = existing.getName().equals(name) ? existing : new LoggerConfig(name, level, false);
        lc.setLevel(level);
        lc.setAdditive(false);
        if (lc != existing) {
            // every appender the game set up, unfiltered: the area's own level decides
            for (Appender a : cfg.getAppenders().values()) lc.addAppender(a, null, null);
            cfg.addLogger(name, lc);
        }
    }
}
