package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.*;

/**
 * 문자열 기반 팔레트 공유
 *
 * 기능 9: String Import/Export
 * - 폴더나 핫바 블록 배열을 Base64 코드로 변환
 * - 다른 유저와 복사/붙여넣기로 공유
 */
public class PaletteShareCodec {

    private static final String CODEC_VERSION = "v1";
    private static final String PREFIX = "BPPAL"; // BuildPali Palette
    private static final java.util.regex.Pattern COMMA_PATTERN = java.util.regex.Pattern.compile(",");

    /**
     * 블록 리스트를 공유 코드로 인코딩
     */
    public static String encode(List<Block> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return "";
        }

        try {
            // 블록 ID 리스트 생성
            List<String> blockIds = new ArrayList<>();
            for (Block block : blocks) {
                String id = Registries.BLOCK.getId(block).toString();
                blockIds.add(id);
            }

            // JSON 형식으로 직렬화
            StringBuilder json = new StringBuilder();
            json.append("{\"version\":\"").append(CODEC_VERSION).append("\",");
            json.append("\"blocks\":[");

            for (int i = 0; i < blockIds.size(); i++) {
                if (i > 0) json.append(",");
                json.append("\"").append(blockIds.get(i)).append("\"");
            }

            json.append("]}");

            // Base64 인코딩
            String base64 = Base64.getEncoder().encodeToString(json.toString().getBytes("UTF-8"));

            // 프리픽스 추가
            return PREFIX + ":" + base64;

        } catch (Exception e) {
            System.err.println("Failed to encode palette: " + e.getMessage());
            return "";
        }
    }

    /**
     * 공유 코드를 블록 리스트로 디코딩
     */
    public static List<Block> decode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return Collections.emptyList();
        }

        try {
            // 프리픽스 확인
            if (!code.startsWith(PREFIX + ":")) {
                return Collections.emptyList();
            }

            String base64 = code.substring((PREFIX + ":").length());

            // Base64 디코딩
            byte[] decoded = Base64.getDecoder().decode(base64);
            String json = new String(decoded, "UTF-8");

            // JSON 파싱 (간단한 파서)
            List<Block> blocks = new ArrayList<>();

            // "blocks" 배열 추출
            int blocksStart = json.indexOf("\"blocks\":[");
            if (blocksStart < 0) return Collections.emptyList();

            int arrayStart = json.indexOf('[', blocksStart);
            int arrayEnd = json.indexOf(']', arrayStart);
            if (arrayStart < 0 || arrayEnd < 0) return Collections.emptyList();

            String arrayContent = json.substring(arrayStart + 1, arrayEnd);

            // 블록 ID 추출
            String[] parts = COMMA_PATTERN.split(arrayContent);
            for (String part : parts) {
                String trimmed = part.trim();
                if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                    String blockId = trimmed.substring(1, trimmed.length() - 1);

                    try {
                        Identifier identifier = Identifier.tryParse(blockId);
                        if (identifier != null) {
                            Block block = Registries.BLOCK.get(identifier);
                            blocks.add(block);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            return blocks;

        } catch (Exception e) {
            System.err.println("Failed to decode palette: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 아이템 스택 배열을 공유 코드로 인코딩
     */
    public static String encodeItemStacks(ItemStack[] items) {
        if (items == null || items.length == 0) {
            return "";
        }

        List<Block> blocks = new ArrayList<>();
        for (ItemStack item : items) {
            if (!item.isEmpty()) {
                Block block = Block.getBlockFromItem(item.getItem());
                if (block != null) {
                    blocks.add(block);
                }
            }
        }

        return encode(blocks);
    }

    /**
     * 컬렉션을 공유 코드로 인코딩
     */
    public static String encodeCollection(CustomCollectionManager.BlockCollection collection) {
        if (collection == null) return "";

        return encode(collection.getBlocks());
    }

    /**
     * 공유 코드 유효성 검사
     */
    public static boolean isValidCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return false;
        }

        if (!code.startsWith(PREFIX + ":")) {
            return false;
        }

        try {
            String base64 = code.substring((PREFIX + ":").length());
            Base64.getDecoder().decode(base64);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 압축된 코드 생성 (긴 팔레트용)
     */
    public static String encodeCompressed(List<Block> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return "";
        }

        try {
            // 블록 ID를 짧은 인덱스로 변환
            Map<String, Integer> blockIndex = new HashMap<>();
            List<Integer> indices = new ArrayList<>();

            for (Block block : blocks) {
                String id = Registries.BLOCK.getId(block).toString();

                if (!blockIndex.containsKey(id)) {
                    blockIndex.put(id, blockIndex.size());
                }

                indices.add(blockIndex.get(id));
            }

            // 딕셔너리 + 인덱스 리스트 생성
            StringBuilder compressed = new StringBuilder();
            compressed.append("{\"v\":\"").append(CODEC_VERSION).append("\",");
            compressed.append("\"d\":["); // dictionary

            // 딕셔너리를 인덱스 순으로 정렬
            List<Map.Entry<String, Integer>> sortedDict = new ArrayList<>(blockIndex.entrySet());
            sortedDict.sort(Comparator.comparingInt(Map.Entry::getValue));

            for (int i = 0; i < sortedDict.size(); i++) {
                if (i > 0) compressed.append(",");
                compressed.append("\"").append(sortedDict.get(i).getKey()).append("\"");
            }

            compressed.append("],\"i\":["); // indices

            for (int i = 0; i < indices.size(); i++) {
                if (i > 0) compressed.append(",");
                compressed.append(indices.get(i));
            }

            compressed.append("]}");

            // Base64 인코딩
            String base64 = Base64.getEncoder().encodeToString(compressed.toString().getBytes("UTF-8"));

            return PREFIX + "C:" + base64; // C = Compressed

        } catch (Exception e) {
            System.err.println("Failed to encode compressed palette: " + e.getMessage());
            return "";
        }
    }

    /**
     * 압축된 코드 디코딩
     */
    public static List<Block> decodeCompressed(String code) {
        if (code == null || !code.startsWith(PREFIX + "C:")) {
            return Collections.emptyList();
        }

        try {
            String base64 = code.substring((PREFIX + "C:").length());
            byte[] decoded = Base64.getDecoder().decode(base64);
            String json = new String(decoded, "UTF-8");

            // 딕셔너리 추출
            int dictStart = json.indexOf("\"d\":[");
            int dictArrayStart = json.indexOf('[', dictStart);
            int dictArrayEnd = json.indexOf(']', dictArrayStart);

            String dictContent = json.substring(dictArrayStart + 1, dictArrayEnd);
            List<String> dictionary = new ArrayList<>();

            for (String part : COMMA_PATTERN.split(dictContent)) {
                String trimmed = part.trim();
                if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                    dictionary.add(trimmed.substring(1, trimmed.length() - 1));
                }
            }

            // 인덱스 추출
            int indicesStart = json.indexOf("\"i\":[");
            int indicesArrayStart = json.indexOf('[', indicesStart);
            int indicesArrayEnd = json.indexOf(']', indicesArrayStart);

            String indicesContent = json.substring(indicesArrayStart + 1, indicesArrayEnd);
            List<Integer> indices = new ArrayList<>();

            for (String part : COMMA_PATTERN.split(indicesContent)) {
                try {
                    indices.add(Integer.parseInt(part.trim()));
                } catch (NumberFormatException ignored) {
                }
            }

            // 블록 복원
            List<Block> blocks = new ArrayList<>();
            for (int index : indices) {
                if (index >= 0 && index < dictionary.size()) {
                    try {
                        Identifier identifier = Identifier.tryParse(dictionary.get(index));
                        if (identifier != null) {
                            Block block = Registries.BLOCK.get(identifier);
                            blocks.add(block);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            return blocks;

        } catch (Exception e) {
            System.err.println("Failed to decode compressed palette: " + e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 자동 디코딩 (일반/압축 자동 판별)
     */
    public static List<Block> decodeAuto(String code) {
        if (code == null || code.trim().isEmpty()) {
            return Collections.emptyList();
        }

        if (code.startsWith(PREFIX + "C:")) {
            return decodeCompressed(code);
        } else if (code.startsWith(PREFIX + ":")) {
            return decode(code);
        }

        return Collections.emptyList();
    }
}

