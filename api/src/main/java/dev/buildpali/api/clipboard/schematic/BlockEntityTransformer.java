package dev.buildpali.api.clipboard.schematic;

import dev.buildpali.api.nbt.NbtCompat;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rotates block-entity data with its blocks so a turned clipboard keeps chests, signs and banners pointing the right way.
 *
 * <p>Handles block-entity NBT and JSON metadata during Y-axis rotations (coordinates, facing/rotation properties,
 * container slots, and embedded sign JSON components).
 *
 * <p>Parts: NBT stream read/write entry points · JSON and raw-object rotation entry points · per-entity rotation
 * (coordinates, facing, container slots, sign JSON) · rotation math helpers · small built-in JSON codec
 */
public final class BlockEntityTransformer {

    private static final List<String> CARDINAL_ORDER = Arrays.asList("north", "east", "south", "west");
    private static final Pattern ROTATION_FIELD_PATTERN = Pattern.compile("(\\\"|\\b)(Rotation|rotation)(\\\"|\\b)\\s*:\\s*(-?[0-9]{1,3})");
    private static final Pattern JSON_X_PATTERN = Pattern.compile("\"x\"\\s*:\\s*([-+]?[0-9]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern JSON_Y_PATTERN = Pattern.compile("\"y\"\\s*:\\s*([-+]?[0-9]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern JSON_Z_PATTERN = Pattern.compile("\"z\"\\s*:\\s*([-+]?[0-9]+)", Pattern.CASE_INSENSITIVE);

    private BlockEntityTransformer() {}

    private static final class RotationContext {
        final int angle;
        final int steps;
        final int originX;
        final int originZ;
        final int width;
        final int length;
        final boolean hasBounds;

        RotationContext(int angle, int originX, int originY, int originZ, int width, int length) {
            this.angle = normalizeAngle(angle);
            this.steps = (this.angle / 90) % 4;
            this.originX = originX;
            this.originZ = originZ;
            this.width = width;
            this.length = length;
            this.hasBounds = width > 0 && length > 0;
        }
    }

    private static int normalizeAngle(int angle) {
        return ((angle % 360) + 360) % 360;
    }

    public static Object readBlockEntitiesFromNbtStream(DataInputStream dis) throws IOException {
        return NbtCompat.readNbtList(dis);
    }

    public static Object rotateBlockEntitiesFromNbtStream(
            DataInputStream dis, int angle, int originX, int originY, int originZ, int width, int length) throws IOException {
        Object raw = readBlockEntitiesFromNbtStream(dis);
        return rotateBlockEntitiesRaw(raw, angle, originX, originY, originZ, width, length);
    }

    public static byte[] writeBlockEntitiesListToNbtBytes(List<?> list, String name) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        writeBlockEntitiesListToNbtStream(dos, list, name);
        dos.flush();
        return baos.toByteArray();
    }

    public static void writeBlockEntitiesListToNbtStream(DataOutputStream dos, List<?> list, String name) throws IOException {
        NbtCompat.writeList(dos, name, list);
    }

    public static String rotateBlockEntitiesJson(String json, int angle) {
        return rotateBlockEntitiesJson(json, angle, 0, 0, 0, -1, -1);
    }

    public static String rotateBlockEntitiesJson(String json, int angle, int ox, int oy, int oz) {
        return rotateBlockEntitiesJson(json, angle, ox, oy, oz, -1, -1);
    }

    public static String rotateBlockEntitiesJson(String json, int angle, int ox, int oy, int oz, int width, int length) {
        if (json == null || json.isEmpty()) {
            return json;
        }
        RotationContext ctx = new RotationContext(angle, ox, oy, oz, width, length);
        if (ctx.steps == 0) {
            return json;
        }

        try {
            Object parsed = JsonCodec.parse(json);
            if (parsed instanceof List<?> || parsed instanceof Map<?, ?>) {
                Object rotated = rotateBlockEntitiesRaw(parsed, angle, ox, oy, oz, width, length);
                return JsonCodec.toJson(rotated);
            }
        } catch (RuntimeException ignored) {
            // Fall back to best-effort regex replacement on non-standard JSON text
        }

        String out = replaceFacingJson(json, ctx.angle);
        out = replaceNumericRotation(out, ctx.angle);
        out = rotateJsonEmbeddedCoords(out, ctx);
        return out;
    }

    public static Object rotateBlockEntitiesRaw(Object raw, int angle, int originX, int originY, int originZ) {
        return rotateBlockEntitiesRaw(raw, angle, originX, originY, originZ, -1, -1);
    }

    @SuppressWarnings("unchecked")
    public static Object rotateBlockEntitiesRaw(Object raw, int angle, int originX, int originY, int originZ, int width, int length) {
        if (raw == null) {
            return null;
        }
        RotationContext ctx = new RotationContext(angle, originX, originY, originZ, width, length);
        if (ctx.steps == 0) {
            return raw;
        }
        if (raw instanceof List<?>) {
            List<Object> copy = deepCloneList((List<Object>) raw);
            for (Object entry : copy) {
                rotateEntityObject(entry, ctx);
            }
            return copy;
        }
        if (raw instanceof Map<?, ?>) {
            Map<String, Object> copy = deepCloneMap((Map<String, Object>) raw);
            rotateEntityObject(copy, ctx);
            return copy;
        }
        return raw;
    }

    private static List<Object> deepCloneList(List<Object> src) {
        List<Object> out = new ArrayList<>(src.size());
        for (Object item : src) {
            out.add(deepCloneValue(item));
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepCloneMap(Map<String, Object> src) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : src.entrySet()) {
            copy.put(entry.getKey(), deepCloneValue(entry.getValue()));
        }
        return copy;
    }

    @SuppressWarnings("unchecked")
    private static Object deepCloneValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof List<?>) {
            return deepCloneList((List<Object>) value);
        }
        if (value instanceof Map<?, ?>) {
            return deepCloneMap((Map<String, Object>) value);
        }
        if (value instanceof int[]) {
            int[] arr = (int[]) value;
            return Arrays.copyOf(arr, arr.length);
        }
        if (value instanceof long[]) {
            long[] arr = (long[]) value;
            return Arrays.copyOf(arr, arr.length);
        }
        if (value instanceof byte[]) {
            byte[] arr = (byte[]) value;
            return Arrays.copyOf(arr, arr.length);
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private static void rotateEntityObject(Object obj, RotationContext ctx) {
        if (!(obj instanceof Map<?, ?>)) {
            return;
        }
        Map<String, Object> map = (Map<String, Object>) obj;
        String id = map.get("id") instanceof String ? (String) map.get("id") : null;

        for (String key : new ArrayList<>(map.keySet())) {
            Object val = map.get(key);
            String lowerKey = key.toLowerCase(Locale.ROOT);

            if ("Items".equals(key) && val instanceof List<?> && id != null) {
                remapContainerSlots(id, (List<Object>) val, ctx);
                continue;
            }

            if (val instanceof String) {
                String str = (String) val;
                String updated = transformStringValue(lowerKey, str, ctx);
                if (!updated.equals(str)) {
                    map.put(key, updated);
                }
            } else if (val instanceof Number) {
                if ("rotation".equals(lowerKey)) {
                    Number num = (Number) val;
                    int next = (((num.intValue() + ctx.steps * 4) % 16) + 16) % 16;
                    map.put(key, preserveNumberType(num, next));
                } else if ("rot".equals(lowerKey)) {
                    Number num = (Number) val;
                    int next = (((num.intValue() + ctx.steps) % 16) + 16) % 16;
                    map.put(key, preserveNumberType(num, next));
                }
            } else if (val instanceof int[]) {
                int[] arr = (int[]) val;
                if (arr.length >= 3 && ("pos".equals(lowerKey)
                        || lowerKey.contains("blockpos")
                        || lowerKey.contains("posarr")
                        || lowerKey.contains("coords"))) {
                    int[] rotated = rotateXZ(arr[0], arr[2], ctx);
                    map.put(key, new int[]{rotated[0], arr[1], rotated[1]});
                }
            } else if (val instanceof long[]) {
                long[] arr = (long[]) val;
                if (arr.length >= 3 && ("pos".equals(lowerKey)
                        || lowerKey.contains("blockpos")
                        || lowerKey.contains("coords"))) {
                    int[] rotated = rotateXZ((int) arr[0], (int) arr[2], ctx);
                    map.put(key, new long[]{rotated[0], arr[1], rotated[1]});
                }
            } else if (val instanceof List<?>) {
                for (Object item : (List<Object>) val) {
                    rotateEntityObject(item, ctx);
                }
            } else if (val instanceof Map<?, ?>) {
                rotateEntityObject(val, ctx);
            }
        }

        rotateNumericCoordPair(map, "x", "z", "y", ctx);
        rotateNumericCoordPair(map, "posX", "posZ", "posY", ctx);
        rotateNumericCoordPair(map, "px", "pz", "py", ctx);
    }

    @SuppressWarnings("unchecked")
    private static void remapContainerSlots(String id, List<Object> items, RotationContext ctx) {
        if (ctx.angle != 180) {
            return;
        }
        String lowerId = id.toLowerCase(Locale.ROOT);
        if (!lowerId.contains("chest") && !lowerId.contains("shulker")
                && !lowerId.contains("barrel") && !lowerId.contains("container")) {
            return;
        }

        int maxSlot = -1;
        for (Object itemObj : items) {
            if (!(itemObj instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> item = (Map<String, Object>) itemObj;
            Object slotObj = item.get("Slot");
            if (slotObj instanceof Number) {
                int s = ((Number) slotObj).intValue();
                if (s > maxSlot) {
                    maxSlot = s;
                }
            }
        }

        int observedSize = Math.max(0, maxSlot + 1);
        int containerSize;
        if (lowerId.contains("chest")) {
            containerSize = (observedSize > 27 && observedSize <= 54) ? 54 : 27;
        } else if (lowerId.contains("shulker") || lowerId.contains("barrel")) {
            containerSize = 27;
        } else {
            containerSize = Math.max(27, observedSize);
        }

        for (Object itemObj : items) {
            if (!(itemObj instanceof Map<?, ?>)) {
                continue;
            }
            Map<String, Object> item = (Map<String, Object>) itemObj;
            Object slotObj = item.get("Slot");
            if (slotObj instanceof Number) {
                Number num = (Number) slotObj;
                int mapped = Math.max(0, containerSize - 1 - num.intValue());
                item.put("Slot", preserveNumberType(num, mapped));
            }
        }
    }

    private static String transformStringValue(String lowerKey, String str, RotationContext ctx) {
        String updated = str;
        if (lowerKey.startsWith("text") || lowerKey.contains("line") || lowerKey.contains("message")) {
            String rotatedComponent = tryRotateJsonComponent(str, ctx);
            if (rotatedComponent != null) {
                updated = rotatedComponent;
            }
        } else if (str.trim().startsWith("{")) {
            String rotatedComponent = tryRotateJsonComponent(str, ctx);
            if (rotatedComponent != null) {
                updated = rotatedComponent;
            }
        } else if (str.contains("\"x\"") && (str.contains("\"z\"") || str.contains("\"y\""))) {
            updated = rotateJsonEmbeddedCoords(str, ctx);
        }
        return rotateFacingStringIfAny(updated, ctx.steps);
    }

    private static boolean rotateNumericCoordPair(
            Map<String, Object> map, String xKey, String zKey, String yFallbackKey, RotationContext ctx) {
        Object vx = map.get(xKey);
        if (!(vx instanceof Number)) {
            return false;
        }
        Object vz = map.get(zKey);
        if (vz instanceof Number) {
            int[] rotated = rotateXZ(((Number) vx).intValue(), ((Number) vz).intValue(), ctx);
            map.put(xKey, preserveNumberType((Number) vx, rotated[0]));
            map.put(zKey, preserveNumberType((Number) vz, rotated[1]));
            return true;
        }
        Object vy = map.get(yFallbackKey);
        if (vy instanceof Number && !"x".equals(xKey)) {
            int[] rotated = rotateXZ(((Number) vx).intValue(), ((Number) vy).intValue(), ctx);
            map.put(xKey, preserveNumberType((Number) vx, rotated[0]));
            map.put(yFallbackKey, preserveNumberType((Number) vy, rotated[1]));
            return true;
        }
        return false;
    }

    private static Number preserveNumberType(Number original, int value) {
        if (original instanceof Byte) {
            return (byte) value;
        }
        if (original instanceof Short) {
            return (short) value;
        }
        if (original instanceof Long) {
            return (long) value;
        }
        if (original instanceof Double) {
            return (double) value;
        }
        if (original instanceof Float) {
            return (float) value;
        }
        return value;
    }

    private static String rotateFacingStringIfAny(String str, int steps) {
        if (str == null) {
            return null;
        }
        String lower = str.toLowerCase(Locale.ROOT);
        int idx = CARDINAL_ORDER.indexOf(lower);
        if (idx < 0) {
            return str;
        }
        return CARDINAL_ORDER.get((idx + steps) % 4);
    }

    private static int[] rotateXZ(int x, int z, RotationContext ctx) {
        if (ctx.hasBounds) {
            int[] local = rotateWithinBounds(x - ctx.originX, z - ctx.originZ, ctx.width, ctx.length, ctx.angle);
            return new int[]{ctx.originX + local[0], ctx.originZ + local[1]};
        }
        switch (ctx.angle) {
            case 90:
                return new int[]{ctx.originX - (z - ctx.originZ), ctx.originZ + (x - ctx.originX)};
            case 180:
                return new int[]{ctx.originX - (x - ctx.originX), ctx.originZ - (z - ctx.originZ)};
            case 270:
                return new int[]{ctx.originX + (z - ctx.originZ), ctx.originZ - (x - ctx.originX)};
            default:
                return new int[]{x, z};
        }
    }

    private static int[] rotateWithinBounds(int x, int z, int width, int length, int angle) {
        switch (angle) {
            case 90:
                return new int[]{length - 1 - z, x};
            case 180:
                return new int[]{width - 1 - x, length - 1 - z};
            case 270:
                return new int[]{z, width - 1 - x};
            default:
                return new int[]{x, z};
        }
    }

    private static String replaceFacingJson(String json, int angle) {
        int steps = (angle / 90) % 4;
        if (steps == 0) {
            return json;
        }
        Matcher matcher = Pattern.compile("(?i)\\b(north|east|south|west)\\b").matcher(json);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String matched = matcher.group(1).toLowerCase(Locale.ROOT);
            int idx = CARDINAL_ORDER.indexOf(matched);
            String replacement = idx >= 0 ? CARDINAL_ORDER.get((idx + steps) % 4) : matched;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String replaceNumericRotation(String json, int angle) {
        int steps = (angle / 90) % 4;
        if (steps == 0) {
            return json;
        }
        int addUnits = steps * 4;
        Matcher matcher = ROTATION_FIELD_PATTERN.matcher(json);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            int val = 0;
            try {
                val = Integer.parseInt(matcher.group(4));
            } catch (NumberFormatException ignored) {
                val = 0;
            }
            int newVal = (((val + addUnits) % 16) + 16) % 16;
            String replacement = matcher.group(1) + matcher.group(2) + matcher.group(3) + ":" + newVal;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String rotateJsonEmbeddedCoords(String json, RotationContext ctx) {
        if (json == null) {
            return null;
        }
        try {
            Matcher mx = JSON_X_PATTERN.matcher(json);
            Matcher mz = JSON_Z_PATTERN.matcher(json);
            if (mx.find() && mz.find()) {
                int x = Integer.parseInt(mx.group(1));
                int z = Integer.parseInt(mz.group(1));
                int[] r = rotateXZ(x, z, ctx);
                String out = JSON_X_PATTERN.matcher(json).replaceFirst("\"x\":" + r[0]);
                return JSON_Z_PATTERN.matcher(out).replaceFirst("\"z\":" + r[1]);
            }

            Matcher my = JSON_Y_PATTERN.matcher(json);
            mx = JSON_X_PATTERN.matcher(json);
            if (mx.find() && my.find()) {
                int x = Integer.parseInt(mx.group(1));
                int y = Integer.parseInt(my.group(1));
                int[] r = rotateXZ(x, y, ctx);
                String out = JSON_X_PATTERN.matcher(json).replaceFirst("\"x\":" + r[0]);
                return JSON_Y_PATTERN.matcher(out).replaceFirst("\"y\":" + r[1]);
            }
        } catch (RuntimeException ignored) {
            // Return input unchanged on malformed numeric fields
        }
        return json;
    }

    @SuppressWarnings("unchecked")
    private static String tryRotateJsonComponent(String s, RotationContext ctx) {
        if (s == null) {
            return null;
        }
        String trimmed = s.trim();
        if (!trimmed.startsWith("{")) {
            return null;
        }
        try {
            Object parsed = JsonCodec.parse(trimmed);
            if (!(parsed instanceof Map<?, ?>)) {
                return null;
            }
            Map<String, Object> m = (Map<String, Object>) parsed;
            boolean changed = rotateComponentMapCoords(m, ctx);
            if (!changed) {
                return null;
            }
            return JsonCodec.toJson(m);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean rotateComponentMapCoords(Map<String, Object> map, RotationContext ctx) {
        boolean changed = false;
        Object vx = map.get("x");
        Object vz = map.get("z");
        Object vy = map.get("y");
        if (vx instanceof Number && vz instanceof Number) {
            int[] r = rotateXZ(((Number) vx).intValue(), ((Number) vz).intValue(), ctx);
            map.put("x", r[0]);
            map.put("z", r[1]);
            changed = true;
        } else if (vx instanceof Number && vy instanceof Number) {
            int[] r = rotateXZ(((Number) vx).intValue(), ((Number) vy).intValue(), ctx);
            map.put("x", r[0]);
            map.put("y", r[1]);
            changed = true;
        }

        Object extraObj = map.get("extra");
        if (extraObj instanceof List<?>) {
            for (Object item : (List<Object>) extraObj) {
                if (item instanceof Map<?, ?> && rotateComponentMapCoords((Map<String, Object>) item, ctx)) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    /**
     * Dependency-free JSON parser/serializer so :api stays self-contained on Java 8.
     */
    private static final class JsonCodec {
        private final String src;
        private int pos;

        private JsonCodec(String src) {
            this.src = src;
        }

        static Object parse(String json) {
            JsonCodec parser = new JsonCodec(json);
            Object val = parser.readValue();
            parser.skipWhitespace();
            if (parser.pos != parser.src.length()) {
                throw new IllegalArgumentException("Trailing JSON content at index " + parser.pos);
            }
            return val;
        }

        private void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        private Object readValue() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char c = src.charAt(pos);
            switch (c) {
                case '{':
                    return readObject();
                case '[':
                    return readArray();
                case '"':
                    return readString();
                case 't':
                    expectLiteral("true");
                    return Boolean.TRUE;
                case 'f':
                    expectLiteral("false");
                    return Boolean.FALSE;
                case 'n':
                    expectLiteral("null");
                    return null;
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return readNumber();
                    }
                    throw new IllegalArgumentException("Unexpected char '" + c + "' at index " + pos);
            }
        }

        private void expectLiteral(String literal) {
            if (!src.startsWith(literal, pos)) {
                throw new IllegalArgumentException("Expected " + literal + " at index " + pos);
            }
            pos += literal.length();
        }

        private Map<String, Object> readObject() {
            pos++; // consume '{'
            Map<String, Object> map = new LinkedHashMap<>();
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (pos >= src.length() || src.charAt(pos) != '"') {
                    throw new IllegalArgumentException("Expected object key at index " + pos);
                }
                String key = readString();
                skipWhitespace();
                if (pos >= src.length() || src.charAt(pos) != ':') {
                    throw new IllegalArgumentException("Expected ':' at index " + pos);
                }
                pos++;
                Object val = readValue();
                map.put(key, val);
                skipWhitespace();
                if (pos >= src.length()) {
                    throw new IllegalArgumentException("Unterminated object");
                }
                char sep = src.charAt(pos++);
                if (sep == '}') {
                    return map;
                }
                if (sep != ',') {
                    throw new IllegalArgumentException("Expected ',' or '}' at index " + (pos - 1));
                }
            }
        }

        private List<Object> readArray() {
            pos++; // consume '['
            List<Object> list = new ArrayList<>();
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (true) {
                list.add(readValue());
                skipWhitespace();
                if (pos >= src.length()) {
                    throw new IllegalArgumentException("Unterminated array");
                }
                char sep = src.charAt(pos++);
                if (sep == ']') {
                    return list;
                }
                if (sep != ',') {
                    throw new IllegalArgumentException("Expected ',' or ']' at index " + (pos - 1));
                }
            }
        }

        private String readString() {
            pos++; // consume opening '"'
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= src.length()) {
                        throw new IllegalArgumentException("Unterminated escape");
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"':
                        case '\\':
                        case '/':
                            sb.append(esc);
                            break;
                        case 'b':
                            sb.append('\b');
                            break;
                        case 'f':
                            sb.append('\f');
                            break;
                        case 'n':
                            sb.append('\n');
                            break;
                        case 'r':
                            sb.append('\r');
                            break;
                        case 't':
                            sb.append('\t');
                            break;
                        case 'u':
                            if (pos + 4 > src.length()) {
                                throw new IllegalArgumentException("Invalid unicode escape");
                            }
                            int cp = Integer.parseInt(src.substring(pos, pos + 4), 16);
                            sb.append((char) cp);
                            pos += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid escape \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Number readNumber() {
            int start = pos;
            boolean isFloat = false;
            if (src.charAt(pos) == '-') {
                pos++;
            }
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
            if (pos < src.length() && src.charAt(pos) == '.') {
                isFloat = true;
                pos++;
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < src.length() && (src.charAt(pos) == 'e' || src.charAt(pos) == 'E')) {
                isFloat = true;
                pos++;
                if (pos < src.length() && (src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                    pos++;
                }
                while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                    pos++;
                }
            }
            String token = src.substring(start, pos);
            if (isFloat) {
                return Double.valueOf(token);
            }
            long lv = Long.parseLong(token);
            if (lv >= Integer.MIN_VALUE && lv <= Integer.MAX_VALUE) {
                return (int) lv;
            }
            return lv;
        }

        static String toJson(Object value) {
            StringBuilder sb = new StringBuilder();
            writeJson(value, sb);
            return sb.toString();
        }

        @SuppressWarnings("unchecked")
        private static void writeJson(Object value, StringBuilder sb) {
            if (value == null) {
                sb.append("null");
            } else if (value instanceof Boolean || value instanceof Number) {
                sb.append(value);
            } else if (value instanceof String) {
                appendEscaped((String) value, sb);
            } else if (value instanceof List<?>) {
                sb.append('[');
                List<Object> list = (List<Object>) value;
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) sb.append(',');
                    writeJson(list.get(i), sb);
                }
                sb.append(']');
            } else if (value instanceof Map<?, ?>) {
                sb.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet()) {
                    if (!first) sb.append(',');
                    first = false;
                    appendEscaped(String.valueOf(e.getKey()), sb);
                    sb.append(':');
                    writeJson(e.getValue(), sb);
                }
                sb.append('}');
            } else if (value instanceof int[]) {
                int[] arr = (int[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            } else if (value instanceof long[]) {
                long[] arr = (long[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            } else if (value instanceof byte[]) {
                byte[] arr = (byte[]) value;
                sb.append('[');
                for (int i = 0; i < arr.length; i++) {
                    if (i > 0) sb.append(',');
                    sb.append(arr[i]);
                }
                sb.append(']');
            } else {
                appendEscaped(String.valueOf(value), sb);
            }
        }

        private static void appendEscaped(String s, StringBuilder sb) {
            sb.append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"':
                        sb.append("\\\"");
                        break;
                    case '\\':
                        sb.append("\\\\");
                        break;
                    case '\b':
                        sb.append("\\b");
                        break;
                    case '\f':
                        sb.append("\\f");
                        break;
                    case '\n':
                        sb.append("\\n");
                        break;
                    case '\r':
                        sb.append("\\r");
                        break;
                    case '\t':
                        sb.append("\\t");
                        break;
                    default:
                        if (c < 0x20) {
                            sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                        break;
                }
            }
            sb.append('"');
        }
    }
}
