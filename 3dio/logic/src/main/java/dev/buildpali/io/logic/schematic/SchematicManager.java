package dev.buildpali.io.logic.schematic;

import dev.buildpali.api.clipboard.Clipboard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 스케매틱 파일을 관리하는 매니저.
 * 저장, 로드, 목록 조회, 삭제 기능을 제공.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SchematicManager {

    private final Path schematicsDir;
    private final SchematicFormat.BlockFactory blockFactory;
    private final SchematicFormat.ClipboardFactory clipboardFactory;

    /**
     * SchematicManager 생성자
     *
     * @param schematicsDir 스케매틱 저장 디렉토리
     * @param blockFactory 블록 생성 팩토리
     * @param clipboardFactory 클립보드 생성 팩토리
     */
    public SchematicManager(Path schematicsDir,
                            SchematicFormat.BlockFactory blockFactory,
                            SchematicFormat.ClipboardFactory clipboardFactory) {
        this.schematicsDir = schematicsDir;
        this.blockFactory = blockFactory;
        this.clipboardFactory = clipboardFactory;

        try {
            Files.createDirectories(schematicsDir);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create schematics directory", e);
        }
    }

    /**
     * 클립보드를 스케매틱 파일로 저장
     *
     * @param clipboard 저장할 클립보드
     * @param name 파일 이름 (확장자 제외)
     * @throws IOException 저장 실패 시
     */
    public void save(Clipboard clipboard, String name) throws IOException {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");
        SchematicFormat.save(clipboard, file);
    }

    /**
     * 스케매틱 파일에서 클립보드 로드
     *
     * @param name 파일 이름 (확장자 옵션)
     * @return 로드된 클립보드
     * @throws IOException 로드 실패 시
     */
    public Clipboard load(String name) throws IOException {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");

        if (!Files.exists(file)) {
            file = schematicsDir.resolve(safeName);
            if (!Files.exists(file)) {
                throw new IOException("Schematic not found: " + name);
            }
        }

        return SchematicFormat.load(file, blockFactory, clipboardFactory);
    }

    /**
     * 사용 가능한 모든 스케매틱 목록 조회
     *
     * @return 스케매틱 정보 목록
     * @throws IOException 조회 실패 시
     */
    public List<SchematicInfo> list() throws IOException {
        List<SchematicInfo> result = new ArrayList<>();

        if (!Files.exists(schematicsDir)) {
            return result;
        }

        try (Stream<Path> stream = Files.list(schematicsDir)) {
            stream.filter(p -> p.toString().endsWith(".schem") || p.toString().endsWith(".schematic"))
                  .forEach(p -> {
                      String fileName = p.getFileName().toString();
                      String name = stripSchematicExtension(fileName);
                      try {
                          long size = Files.size(p);
                          long modified = Files.getLastModifiedTime(p).toMillis();
                          result.add(new SchematicInfo(name, size, modified));
                      } catch (IOException ignored) {
                          result.add(new SchematicInfo(name, 0, 0));
                      }
                  });
        }

        result.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return result;
    }

    /**
     * 스케매틱 파일 삭제
     *
     * @param name 파일 이름
     * @return 삭제 성공 여부
     * @throws IOException 삭제 실패 시
     */
    public boolean delete(String name) throws IOException {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");

        if (!Files.exists(file)) {
            file = schematicsDir.resolve(safeName + ".schematic");
        }

        if (Files.exists(file)) {
            Files.delete(file);
            return true;
        }
        return false;
    }

    /**
     * 스케매틱 존재 여부 확인
     *
     * @param name 파일 이름
     * @return 존재하면 true
     */
    public boolean exists(String name) {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");
        if (Files.exists(file)) return true;

        file = schematicsDir.resolve(safeName + ".schematic");
        return Files.exists(file);
    }

    /**
     * 스케매틱 디렉토리 경로 반환
     *
     * @return 디렉토리 경로
     */
    public Path getSchematicsDir() {
        return schematicsDir;
    }

    private static String stripSchematicExtension(String fileName) {
        if (fileName.endsWith(".schematic")) {
            return fileName.substring(0, fileName.length() - 10);
        } else if (fileName.endsWith(".schem")) {
            return fileName.substring(0, fileName.length() - 6);
        }
        return fileName;
    }

    private static final java.util.regex.Pattern INVALID_FILENAME_CHARS =
            java.util.regex.Pattern.compile("[^a-zA-Z0-9_\\-.]");

    /**
     * 이름 정규화 (디렉토리 탐색 공격 방지)
     */
    private String sanitizeName(String name) {
        return INVALID_FILENAME_CHARS.matcher(name).replaceAll("_");
    }

    /**
     * 스케매틱 파일 정보
     */
    public static class SchematicInfo {
        private final String name;
        private final long sizeBytes;
        private final long modifiedTime;

        public SchematicInfo(String name, long sizeBytes, long modifiedTime) {
            this.name = name;
            this.sizeBytes = sizeBytes;
            this.modifiedTime = modifiedTime;
        }

        public String getName() { return name; }
        public long getSizeBytes() { return sizeBytes; }
        public long getModifiedTime() { return modifiedTime; }

        public String getFormattedSize() {
            if (sizeBytes < 1024) return sizeBytes + " B";
            if (sizeBytes < 1024 * 1024) return String.format("%.1f KB", sizeBytes / 1024.0);
            return String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0));
        }
    }
}

