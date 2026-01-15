package dev.buildpali.core.logic.clipboard.schematic;

/**
 * Small utility to perform best-effort adjustments of block-entity JSON produced by
 * SchematicReader.NbtJsonSerializer when a clipboard/schematic is rotated or flipped.
 *
 * This is intentionally conservative: it performs string-based replacements for
 * common keys (facing/rotation) rather than attempting a full NBT->JSON->NBT roundtrip.
 */
public final class BlockEntityTransformer {

    private BlockEntityTransformer() {}

    private static final class RotationContext {
        final int angle;
        final int originX;
        final int originZ;
        final int width;
        final int length;
        final boolean hasBounds;
        final int rotatedOriginX;
        final int rotatedOriginZ;

        RotationContext(int angle, int originX, int originY, int originZ, int width, int length) {
            this.angle = ((angle % 360) + 360) % 360;
            this.originX = originX;
            this.originZ = originZ;
            this.width = width;
            this.length = length;
            this.hasBounds = width > 0 && length > 0;
            if (hasBounds) {
                int[] rotated = rotateWithinBounds(originX, originZ, width, length, this.angle);
                this.rotatedOriginX = rotated[0];
                this.rotatedOriginZ = rotated[1];
            } else {
                this.rotatedOriginX = originX;
                this.rotatedOriginZ = originZ;
            }
        }
    }

    public static String rotateBlockEntitiesJson(String json, int angle) {
        // default origin (0,0,0)
        return rotateBlockEntitiesJson(json, angle, 0, 0, 0);
    }

    /**
     * Rotate block-entity JSON text (metadata). Applies facing/rotation numeric updates and
     * best-effort embedded coordinate rotations for all occurrences. Origin coordinates
     * are used to interpret absolute positions.
     */
    public static String rotateBlockEntitiesJson(String json, int angle, int ox, int oy, int oz) {
        return rotateBlockEntitiesJson(json, angle, ox, oy, oz, -1, -1);
    }

    public static String rotateBlockEntitiesJson(String json, int angle, int ox, int oy, int oz, int width, int length) {
        if (json == null || json.isEmpty()) return json;
        RotationContext ctx = new RotationContext(angle, ox, oy, oz, width, length);
        if (ctx.angle == 0) return json;

        // Prefer a structural approach: parse JSON and apply the same rotateEntityObject used for raw objects
        try {
            com.google.gson.Gson gson = new com.google.gson.Gson();
            java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<java.util.List<java.util.Map<String,Object>>>(){}.getType();
            java.util.List<java.util.Map<String,Object>> list = gson.fromJson(json, listType);
            if (list != null) {
                // operate on a deep cloned list so we don't mutate caller's data
                java.util.List<Object> cloned = deepCloneList((java.util.List)list);
                for (Object o : cloned) rotateEntityObject(o, ctx);
                return gson.toJson(cloned);
            }
        } catch (Throwable ignored) {
            // fall back to conservative string replacements
        }

        // fall back: rotate textual facings and numeric rotation fields then embedded coords
        json = replaceFacingJson(json, ctx.angle);
        json = replaceNumericRotation(json, ctx.angle);
        String prev;
        do {
            prev = json;
            json = rotateJsonEmbeddedCoords(json, ctx);
        } while (!json.equals(prev));
        return json;
    }

    /**
     * Best-effort rotate raw block-entity object (List/Map structure parsed by NbtReader).
     * Returns the rotated object (may be the same instance mutated).
     */
    @SuppressWarnings("unchecked")
    public static Object rotateBlockEntitiesRaw(Object raw, int angle, int originX, int originY, int originZ) {
        return rotateBlockEntitiesRaw(raw, angle, originX, originY, originZ, -1, -1);
    }

    @SuppressWarnings("unchecked")
    public static Object rotateBlockEntitiesRaw(Object raw, int angle, int originX, int originY, int originZ, int width, int length) {
        if (raw == null) return null;
        RotationContext ctx = new RotationContext(angle, originX, originY, originZ, width, length);
        if (ctx.angle == 0) return raw;
        if (raw instanceof java.util.List) {
            // operate on a deep-cloned structure so caller's original is not mutated
            java.util.List<Object> copy = deepCloneList((java.util.List<Object>) raw);
            for (Object o : copy) rotateEntityObject(o, ctx);
            return copy;
        }
        return raw;
    }

    // Deep clone utilities for the simple NBT-like structures we use (List/Map/arrays/primitive wrappers)
    @SuppressWarnings("unchecked")
    private static java.util.List<Object> deepCloneList(java.util.List<Object> src) {
        java.util.List<Object> out = new java.util.ArrayList<>(src.size());
        for (Object o : src) out.add(deepCloneValue(o));
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Object deepCloneValue(Object o) {
        if (o == null) return null;
        if (o instanceof java.util.List) {
            return deepCloneList((java.util.List<Object>)o);
        }
        if (o instanceof java.util.Map) {
            java.util.Map<String,Object> m = (java.util.Map<String,Object>)o;
            java.util.Map<String,Object> nm = new java.util.HashMap<>();
            for (java.util.Map.Entry<String,Object> e : m.entrySet()) nm.put(e.getKey(), deepCloneValue(e.getValue()));
            return nm;
        }
        if (o instanceof int[]) {
            int[] a = (int[])o; return java.util.Arrays.copyOf(a, a.length);
        }
        if (o instanceof long[]) {
            long[] a = (long[])o; return java.util.Arrays.copyOf(a, a.length);
        }
        if (o instanceof byte[]) {
            byte[] a = (byte[])o; return java.util.Arrays.copyOf(a, a.length);
        }
        // immutable (String, Number, Boolean)
        return o;
    }

    private static void rotateEntityObject(Object o, RotationContext ctx) {
        if (!(o instanceof java.util.Map)) return;
        @SuppressWarnings("unchecked") java.util.Map<String,Object> map = (java.util.Map<String,Object>)o;
        // If this compound identifies the block entity type, we can apply specific rules
        String id = null;
        Object idObj = map.get("id");
        if (idObj instanceof String) id = (String)idObj;
        // rotate facing fields
        for (String key : new java.util.ArrayList<>(map.keySet())) {
            Object v = map.get(key);
            // Rotate common numeric coordinate fields for third-party entities (x,y,z, posX,posY,posZ, px/py/pz)
            if (v instanceof Number) {
                // no-op here; specific numeric keys handled below
            }
             // Container item slot remapping for 180-degree rotation
             if ("Items".equals(key) && v instanceof java.util.List && id != null) {
                try {
                    String lid = id.toLowerCase();
                    if (lid.contains("chest") || lid.contains("shulker") || lid.contains("barrel") || lid.contains("container")) {
                        if ((ctx.angle % 360 + 360) % 360 == 180) {
                            @SuppressWarnings("unchecked") java.util.List<Object> items = (java.util.List<Object>)v;
                            // Determine maximum slot index
                            int maxSlot = -1;
                            for (Object itObj : items) {
                                if (!(itObj instanceof java.util.Map)) continue;
                                @SuppressWarnings("unchecked") java.util.Map<String,Object> it = (java.util.Map<String,Object>)itObj;
                                Object slotObj = it.get("Slot");
                                int s = -1;
                                if (slotObj instanceof Number) s = ((Number)slotObj).intValue();
                                if (s > maxSlot) maxSlot = s;
                            }
                            int inferred = Math.max(0, maxSlot + 1);
                            int size;
                            if (lid.contains("chest")) {
                                // decide single vs double chest
                                if (inferred > 27 && inferred <= 54) size = 54;
                                else size = 27;
                            } else if (lid.contains("shulker") || lid.contains("barrel")) {
                                size = 27;
                            } else {
                                // fallback to observed size (at least one row of 27)
                                size = Math.max(27, inferred);
                            }
                            for (Object itObj : items) {
                                if (!(itObj instanceof java.util.Map)) continue;
                                @SuppressWarnings("unchecked") java.util.Map<String,Object> it = (java.util.Map<String,Object>)itObj;
                                Object slotObj = it.get("Slot");
                                if (slotObj instanceof Number) {
                                    int s = ((Number)slotObj).intValue();
                                    int ns = Math.max(0, size - 1 - s);
                                    // preserve numeric type
                                    if (slotObj instanceof Byte) it.put("Slot", (byte)ns);
                                    else it.put("Slot", ns);
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {}
                // continue to other handlers
            }
            if (v instanceof String) {
                String s = (String)v;
                String s2 = s;
                // If key looks like a sign text component field, try robust JSON parse/rotate
                if (key.toLowerCase().startsWith("text") || key.toLowerCase().contains("line") || key.toLowerCase().contains("message")) {
                    String tried = tryRotateJsonComponent(s, ctx);
                    if (tried != null) s2 = tried;
                } else if (s.trim().startsWith("{") || s.contains("\"x\"") || s.contains("\"y\"") || s.contains("\"z\"")) {
                    s2 = rotateJsonEmbeddedCoords(s, ctx);
                }
                String ns = rotateFacingStringIfAny(s2, ctx.angle);
                if (!ns.equals(s)) map.put(key, ns);
                else if (!s2.equals(s)) map.put(key, s2);
            } else if (v instanceof Number) {
                 // rotation numeric
                 if (key.equalsIgnoreCase("Rotation") || key.equalsIgnoreCase("rotation")) {
                     int val = ((Number)v).intValue();
                     int steps = (ctx.angle / 90) % 4; int add = steps*4; int nv = (val + add) % 16; map.put(key, nv);
                 }
                 // Also handle lectern or sign type rotation stored as 'rot' or similar
                 if ((key.equalsIgnoreCase("Rot") || key.equalsIgnoreCase("rot")) && v instanceof Number) {
                     int val = ((Number)v).intValue();
                     int steps = (ctx.angle / 90) % 4;
                     int nv = (val + steps) % 16; map.put(key, nv);
                 }
             } else if (v instanceof int[]) {
                // Pos or similar
                if (key.equalsIgnoreCase("Pos") || key.equalsIgnoreCase("pos")) {
                    int[] arr = (int[])v;
                    if (arr.length >= 3) {
                        int[] rotated = rotateXZ(arr[0], arr[2], ctx);
                        map.put(key, new int[] { rotated[0], arr[1], rotated[1] });
                    }
                }
                // also rotate int[] fields that look like positions (e.g., BlockPos)
                else if ((key.toLowerCase().contains("blockpos") || key.toLowerCase().contains("posarr") || key.toLowerCase().contains("coords")) && ((int[])v).length >= 3) {
                    int[] arr = (int[])v;
                    int[] rotated = rotateXZ(arr[0], arr[2], ctx);
                    map.put(key, new int[] { rotated[0], arr[1], rotated[1] });
                }
            } else if (v instanceof java.util.List) {
                // possibly nested compound or list
                for (Object e : (java.util.List)v) {
                    // If this is a list of text components for signs/labels that include x/y offsets, rotate them
                    if (e instanceof java.util.Map) {
                        @SuppressWarnings("unchecked") java.util.Map<String,Object> em = (java.util.Map<String,Object>)e;
                        // fallback: recurse into nested compound
                        rotateEntityObject(em, ctx);
                    } else {
                        rotateEntityObject(e, ctx);
                    }
                }
            } else if (v instanceof java.util.Map) {
                rotateEntityObject(v, ctx);
            }
        }

        // Specific handling: signs and lecterns may use 'id' to indicate type. Adjust facing/rotation if present
        if (id != null) {
            String lid = id.toLowerCase();
            if (lid.contains("sign") || lid.contains("lectern")) {
                // rotate known string 'facing' if present
                Object f = map.get("facing");
                if (f instanceof String) map.put("facing", rotateFacingStringIfAny((String)f, ctx.angle));
                // rotate embedded text component/world pos fields (use x/z for horizontal rotation)
                rotateNumericFieldIfPresent(map, "x", ctx);
                rotateNumericFieldIfPresent(map, "z", ctx);
                rotateNumericFieldIfPresent(map, "posX", ctx);
                rotateNumericFieldIfPresent(map, "posZ", ctx);
                rotateNumericFieldIfPresent(map, "px", ctx);
                rotateNumericFieldIfPresent(map, "pz", ctx);
            }
        }
    }

    private static String rotateFacingStringIfAny(String s, int angle) {
        if (s == null) return null;
        String low = s.toLowerCase();
        java.util.List<String> order = java.util.Arrays.asList("north","east","south","west");
        if (!order.contains(low)) return s;
        int idx = order.indexOf(low);
        int steps = (angle/90)%4;
        return order.get((idx+steps)%4);
    }

    private static int[] rotateXZ(int x, int z, RotationContext ctx) {
        if (ctx.hasBounds) {
            int[] rotatedLocal = rotateWithinBounds(x - ctx.originX, z - ctx.originZ, ctx.width, ctx.length, ctx.angle);
            return new int[] { rotatedLocal[0] + ctx.rotatedOriginX, rotatedLocal[1] + ctx.rotatedOriginZ };
        }
        // Fallback to simple origin-based rotation (legacy behavior)
        switch ((ctx.angle % 360 + 360) % 360) {
            case 90: return new int[] { ctx.originX - (z - ctx.originZ), ctx.originZ + (x - ctx.originX) };
            case 180: return new int[] { ctx.originX - (x - ctx.originX), ctx.originZ - (z - ctx.originZ) };
            case 270: return new int[] { ctx.originX + (z - ctx.originZ), ctx.originZ - (x - ctx.originX) };
            default: return new int[] { x, z };
        }
    }

    private static int[] rotateWithinBounds(int x, int z, int width, int length, int angle) {
        switch ((angle % 360 + 360) % 360) {
            case 90: return new int[] { length - 1 - z, x };
            case 180: return new int[] { width - 1 - x, length - 1 - z };
            case 270: return new int[] { z, width - 1 - x };
            default: return new int[] { x, z };
        }
    }

    private static String replaceFacingJson(String json, int angle) {
        // Map horizontal facings according to rotation
        String[] order = {"north","east","south","west"};
        int steps = (angle / 90) % 4;
        if (steps == 0) return json;

        java.util.Map<String,String> map = new java.util.HashMap<>();
        for (int i=0;i<4;i++) {
            map.put(order[i], order[(i+steps)%4]);
        }

        // replace both "facing": "north" and facing=north styles in our JSON
        for (java.util.Map.Entry<String,String> e : map.entrySet()) {
            String from = e.getKey();
            String to = e.getValue();
            // quotes
            json = json.replaceAll("\\\"" + from + "\\\"", "\"" + to + "\"");
            // plain (unquoted keys/values in our serializer sometimes appear)
            json = json.replaceAll("(?i)\\b" + from + "\\b", to);
        }
        return json;
    }

    private static String replaceNumericRotation(String json, int angle) {
        int steps = (angle / 90) % 4; // 1 step = 90deg = 4 rotation units
        if (steps == 0) return json;
        int addUnits = steps * 4; // 4 units per 90deg

        // replace occurrences like "Rotation":12 or "rotation":12
        java.util.regex.Pattern p = java.util.regex.Pattern.compile("(\\\"|\\b)(Rotation|rotation)(\\\"|\\b)\\s*:\\s*([0-9]{1,2})");
        java.util.regex.Matcher m = p.matcher(json);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String numStr = m.group(4);
            int val = 0;
            try { val = Integer.parseInt(numStr); } catch (Exception ex) { val = 0; }
            int newVal = (val + addUnits) % 16;
            String replacement = m.group(1) + m.group(2) + m.group(3) + ":" + newVal;
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }
    // Best-effort: rotate numeric x/y fields embedded inside JSON strings
    private static String rotateJsonEmbeddedCoords(String json, RotationContext ctx) {
        if (json == null) return null;
        try {
            // Prefer x/z pairs (world horizontal coords). If found, rotate X/Z and preserve Y.
            java.util.regex.Pattern px = java.util.regex.Pattern.compile("\\\"x\\\"\\s*:\\s*([-+]?[0-9]+)", java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Pattern pz = java.util.regex.Pattern.compile("\\\"z\\\"\\s*:\\s*([-+]?[0-9]+)", java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher mx = px.matcher(json);
            java.util.regex.Matcher mz = pz.matcher(json);
            if (mx.find() && mz.find()) {
                int x = Integer.parseInt(mx.group(1));
                int z = Integer.parseInt(mz.group(1));
                int[] r = rotateXZ(x, z, ctx);
                int newX = r[0];
                int newZ = r[1];
                String out = px.matcher(json).replaceFirst("\"x\":" + newX);
                out = pz.matcher(out).replaceFirst("\"z\":" + newZ);
                return out;
            }

            // Fallback: some embedded JSON uses x/y as horizontal coords ? treat 'y' as Z in that case.
            java.util.regex.Pattern py = java.util.regex.Pattern.compile("\\\"y\\\"\\s*:\\s*([-+]?[0-9]+)", java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher my = py.matcher(json);
            mx = px.matcher(json);
            if (mx.find() && my.find()) {
                int x = Integer.parseInt(mx.group(1));
                int y = Integer.parseInt(my.group(1));
                int[] r = rotateXZ(x, y, ctx); // treat embedded y as z
                int newX = r[0];
                int newY = r[1]; // map back into 'y' field (best-effort)
                String out = px.matcher(json).replaceFirst("\"x\":" + newX);
                out = py.matcher(out).replaceFirst("\"y\":" + newY);
                return out;
            }
        } catch (Throwable ignored) {}
        return json;
    }

    private static boolean rotateNumericFieldIfPresent(java.util.Map<String,Object> map, String key, RotationContext ctx) {
         Object val = map.get(key);
         if (val instanceof Number) {
             // Treat single numeric x/y as 2D coordinate rotation around origin (ox,oy)
             // Prefer horizontal pair x/z; fall back to x/y when z is absent.
             try {
                if (key.equalsIgnoreCase("x") || key.equalsIgnoreCase("posx") || key.equalsIgnoreCase("px")) {
                    // prefer companion 'z' (world horizontal), then fallback to 'y'
                    Object vz = map.get("z");
                    if (vz instanceof Number) {
                        int x = ((Number)val).intValue();
                        int z = ((Number)vz).intValue();
                        int[] r = rotateXZ(x, z, ctx);
                        map.put(key, Integer.valueOf(r[0]));
                        map.put("z", Integer.valueOf(r[1]));
                        return true;
                    }
                    // fallback: some data uses x/y as horizontal pair
                    Object vy = map.get("y");
                    if (vy instanceof Number) {
                        int x = ((Number)val).intValue();
                        int y = ((Number)vy).intValue();
                        int[] r = rotateXZ(x, y, ctx); // treat y as z
                        map.put(key, Integer.valueOf(r[0]));
                        map.put("y", Integer.valueOf(r[1]));
                        return true;
                    }
                    // no companion found
                }
             } catch (Throwable ignored) {}
         }
         // handle int[] or long[] position arrays
         if (val instanceof int[]) {
             int[] arr = (int[])val;
             if (arr.length >= 2) {
                int[] r = rotateXZ(arr[0], arr[1], ctx);
                arr[0] = r[0]; arr[1] = r[1]; map.put(key, java.util.Arrays.copyOf(arr, arr.length)); return true;
             }
         }
         if (val instanceof long[]) {
             long[] arr = (long[])val;
             if (arr.length >= 2) {
                int[] r = rotateXZ((int)arr[0], (int)arr[1], ctx);
                arr[0] = r[0]; arr[1] = r[1]; map.put(key, java.util.Arrays.copyOf(arr, arr.length)); return true;
             }
         }
         return false;
     }
    // Try to parse a string as a JSON text-component and rotate any numeric x/z or x/y fields.
    private static String tryRotateJsonComponent(String s, RotationContext ctx) {
        if (s == null) return null;
        String trimmed = s.trim();
        if (!trimmed.startsWith("{")) return null;
        try {
            com.google.gson.Gson gson = new com.google.gson.Gson();
            java.lang.reflect.Type mapType = new com.google.gson.reflect.TypeToken<java.util.Map<String,Object>>(){}.getType();
            java.util.Map<String,Object> m = gson.fromJson(trimmed, mapType);
            if (m == null) return null;
            boolean changed = false;
            // rotate x/z pair first
            if (m.containsKey("x") && m.containsKey("z") && m.get("x") instanceof Number && m.get("z") instanceof Number) {
                int x = ((Number)m.get("x")).intValue();
                int z = ((Number)m.get("z")).intValue();
                int[] r = rotateXZ(x, z, ctx);
                m.put("x", Integer.valueOf(r[0]));
                m.put("z", Integer.valueOf(r[1]));
                changed = true;
            } else if (m.containsKey("x") && m.containsKey("y") && m.get("x") instanceof Number && m.get("y") instanceof Number) {
                // fallback: treat y as z
                int x = ((Number)m.get("x")).intValue();
                int y = ((Number)m.get("y")).intValue();
                int[] r = rotateXZ(x, y, ctx);
                m.put("x", Integer.valueOf(r[0]));
                m.put("y", Integer.valueOf(r[1]));
                changed = true;
            }
            if (!changed) return null;
            return gson.toJson(m);
        } catch (Throwable ex) {
            return null;
        }
    }
}

