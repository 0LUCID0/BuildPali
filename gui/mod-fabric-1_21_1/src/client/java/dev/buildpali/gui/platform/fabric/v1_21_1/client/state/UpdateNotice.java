package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.util.Util;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * The version of the mod worth getting: asked of the release site once at the start, or the server's own when joined.
 * Nothing about the player or the server is sent, nothing is installed, and no answer means no notice.
 */
public final class UpdateNotice {

    /** @param notes what the release says changed, "" when not known; @param forServer it is the joined server's version */
    public record Notice(String version, String notes, boolean forServer) {}

    /** A release as the site describes it. */
    record Release(String version, String notes) {}

    private static final int NOTES_MAX = 700;
    private static volatile Release newest;
    private static boolean asked;

    private UpdateNotice() {}

    /** Asks for the newest release, once per game start and only when the setting is on. */
    public static void askOnce() {
        if (asked || !EditorState.get().checkUpdates) return;
        asked = true;
        String site = site();
        if (!site.startsWith("https://github.com/")) return;
        HttpRequest request = HttpRequest.newBuilder(URI.create(site.replace("https://github.com/", "https://api.github.com/repos/") + "/releases/latest"))
            .timeout(Duration.ofSeconds(10)).header("Accept", "application/vnd.github+json").build();
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
            .sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenAccept(answer -> { if (answer.statusCode() == 200) newest = read(answer.body()); })
            .exceptionally(offline -> {
                LoggerFactory.getLogger("buildpali-gui").debug("Could not ask for the newest version", offline);
                return null;
            });
    }

    /** What to show now, or null. */
    public static Notice current() {
        EditorState st = EditorState.get();
        if (!st.checkUpdates) return null;
        ServerVersionStore.Server server = ServerVersionStore.get();
        return choose(VersionPayload.installed(), newest, server == null ? null : server.mod(), st.skippedVersion);
    }

    /** On a server with the mod only its own version is worth having; elsewhere a newer one. */
    static Notice choose(String own, Release newest, String server, String skipped) {
        if (server != null && !server.isEmpty()) {
            if (server.equals(own) || server.equals(skipped)) return null;
            boolean known = newest != null && newest.version().equals(server);
            return new Notice(server, known ? newest.notes() : "", true);
        }
        if (newest == null || newest.version().equals(skipped) || !newer(newest.version(), own)) return null;
        return new Notice(newest.version(), newest.notes(), false);
    }

    private static boolean newer(String version, String own) {
        try {
            return SemanticVersion.parse(version).compareTo((Version) SemanticVersion.parse(own)) > 0;
        } catch (VersionParsingException e) {
            return false;
        }
    }

    /** The site's JSON for one release; null when it isn't one. */
    static Release read(String json) {
        try {
            JsonObject release = JsonParser.parseString(json).getAsJsonObject();
            String version = release.get("tag_name").getAsString().replaceFirst("^v", "");
            var body = release.get("body");
            String notes = body == null || body.isJsonNull() ? "" : body.getAsString().replace("\r", "").replaceAll("(?m)^#+ *|\\*\\*|`", "").strip();
            return new Release(version, notes.length() > NOTES_MAX ? notes.substring(0, NOTES_MAX).strip() + "..." : notes);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Opens the page {@code version} is downloaded from in the browser; the list of versions for "". */
    public static void openPage(String version) {
        if (!site().isEmpty()) Util.getOperatingSystem().open(URI.create(page(site(), version)));
    }

    static String page(String site, String version) {
        return site + "/releases" + (version.isEmpty() ? "" : "/tag/v" + version.replace("+", "%2B"));
    }

    /** Where releases are published: the core mod's own link to its sources. */
    private static String site() {
        return FabricLoader.getInstance().getModContainer("buildpali-core")
            .flatMap(mod -> mod.getMetadata().getContact().get("sources")).orElse("");
    }
}
