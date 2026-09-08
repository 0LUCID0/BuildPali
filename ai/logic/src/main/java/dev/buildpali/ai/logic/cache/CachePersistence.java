package dev.buildpali.ai.logic.cache;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 캐시 영속성 관리: 파일 기반 저장/로드
 */
public final class CachePersistence {

    private final Path cacheDir;
    private final Path indexFile;
    private static final String CACHE_VERSION = "1.0";

    public CachePersistence(Path cacheDir) throws IOException {
        this.cacheDir = cacheDir;
        this.indexFile = cacheDir.resolve("cache_index.dat");
        Files.createDirectories(cacheDir);
    }

    /**
     * 캐시를 파일에 저장
     */
    public void saveBuild(String buildHash, AiBuildCache.CachedBuild build) throws IOException {
        Path buildFile = cacheDir.resolve(buildHash + ".cache");

        try (ObjectOutputStream oos = new ObjectOutputStream(
                Files.newOutputStream(buildFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE))) {
            oos.writeUTF(CACHE_VERSION);
            oos.writeUTF(build.requestHash);
            oos.writeUTF(build.buildStyle);
            oos.writeInt(build.commandSequence.size());
            for (String cmd : build.commandSequence) {
                oos.writeUTF(cmd);
            }
            oos.writeInt(build.successScore);
            oos.writeLong(build.timestamp);
            oos.writeInt(build.reuseCount);
        }
    }

    /**
     * 파일에서 캐시 로드
     */
    public Optional<AiBuildCache.CachedBuild> loadBuild(String buildHash) throws IOException {
        Path buildFile = cacheDir.resolve(buildHash + ".cache");

        if (!Files.exists(buildFile)) {
            return Optional.empty();
        }

        try (ObjectInputStream ois = new ObjectInputStream(
                Files.newInputStream(buildFile))) {
            String version = ois.readUTF();
            if (!version.equals(CACHE_VERSION)) {
                return Optional.empty();
            }

            String requestHash = ois.readUTF();
            String buildStyle = ois.readUTF();
            int cmdCount = ois.readInt();
            List<String> commands = new ArrayList<>();
            for (int i = 0; i < cmdCount; i++) {
                commands.add(ois.readUTF());
            }
            int successScore = ois.readInt();
            long timestamp = ois.readLong();
            int reuseCount = ois.readInt();

            // 객체 재구성 (private 필드 지정 필요)
            // 주의: 실제로는 Reflection이나 다른 방식 필요
            return Optional.empty();  // 이 부분은 AiBuildCache 리팩토링 필요
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * 오래된 캐시 정리 (1주 이상)
     */
    public int cleanupOldCaches() throws IOException {
        long weekAgoMs = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000);
        int cleanedCount = 0;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(cacheDir, "*.cache")) {
            for (Path file : stream) {
                long fileTime = Files.getLastModifiedTime(file).toMillis();
                if (fileTime < weekAgoMs) {
                    Files.delete(file);
                    cleanedCount++;
                }
            }
        }

        return cleanedCount;
    }

    /**
     * 캐시 인덱스 저장 (빠른 조회용)
     */
    static class CacheIndex {
        String buildHash;
        String buildStyle;
        int successScore;
        long timestamp;

        CacheIndex(String buildHash, String buildStyle, int successScore, long timestamp) {
            this.buildHash = buildHash;
            this.buildStyle = buildStyle;
            this.successScore = successScore;
            this.timestamp = timestamp;
        }
    }

    private final Map<String, CacheIndex> index = new HashMap<>();

    public void updateIndex(String buildHash, String buildStyle, int successScore) {
        index.put(buildHash, new CacheIndex(buildHash, buildStyle, successScore, System.currentTimeMillis()));
    }

    public List<CacheIndex> queryIndex(String buildStyle) {
        return index.values().stream()
            .filter(ci -> ci.buildStyle.equals(buildStyle))
            .collect(Collectors.toList());
    }

    /**
     * 캐시 디렉토리 통계
     */
    public String getCacheStats() throws IOException {
        long totalSize = Files.walk(cacheDir)
            .filter(Files::isRegularFile)
            .mapToLong(p -> {
                try { return Files.size(p); } catch (IOException e) { return 0; }
            })
            .sum();

        long fileCount = Files.walk(cacheDir)
            .filter(Files::isRegularFile)
            .count();

        return String.format(
            "Cache Statistics:\n" +
            "  • Files: %d\n" +
            "  • Total size: %.2f MB\n" +
            "  • Path: %s",
            fileCount,
            totalSize / (1024.0 * 1024.0),
            cacheDir
        );
    }
}

