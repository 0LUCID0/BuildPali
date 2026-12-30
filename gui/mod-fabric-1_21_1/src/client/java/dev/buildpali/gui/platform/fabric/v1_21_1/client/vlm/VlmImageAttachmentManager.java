package dev.buildpali.gui.platform.fabric.v1_21_1.client.vlm;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;

/**
 * Manages reference image attachments (external drag-and-drop or in-game viewport snapshots)
 * for Vision-Language Model (VLM) architectural analysis and visual critic loops.
 */
public final class VlmImageAttachmentManager {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-vlm");
    private static final VlmImageAttachmentManager INSTANCE = new VlmImageAttachmentManager();

    private Path currentImagePath;
    private String currentImageName;
    private byte[] currentImageBytes;
    private boolean isViewportSnapshot;

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private VlmImageAttachmentManager() {}

    public static VlmImageAttachmentManager getInstance() {
        return INSTANCE;
    }

    public synchronized boolean hasAttachment() {
        return currentImageBytes != null && currentImageBytes.length > 0;
    }

    public synchronized String getAttachmentName() {
        return currentImageName != null ? currentImageName : "";
    }

    public synchronized Path getAttachmentPath() {
        return currentImagePath;
    }

    public synchronized byte[] getAttachmentBytes() {
        return currentImageBytes;
    }

    public synchronized boolean isViewportSnapshot() {
        return isViewportSnapshot;
    }

    /**
     * Attaches an external image file dragged and dropped into the Minecraft window.
     */
    public synchronized boolean attachImage(Path path) {
        if (path == null || !Files.exists(path)) {
            return false;
        }

        String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!fileName.endsWith(".png") && !fileName.endsWith(".jpg")
                && !fileName.endsWith(".jpeg") && !fileName.endsWith(".webp") && !fileName.endsWith(".bmp")) {
            LOG.warn("Unsupported image file format: {}", fileName);
            return false;
        }

        try {
            byte[] bytes = Files.readAllBytes(path);
            this.currentImagePath = path;
            this.currentImageName = path.getFileName().toString();
            this.currentImageBytes = bytes;
            this.isViewportSnapshot = false;
            persistToSharedCache(bytes);

            EditorState.get().showToast(Text.translatable("gui.vlm.attached", currentImageName).getString(), false);
            notifyChanged();
            return true;
        } catch (IOException e) {
            LOG.error("Failed to read dropped image file: {}", path, e);
            return false;
        }
    }

    /**
     * Captures current game framebuffer viewport and attaches as a VLM snapshot.
     */
    public synchronized boolean captureAndAttachViewport() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getFramebuffer() == null) {
            return false;
        }

        try {
            NativeImage image = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer());
            if (image == null) return false;

            byte[] bytes = image.getBytes();
            image.close();

            this.currentImagePath = null;
            this.currentImageName = "viewport_snapshot_" + (System.currentTimeMillis() % 10000) + ".png";
            this.currentImageBytes = bytes;
            this.isViewportSnapshot = true;
            persistToSharedCache(bytes);

            EditorState.get().showToast(Text.translatable("gui.vlm.viewport_captured").getString(), false);
            notifyChanged();
            return true;
        } catch (Throwable t) {
            LOG.error("Failed to capture framebuffer snapshot for VLM", t);
            return false;
        }
    }

    /**
     * Automatically captures the game viewport and dispatches a visual critique request
     * to the AI agent to critique the just-completed construction.
     */
    public synchronized boolean autoCaptureAndSendForCritique(String customPrompt) {
        if (!captureAndAttachViewport()) {
            return false;
        }
        String prompt = (customPrompt != null && !customPrompt.trim().isEmpty())
                ? customPrompt.trim()
                : Text.translatable("gui.vlm.default_critique_prompt").getString();
        OmniChatManager.getInstance()
                .sendMessage("[Visual Critique: Viewport Snapshot] " + prompt);
        clearAttachment();
        return true;
    }

    /**
     * Detaches and clears current image.
     */
    public synchronized void clearAttachment() {
        this.currentImagePath = null;
        this.currentImageName = null;
        this.currentImageBytes = null;
        this.isViewportSnapshot = false;
        notifyChanged();
    }

    /**
     * Formats image data as base64 data URI for multi-modal API payload.
     */
    public synchronized String toBase64DataUrl() {
        if (currentImageBytes == null || currentImageBytes.length == 0) {
            return "";
        }
        String mime = (currentImageName != null && (currentImageName.endsWith(".jpg") || currentImageName.endsWith(".jpeg")))
                ? "image/jpeg" : "image/png";
        return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(currentImageBytes);
    }

    public synchronized String toBase64String() {
        if (currentImageBytes == null || currentImageBytes.length == 0) {
            return "";
        }
        return Base64.getEncoder().encodeToString(currentImageBytes);
    }

    private void persistToSharedCache(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return;
        try {
            Path cacheDir = net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getGameDir().resolve("buildpali").resolve("ai").resolve("vlm_cache");
            Files.createDirectories(cacheDir);
            dev.buildpali.api.io.SafeFiles.write(cacheDir.resolve("latest_reference.png"), bytes);
        } catch (Throwable t) {
            LOG.warn("Failed to persist VLM attachment to shared cache", t);
        }
    }

    public void addListener(Runnable listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    private void notifyChanged() {
        for (Runnable r : listeners) {
            try {
                r.run();
            } catch (Throwable t) {
                LOG.warn("VLM attachment listener failed", t);
            }
        }
    }
}
