package dev.buildpali.core.logic.command.alias;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 커스텀 argument 타입 레지스트리.
 * 사용자가 정의한 argument 타입을 관리하고, alias에서 사용할 수 있게 함.
 *
 * 예시:
 * /bp args create myBlocks pattern         - 커스텀 arg 생성 (기본 타입: pattern)
 * /bp args values myBlocks stone dirt grass - 허용 값 설정
 * /bp alias add s "bp gen sphere {b:myBlocks} 10"
 * /s <TAB> → stone, dirt, grass 자동완성
 */
public class CustomArgRegistry {

    private static final Set<String> BUILT_IN_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "int", "integer", "i",
        "double", "float", "d", "f",
        "bool", "boolean", "b",
        "pattern", "block", "p",
        "player", "pl",
        "word", "w",
        "string", "str", "s"
    )));

    /**
     * 커스텀 arg 정보
     */
    public static class CustomArg {
        public final String name;
        public final String baseType;      // 기본 타입 (int, double, pattern 등)
        public final List<String> allowedValues;  // 허용 값 목록 (null이면 제한 없음)
        public final String defaultValue;  // 기본값 (null이면 필수)
        public final String description;   // 설명
        public final String ownerId;       // 소유자 (null이면 global)

        public CustomArg(String name, String baseType, String ownerId) {
            this.name = name;
            this.baseType = baseType;
            this.allowedValues = new ArrayList<>();
            this.defaultValue = null;
            this.description = null;
            this.ownerId = ownerId;
        }

        public CustomArg(String name, String baseType, List<String> allowedValues,
                        String defaultValue, String description, String ownerId) {
            this.name = name;
            this.baseType = baseType;
            this.allowedValues = allowedValues != null ? new ArrayList<>(allowedValues) : new ArrayList<>();
            this.defaultValue = defaultValue;
            this.description = description;
            this.ownerId = ownerId;
        }

        public boolean hasAllowedValues() {
            return allowedValues != null && !allowedValues.isEmpty();
        }

        public boolean isValueAllowed(String value) {
            if (!hasAllowedValues()) return true;
            return allowedValues.contains(value);
        }

        public CustomArg withValues(List<String> values) {
            return new CustomArg(name, baseType, values, defaultValue, description, ownerId);
        }

        public CustomArg withDefault(String defaultVal) {
            return new CustomArg(name, baseType, allowedValues, defaultVal, description, ownerId);
        }

        public CustomArg withDescription(String desc) {
            return new CustomArg(name, baseType, allowedValues, defaultValue, desc, ownerId);
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder(name + ":" + baseType);
            if (hasAllowedValues()) {
                sb.append(" [").append(String.join(", ", allowedValues)).append("]");
            }
            if (defaultValue != null) {
                sb.append(" = ").append(defaultValue);
            }
            return sb.toString();
        }
    }

    // argName -> CustomArg (global args)
    private final Map<String, CustomArg> globalArgs = new ConcurrentHashMap<>();
    // ownerId -> (argName -> CustomArg) (player-specific args)
    private final Map<String, Map<String, CustomArg>> playerArgs = new ConcurrentHashMap<>();

    /**
     * 커스텀 arg 생성
     */
    public boolean createArg(String ownerId, String argName, String baseType) {
        argName = normalize(argName);

        Map<String, CustomArg> targetMap = getArgMap(ownerId, true);
        if (targetMap.containsKey(argName)) return false;
        targetMap.put(argName, new CustomArg(argName, baseType, ownerId));
        return true;
    }

    /**
     * 커스텀 arg에 허용 값 설정
     */
    public boolean setAllowedValues(String ownerId, String argName, List<String> values) {
        CustomArg arg = getArg(ownerId, argName);
        if (arg == null) return false;

        CustomArg updated = arg.withValues(values);
        putArg(ownerId, argName, updated);
        return true;
    }

    /**
     * 커스텀 arg에 값 추가
     */
    public boolean addAllowedValue(String ownerId, String argName, String value) {
        CustomArg arg = getArg(ownerId, argName);
        if (arg == null) return false;

        List<String> values = new ArrayList<>(arg.allowedValues);
        if (!values.contains(value)) {
            values.add(value);
        }
        CustomArg updated = arg.withValues(values);
        putArg(ownerId, argName, updated);
        return true;
    }

    /**
     * 커스텀 arg에서 값 제거
     */
    public boolean removeAllowedValue(String ownerId, String argName, String value) {
        CustomArg arg = getArg(ownerId, argName);
        if (arg == null) return false;

        List<String> values = new ArrayList<>(arg.allowedValues);
        if (values.remove(value)) {
            CustomArg updated = arg.withValues(values);
            putArg(ownerId, argName, updated);
            return true;
        }
        return false;
    }

    /**
     * 커스텀 arg 기본값 설정
     */
    public boolean setDefault(String ownerId, String argName, String defaultValue) {
        CustomArg arg = getArg(ownerId, argName);
        if (arg == null) return false;

        CustomArg updated = arg.withDefault(defaultValue);
        putArg(ownerId, argName, updated);
        return true;
    }

    /**
     * 커스텀 arg 삭제
     */
    public boolean removeArg(String ownerId, String argName) {
        argName = normalize(argName);

        Map<String, CustomArg> targetMap = getArgMap(ownerId, false);
        if (targetMap == null) return false;

        boolean removed = targetMap.remove(argName) != null;
        if (removed && ownerId != null && targetMap.isEmpty()) {
            playerArgs.remove(ownerId);
        }
        return removed;
    }

    /**
     * 커스텀 arg 가져오기 (player -> global 순서로 검색)
     */
    public CustomArg getArg(String ownerId, String argName) {
        argName = normalize(argName);

        // 1. Player-specific arg
        CustomArg playerArg = getPlayerArg(ownerId, argName);
        if (playerArg != null) {
            return playerArg;
        }

        // 2. Global arg
        return globalArgs.get(argName);
    }

    /**
     * 커스텀 arg 존재 여부
     */
    public boolean hasArg(String ownerId, String argName) {
        return getArg(ownerId, argName) != null;
    }

    /**
     * 커스텀 arg인지 확인 (built-in 타입이 아닌지)
     */
    public boolean isCustomArg(String typeName) {
        if (typeName == null) return false;
        String lower = normalize(typeName);
        if (BUILT_IN_TYPES.contains(lower)) {
            return false;
        }
        // Check if it's a registered custom arg
        return globalArgs.containsKey(lower) ||
               playerArgs.values().stream().anyMatch(m -> m.containsKey(lower));
    }

    /**
     * 모든 커스텀 arg 목록 (player + global)
     */
    public List<CustomArg> getAllArgs(String ownerId) {
        List<CustomArg> result = new ArrayList<>();

        // Global args
        result.addAll(globalArgs.values());

        // Player args
        Map<String, CustomArg> playerMap = getArgMap(ownerId, false);
        if (playerMap != null) {
            result.addAll(playerMap.values());
        }

        return result;
    }

    /**
     * 자동완성 값 목록 가져오기
     */
    public List<String> getSuggestions(String ownerId, String argName) {
        CustomArg arg = getArg(ownerId, argName);
        if (arg == null) return Collections.emptyList();

        if (arg.hasAllowedValues()) {
            return new ArrayList<>(arg.allowedValues);
        }

        // 허용 값이 없으면 기본 타입에 따라 처리 (null 반환 -> 기본 자동완성 사용)
        return Collections.emptyList();
    }

    /**
     * 값 검증
     */
    public boolean validateValue(String ownerId, String argName, String value) {
        CustomArg arg = getArg(ownerId, argName);
        if (arg == null) return true; // 알 수 없는 arg는 통과

        return arg.isValueAllowed(value);
    }

    private void putArg(String ownerId, String argName, CustomArg arg) {
        argName = normalize(argName);
        Map<String, CustomArg> targetMap = (ownerId == null || arg.ownerId == null)
            ? globalArgs
            : getOrCreatePlayerMap(ownerId);
        targetMap.put(argName, arg);
    }

    private String normalize(String argName) {
        return argName == null ? null : argName.toLowerCase(java.util.Locale.ROOT);
    }

    private Map<String, CustomArg> getOrCreatePlayerMap(String ownerId) {
        return playerArgs.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>());
    }

    private Map<String, CustomArg> getArgMap(String ownerId, boolean createIfMissing) {
        if (ownerId == null) {
            return globalArgs;
        }
        return createIfMissing ? getOrCreatePlayerMap(ownerId) : playerArgs.get(ownerId);
    }

    private CustomArg getPlayerArg(String ownerId, String argName) {
        if (ownerId == null) return null;
        Map<String, CustomArg> playerMap = playerArgs.get(ownerId);
        return playerMap != null ? playerMap.get(argName) : null;
    }

    /**
     * 전체 초기화
     */
    public void clear() {
        globalArgs.clear();
        playerArgs.clear();
    }

    /**
     * 직렬화용 데이터 반환
     */
    public Map<String, Object> toSerializable() {
        Map<String, Object> data = new HashMap<>();

        // Global args
        Map<String, Map<String, Object>> globalData = new HashMap<>();
        for (Map.Entry<String, CustomArg> e : globalArgs.entrySet()) {
            globalData.put(e.getKey(), argToMap(e.getValue()));
        }
        data.put("global", globalData);

        // Player args
        Map<String, Map<String, Map<String, Object>>> playerData = new HashMap<>();
        for (Map.Entry<String, Map<String, CustomArg>> pe : playerArgs.entrySet()) {
            Map<String, Map<String, Object>> playerArgData = new HashMap<>();
            for (Map.Entry<String, CustomArg> ae : pe.getValue().entrySet()) {
                playerArgData.put(ae.getKey(), argToMap(ae.getValue()));
            }
            playerData.put(pe.getKey(), playerArgData);
        }
        data.put("players", playerData);

        return data;
    }

    private Map<String, Object> argToMap(CustomArg arg) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", arg.name);
        map.put("baseType", arg.baseType);
        if (arg.hasAllowedValues()) {
            map.put("allowedValues", arg.allowedValues);
        }
        if (arg.defaultValue != null) {
            map.put("defaultValue", arg.defaultValue);
        }
        if (arg.description != null) {
            map.put("description", arg.description);
        }
        return map;
    }

    /**
     * 역직렬화
     */
    @SuppressWarnings("unchecked")
    public void fromSerializable(Map<String, Object> data) {
        clear();

        // Global args
        Map<String, Map<String, Object>> globalData = (Map<String, Map<String, Object>>) data.get("global");
        if (globalData != null) {
            for (Map.Entry<String, Map<String, Object>> e : globalData.entrySet()) {
                CustomArg arg = mapToArg(e.getValue(), null);
                if (arg != null) globalArgs.put(e.getKey(), arg);
            }
        }

        // Player args
        Map<String, Map<String, Map<String, Object>>> playerData =
            (Map<String, Map<String, Map<String, Object>>>) data.get("players");
        if (playerData != null) {
            for (Map.Entry<String, Map<String, Map<String, Object>>> pe : playerData.entrySet()) {
                String ownerId = pe.getKey();
                Map<String, CustomArg> playerMap = playerArgs.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>());
                for (Map.Entry<String, Map<String, Object>> ae : pe.getValue().entrySet()) {
                    CustomArg arg = mapToArg(ae.getValue(), ownerId);
                    if (arg != null) playerMap.put(ae.getKey(), arg);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private CustomArg mapToArg(Map<String, Object> map, String ownerId) {
        String name = (String) map.get("name");
        String baseType = (String) map.get("baseType");
        if (name == null || baseType == null) return null;

        List<String> allowedValues = (List<String>) map.get("allowedValues");
        String defaultValue = (String) map.get("defaultValue");
        String description = (String) map.get("description");

        return new CustomArg(name, baseType, allowedValues, defaultValue, description, ownerId);
    }
}




