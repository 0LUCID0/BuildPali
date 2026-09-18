package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 사용자 커스텀 폴더 시스템
 *
 * 기능 8: Custom Collections
 * - 나만의 폴더 생성
 * - 드래그 앤 드롭으로 블록 수집
 * - 프로젝트별 블록 관리
 */
public class CustomCollectionManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(CustomCollectionManager.class);
    private static final Map<String, BlockCollection> collections = new LinkedHashMap<>();
    private static Path collectionsDirectory;

    public static class BlockCollection {
        public final String name;
        public final List<String> blockIds;
        public final String description;
        public final long createdAt;
        public final String color; // 폴더 색상 (hex)

        public BlockCollection(String name, String description, String color) {
            this.name = name;
            this.blockIds = new ArrayList<>();
            this.description = description != null ? description : "";
            this.createdAt = System.currentTimeMillis();
            this.color = color != null ? color : "#808080";
        }

        /**
         * 블록 추가
         */
        public boolean addBlock(Block block) {
            if (block == null) return false;

            String id = Registries.BLOCK.getId(block).toString();
            if (blockIds.contains(id)) return false;

            blockIds.add(id);
            return true;
        }

        /**
         * 블록 제거
         */
        public boolean removeBlock(Block block) {
            if (block == null) return false;

            String id = Registries.BLOCK.getId(block).toString();
            return blockIds.remove(id);
        }

        /**
         * 블록 리스트 가져오기
         */
        public List<Block> getBlocks() {
            List<Block> result = new ArrayList<>();
            for (String id : blockIds) {
                try {
                    Identifier identifier = Identifier.tryParse(id);
                    if (identifier != null) {
                        Block block = Registries.BLOCK.get(identifier);
                        result.add(block);
                    }
                } catch (Throwable ignored) {
                }
            }
            return result;
        }

        /**
         * 블록 포함 여부
         */
        public boolean contains(Block block) {
            String id = Registries.BLOCK.getId(block).toString();
            return blockIds.contains(id);
        }

        /**
         * 블록 개수
         */
        public int size() {
            return blockIds.size();
        }
    }

    /**
     * 초기화
     */
    public static void initialize(Path configDir) {
        collectionsDirectory = configDir.resolve("buildpali").resolve("collections");
        try {
            Files.createDirectories(collectionsDirectory);
            loadCollections();
        } catch (IOException e) {
            LOGGER.error("Failed to initialize collections directory: {}", e.getMessage(), e);
        }
    }

    /**
     * 컬렉션 생성
     */
    public static BlockCollection createCollection(String name, String description, String color) {
        if (name == null || name.trim().isEmpty()) return null;
        if (collections.containsKey(name)) return null;

        BlockCollection collection = new BlockCollection(name, description, color);
        collections.put(name, collection);
        saveCollection(collection);

        return collection;
    }

    /**
     * 컬렉션 가져오기
     */
    public static BlockCollection getCollection(String name) {
        return collections.get(name);
    }

    /**
     * 모든 컬렉션 가져오기
     */
    public static List<BlockCollection> getAllCollections() {
        return new ArrayList<>(collections.values());
    }

    /**
     * 컬렉션 삭제
     */
    public static boolean deleteCollection(String name) {
        BlockCollection collection = collections.remove(name);
        if (collection == null) return false;

        if (collectionsDirectory != null) {
            try {
                Path file = collectionsDirectory.resolve(name + ".collection");
                Files.deleteIfExists(file);
                return true;
            } catch (IOException e) {
                LOGGER.error("Failed to delete collection file: {}", e.getMessage(), e);
                return false;
            }
        }

        return true;
    }

    /**
     * 컬렉션에 블록 추가
     */
    public static boolean addBlockToCollection(String collectionName, Block block) {
        BlockCollection collection = collections.get(collectionName);
        if (collection == null) return false;

        boolean added = collection.addBlock(block);
        if (added) {
            saveCollection(collection);
        }
        return added;
    }

    /**
     * 컬렉션에서 블록 제거
     */
    public static boolean removeBlockFromCollection(String collectionName, Block block) {
        BlockCollection collection = collections.get(collectionName);
        if (collection == null) return false;

        boolean removed = collection.removeBlock(block);
        if (removed) {
            saveCollection(collection);
        }
        return removed;
    }



    /**
     * 컬렉션 파일로 저장
     */
    private static boolean saveCollection(BlockCollection collection) {
        if (collectionsDirectory == null) return false;

        Path file = collectionsDirectory.resolve(collection.name + ".collection");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(file)) {
                writer.write("# Collection: " + collection.name);
                writer.newLine();
                writer.write("# Description: " + collection.description);
                writer.newLine();
                writer.write("# Color: " + collection.color);
                writer.newLine();
                writer.write("# Created: " + new Date(collection.createdAt));
                writer.newLine();
                writer.write("# Count: " + collection.blockIds.size());
                writer.newLine();
                writer.newLine();

                for (String blockId : collection.blockIds) {
                    writer.write(blockId);
                    writer.newLine();
                }
            }

            return true;
        } catch (IOException e) {
            LOGGER.error("Failed to save collection {}: {}", collection.name, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 모든 컬렉션 로드
     */
    private static void loadCollections() {
        if (collectionsDirectory == null) return;

        try {
            if (!Files.exists(collectionsDirectory)) return;

            try (var stream = Files.list(collectionsDirectory)) {
                stream.filter(path -> path.toString().endsWith(".collection"))
                    .forEach(path -> {
                        try {
                            loadCollectionFromFile(path);
                        } catch (IOException e) {
                            LOGGER.error("Failed to load collection from {}: {}", path, e.getMessage(), e);
                        }
                    });
            }

        } catch (IOException e) {
            LOGGER.error("Failed to load collections: {}", e.getMessage(), e);
        }
    }

    /**
     * 파일에서 컬렉션 로드
     */
    private static void loadCollectionFromFile(Path file) throws IOException {
        String name = null;
        String description = "";
        String color = "#808080";
        List<String> blockIds = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (line.startsWith("# Collection:")) {
                    name = line.substring("# Collection:".length()).trim();
                } else if (line.startsWith("# Description:")) {
                    description = line.substring("# Description:".length()).trim();
                } else if (line.startsWith("# Color:")) {
                    color = line.substring("# Color:".length()).trim();
                } else if (!line.startsWith("#") && !line.isEmpty()) {
                    blockIds.add(line);
                }
            }
        }

        if (name != null) {
            BlockCollection collection = new BlockCollection(name, description, color);
            collection.blockIds.addAll(blockIds);
            collections.put(name, collection);
        }
    }

    private static final java.util.regex.Pattern SAFE_FILENAME_PATTERN =
            java.util.regex.Pattern.compile("[^a-zA-Z0-9_\\-]");

    /**
     * 파일 이름 안전하게 변환
     */
    private static String sanitizeFileName(String name) {
        return SAFE_FILENAME_PATTERN.matcher(name).replaceAll("_");
    }

    /**
     * 기본 컬렉션 생성 — 사용자의 완전한 창작 자유도를 위해 기본 강제 컬렉션을 두지 않습니다.
     */
    public static void createDefaultCollections() {
        // No hardcoded collections; user creates collections freely.
    }

    /**
     * 컬렉션 이름 변경
     */
    public static boolean renameCollection(String oldName, String newName) {
        if (oldName == null || newName == null) return false;
        if (oldName.equals(newName)) return true;
        if (collections.containsKey(newName)) return false;

        BlockCollection collection = collections.remove(oldName);
        if (collection == null) return false;

        // 파일 삭제
        try {
            Path oldFile = collectionsDirectory.resolve(sanitizeFileName(oldName) + ".collection");
            Files.deleteIfExists(oldFile);
        } catch (IOException ignored) {
        }

        // 새 이름으로 저장
        BlockCollection newCollection = new BlockCollection(newName, collection.description, collection.color);
        newCollection.blockIds.addAll(collection.blockIds);
        collections.put(newName, newCollection);
        saveCollection(newCollection);

        return true;
    }
}

