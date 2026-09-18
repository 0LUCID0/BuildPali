package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import com.google.gson.Gson;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 문자열 기반 팔레트 공유 코덱 (PaletteShareCodec).
 *
 * 기능:
 * - 폴더나 핫바 블록 배열을 Base64 JSON 코드로 변환 및 공유
 * - 일반형(BPPAL:...) 및 압축 딕셔너리형(BPPALC:...) 양방향 지원
 * - Gson 기반 견고한 직렬화/역직렬화 및 SLF4J 로깅
 */
public class PaletteShareCodec {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-palette-codec");
    private static final Gson GSON = new Gson();
    private static final String CODEC_VERSION = "v1";
    private static final String PREFIX = "BPPAL"; // BuildPali Palette

    private static class PalettePayload {
        String version;
        List<String> blocks;
    }

    private static class CompressedPalettePayload {
        String v;
        List<String> d;
        List<Integer> i;
    }

    /**
     * 블록 리스트를 공유 코드로 인코딩
     */
    public static String encode(List<Block> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return "";
        }

        try {
            PalettePayload payload = new PalettePayload();
            payload.version = CODEC_VERSION;
            payload.blocks = new ArrayList<>();
            for (Block block : blocks) {
                if (block != null) {
                    payload.blocks.add(Registries.BLOCK.getId(block).toString());
                }
            }

            String json = GSON.toJson(payload);
            String base64 = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
            return PREFIX + ":" + base64;
        } catch (Exception e) {
            LOGGER.error("Failed to encode palette", e);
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
            if (!code.startsWith(PREFIX + ":")) {
                return Collections.emptyList();
            }

            String base64 = code.substring((PREFIX + ":").length());
            byte[] decoded = Base64.getDecoder().decode(base64);
            String json = new String(decoded, StandardCharsets.UTF_8);

            PalettePayload payload = GSON.fromJson(json, PalettePayload.class);
            if (payload == null || payload.blocks == null) {
                return Collections.emptyList();
            }

            List<Block> blocks = new ArrayList<>();
            for (String blockId : payload.blocks) {
                if (blockId != null && !blockId.isBlank()) {
                    try {
                        Identifier identifier = Identifier.tryParse(blockId.trim());
                        if (identifier != null) {
                            Block block = Registries.BLOCK.get(identifier);
                            if (block != null) {
                                blocks.add(block);
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }

            return blocks;
        } catch (Exception e) {
            LOGGER.error("Failed to decode palette", e);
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
            if (item != null && !item.isEmpty()) {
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
     * 공유 코드 유효성 검사 (일반 및 압축 코드 모두 지원)
     */
    public static boolean isValidCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return false;
        }

        if (!code.startsWith(PREFIX + ":") && !code.startsWith(PREFIX + "C:")) {
            return false;
        }

        try {
            int prefixLen = code.startsWith(PREFIX + "C:") ? (PREFIX + "C:").length() : (PREFIX + ":").length();
            String base64 = code.substring(prefixLen);
            Base64.getDecoder().decode(base64);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 압축된 코드 생성 (긴 팔레트용 딕셔너리 기반 인덱싱)
     */
    public static String encodeCompressed(List<Block> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return "";
        }

        try {
            Map<String, Integer> blockIndex = new LinkedHashMap<>();
            List<Integer> indices = new ArrayList<>();

            for (Block block : blocks) {
                if (block != null) {
                    String id = Registries.BLOCK.getId(block).toString();
                    Integer idx = blockIndex.computeIfAbsent(id, k -> blockIndex.size());
                    indices.add(idx);
                }
            }

            CompressedPalettePayload payload = new CompressedPalettePayload();
            payload.v = CODEC_VERSION;
            payload.d = new ArrayList<>(blockIndex.keySet());
            payload.i = indices;

            String json = GSON.toJson(payload);
            String base64 = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
            return PREFIX + "C:" + base64; // C = Compressed
        } catch (Exception e) {
            LOGGER.error("Failed to encode compressed palette", e);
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
            String json = new String(decoded, StandardCharsets.UTF_8);

            CompressedPalettePayload payload = GSON.fromJson(json, CompressedPalettePayload.class);
            if (payload == null || payload.d == null || payload.i == null) {
                return Collections.emptyList();
            }

            List<Block> blocks = new ArrayList<>();
            for (int index : payload.i) {
                if (index >= 0 && index < payload.d.size()) {
                    try {
                        Identifier identifier = Identifier.tryParse(payload.d.get(index));
                        if (identifier != null) {
                            Block block = Registries.BLOCK.get(identifier);
                            if (block != null) {
                                blocks.add(block);
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }

            return blocks;
        } catch (Exception e) {
            LOGGER.error("Failed to decode compressed palette", e);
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
