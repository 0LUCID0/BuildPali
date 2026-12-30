package dev.buildpali.ai.logic.mcp;

import dev.buildpali.api.io.SafeFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Objects;

/**
 * Loads, generates, and validates the bearer authentication token stored at
 * {@code config/buildpali/mcp-token}.
 */
public final class McpTokenManager {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final Path tokenFile;
    private final String token;

    private McpTokenManager(Path tokenFile, String token) {
        this.tokenFile = Objects.requireNonNull(tokenFile, "tokenFile");
        this.token = Objects.requireNonNull(token, "token");
    }

    public static McpTokenManager loadOrCreate(Path tokenFile) throws IOException {
        Objects.requireNonNull(tokenFile, "tokenFile");
        if (Files.exists(tokenFile)) {
            String existing = new String(Files.readAllBytes(tokenFile), StandardCharsets.UTF_8).trim();
            if (!existing.isEmpty()) {
                return new McpTokenManager(tokenFile, existing);
            }
        }
        Path parent = tokenFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String generated = generateTokenHex();
        SafeFiles.write(tokenFile, generated + "\n");
        return new McpTokenManager(tokenFile, generated);
    }

    public static String generateTokenHex() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b & 0xFF));
        }
        return sb.toString();
    }

    public Path getTokenFile() {
        return tokenFile;
    }

    public String getToken() {
        return token;
    }

    public boolean matches(String suppliedToken) {
        if (suppliedToken == null) {
            return false;
        }
        return MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8),
                suppliedToken.trim().getBytes(StandardCharsets.UTF_8));
    }

    public static String extractBearerToken(String authorizationHeader) {
        if (authorizationHeader == null) {
            return null;
        }
        String trimmed = authorizationHeader.trim();
        if (trimmed.length() < 8) {
            return null;
        }
        if (!trimmed.substring(0, 7).equalsIgnoreCase("Bearer ")) {
            return null;
        }
        String token = trimmed.substring(7).trim();
        return token.isEmpty() ? null : token;
    }
}
