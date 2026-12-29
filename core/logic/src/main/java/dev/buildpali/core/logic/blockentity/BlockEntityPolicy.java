package dev.buildpali.core.logic.blockentity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The one place that decides which block-entity data an actor may write: a type and key allow list, then value checks
 * for the dangers allowed keys can still carry (click commands in text, item components, spawner entities).
 *
 * <p>Parts:
 * <ul>
 *   <li>the lists: keys per block-entity type, privileged keys, click actions, items, item components, spawn types;</li>
 *   <li>{@link #filter}: top-level keys by type and actor;</li>
 *   <li>{@link #filterEntity}: the entities a clipboard places;</li>
 *   <li>the value walk: text components (JSON strings or compounds), item stacks, spawn entities.</li>
 * </ul>
 *
 * <p>The data is a plain tree: {@code Map<String, Object>} for a compound, {@code List<Object>} for a list,
 * {@code String} for a string; any other leaf (a number, an array) is kept as given. Blocked parts are removed, not
 * the whole block: a pasted sign stays a sign, without the click command.
 */
public final class BlockEntityPolicy {

    /** The node that makes a player {@link BlockEntityActor#OPERATOR} (operator level 2 when no permission mod says). */
    public static final String PRIVILEGED_NODE = "buildpali.blockentity.privileged";

    /** Keys every block entity may carry: its identity, name and stored components (values still checked). */
    private static final Set<String> COMMON = set("id", "x", "y", "z", "components", "CustomName");

    private static final String[] CONTAINER = {"Items", "LootTable", "LootTableSeed", "Lock"};
    private static final String[] FURNACE = {"Items", "Lock", "BurnTime", "CookTime", "CookTimeTotal", "RecipesUsed"};
    private static final String[] SIGN = {"front_text", "back_text", "is_waxed"};

    /** Allowed keys per block-entity type (vanilla 1.21.1 names, without "minecraft:"). A type not here: COMMON only. */
    private static final Map<String, Set<String>> KEYS = new HashMap<>();

    static {
        keys("sign", SIGN);
        keys("hanging_sign", SIGN);
        for (String t : new String[]{"chest", "trapped_chest", "barrel", "shulker_box", "dispenser", "dropper"}) {
            keys(t, CONTAINER);
        }
        keys("hopper", CONTAINER, "TransferCooldown");
        keys("crafter", CONTAINER, "crafting_ticks_remaining", "triggered", "disabled_slots");
        keys("furnace", FURNACE);
        keys("blast_furnace", FURNACE);
        keys("smoker", FURNACE);
        keys("brewing_stand", new String[]{"Items", "Lock", "BrewTime", "Fuel"});
        keys("chiseled_bookshelf", new String[]{"Items", "last_interacted_slot"});
        keys("decorated_pot", new String[]{"sherds", "item", "LootTable", "LootTableSeed"});
        keys("brushable_block", new String[]{"item", "LootTable", "LootTableSeed", "hit_direction"});
        keys("campfire", new String[]{"Items", "CookingTimes", "CookingTotalTimes"});
        keys("lectern", new String[]{"Book", "Page"});
        keys("jukebox", new String[]{"RecordItem", "ticks_since_song_started"});
        keys("banner", new String[]{"patterns"});
        keys("skull", new String[]{"profile", "note_block_sound", "custom_name"});
        keys("beacon", new String[]{"primary_effect", "secondary_effect", "Levels", "Lock"});
        keys("comparator", new String[]{"OutputSignal"});
        keys("end_gateway", new String[]{"Age", "ExitPortal", "ExactTeleport"});
        keys("conduit", new String[]{"Target"});
        keys("beehive", new String[]{"bees", "flower_pos"});
        keys("mob_spawner", new String[]{"SpawnData", "SpawnPotentials", "Delay", "MinSpawnDelay", "MaxSpawnDelay",
            "SpawnCount", "MaxNearbyEntities", "RequiredPlayerRange", "SpawnRange"});
        keys("trial_spawner", new String[]{"normal_config", "ominous_config", "required_player_range",
            "target_cooldown_length", "spawn_data", "registered_players", "current_mobs", "cooldown_ends_at",
            "next_mob_spawns_at", "total_mobs_spawned", "ejecting_loot_table"});
        keys("vault", new String[]{"config", "server_data", "shared_data"});
        keys("sculk_sensor", new String[]{"last_vibration_frequency", "listener"});
        keys("calibrated_sculk_sensor", new String[]{"last_vibration_frequency", "listener"});
        keys("sculk_catalyst", new String[]{"cursors"});
        keys("sculk_shrieker", new String[]{"warning_level", "listener"});
        keys("piston", new String[]{"blockState", "facing", "progress", "extending", "source"});
        // a command block without its command runs nothing: the rest of its state may be copied
        keys("command_block", new String[]{"auto", "powered", "conditionMet", "TrackOutput", "SuccessCount",
            "LastOutput", "UpdateLastExecution", "LastExecution"});
    }

    /** Types whose own data (beyond COMMON and their list) needs the permission: they run commands or load structures. */
    private static final Set<String> PRIVILEGED_TYPES = set("command_block", "structure_block", "jigsaw");

    /**
     * Click actions blocked in text: {@code run_command} runs as the player who clicks, {@code open_file} has no use
     * in world text. Allowed: {@code suggest_command} (only fills the chat box), {@code open_url} (the client asks
     * first), {@code change_page}, {@code copy_to_clipboard}.
     */
    private static final Set<String> BLOCKED_CLICKS = set("run_command", "open_file");

    /** Items only an operator may put in a container: they run commands or load structures when placed or used. */
    private static final Set<String> PRIVILEGED_ITEMS = set("command_block", "chain_command_block",
        "repeating_command_block", "command_block_minecart", "structure_block", "jigsaw");

    /** Item components that carry another block entity's or entity's data. */
    private static final Set<String> DANGEROUS_COMPONENTS = set("block_entity_data", "entity_data");

    /** Pre-1.20.5 item tags with the same meaning, as old schematics carry them. */
    private static final Set<String> DANGEROUS_LEGACY_TAGS = set("BlockEntityTag", "EntityTag");

    /** Entity types a spawner may hold for a non-operator: ordinary mobs, with no data beyond the type. */
    private static final Set<String> SPAWNABLE = set("zombie", "husk", "drowned", "zombie_villager", "skeleton",
        "stray", "bogged", "wither_skeleton", "spider", "cave_spider", "creeper", "blaze", "breeze", "silverfish",
        "endermite", "magma_cube", "slime", "enderman", "witch", "piglin", "piglin_brute", "zombified_piglin",
        "hoglin", "zoglin", "pillager", "vindicator", "evoker", "ravager", "vex", "guardian", "phantom", "shulker",
        "ghast", "pig", "cow", "mooshroom", "sheep", "chicken", "rabbit", "horse", "donkey", "mule", "llama", "goat",
        "wolf", "cat", "ocelot", "fox", "panda", "polar_bear", "parrot", "bee", "bat", "squid", "glow_squid", "cod",
        "salmon", "tropical_fish", "pufferfish", "turtle", "frog", "axolotl", "camel", "sniffer", "armadillo",
        "strider", "villager", "wandering_trader", "iron_golem", "snow_golem", "allay");

    /** Entities that only stand there or carry items: from a file, a non-operator places them with all their data. */
    private static final Set<String> DECORATION = set("block_display", "item_display", "text_display", "interaction",
        "marker", "armor_stand", "item_frame", "glow_item_frame", "painting", "leash_knot", "item", "boat", "chest_boat",
        "minecart", "chest_minecart", "hopper_minecart", "furnace_minecart");

    /** What a mob from a file keeps for a non-operator: looks, pose, gear and name; not its strength, effects or fuse. */
    private static final Set<String> MOB_KEYS = set("id", "Pos", "Rotation", "OnGround", "CustomName", "CustomNameVisible",
        "NoAI", "NoGravity", "Silent", "Invulnerable", "Glowing", "Tags", "PersistenceRequired", "LeftHanded", "HandItems",
        "ArmorItems", "body_armor_item", "Age", "IsBaby", "Color", "Sheared", "Variant", "variant", "Type", "VillagerData",
        "CollarColor", "RabbitType", "MainGene", "HiddenGene", "Saddle", "SaddleItem", "Tame", "Sitting", "Pumpkin",
        "BatFlags", "AttachFace", "Passengers");

    private BlockEntityPolicy() {}

    /** What the policy let through, and what it took out ("path: reason", for logs and replies). */
    public static final class Result {
        private final Map<String, Object> data;
        private final List<String> blocked;

        Result(Map<String, Object> data, List<String> blocked) {
            this.data = data;
            this.blocked = Collections.unmodifiableList(new ArrayList<>(blocked));
        }

        /** The data to write (the given map itself when nothing was blocked). */
        public Map<String, Object> data() {
            return data;
        }

        /** One "path: reason" line per part taken out. */
        public List<String> blocked() {
            return blocked;
        }

        public boolean changed() {
            return !blocked.isEmpty();
        }
    }

    /**
     * The part of {@code data} that {@code actor} may write into a block entity of {@code type}.
     *
     * @param type  the block-entity type id ("minecraft:sign" or "sign")
     * @param data  the block entity's data as a plain tree (not changed)
     * @param actor who writes
     */
    public static Result filter(String type, Map<String, Object> data, BlockEntityActor actor) {
        List<String> blocked = new ArrayList<>();
        if (data == null || actor == null || actor.trusted()) return new Result(data, blocked);
        String t = bare(type);
        Set<String> allowed = KEYS.containsKey(t) ? KEYS.get(t) : Collections.<String>emptySet();
        Ctx ctx = new Ctx(t, blocked);
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : data.entrySet()) {
            String key = e.getKey();
            boolean listed = COMMON.contains(key) || allowed.contains(key);
            if (key.equals("Command") || (PRIVILEGED_TYPES.contains(t) && !listed)) {
                blocked.add(key + ": needs " + PRIVILEGED_NODE);
                continue;
            }
            if (!listed) {
                blocked.add(key + ": not on the allow list for " + (t.isEmpty() ? "an unknown type" : t));
                continue;
            }
            Object v = walk(e.getValue(), key, ctx);
            if (v != null) out.put(key, v);
        }
        return new Result(blocked.isEmpty() ? data : out, blocked);
    }

    /**
     * The part of an entity's data (its {@code id} and riders included) that {@code actor} may place from a clipboard;
     * its {@link Result#data()} is null when the entity itself may not come.
     *
     * @param fromFile read from a file or a share code, whose author is unknown: only listed types, and mobs without the
     *                 data that makes them stronger. An entity copied in this world keeps what it had, commands excepted.
     */
    public static Result filterEntity(Map<String, Object> data, BlockEntityActor actor, boolean fromFile) {
        List<String> blocked = new ArrayList<>();
        if (data == null || actor == null || actor.trusted()) return new Result(data, blocked);
        Map<String, Object> out = entity(data, "", fromFile, blocked);
        return new Result(blocked.isEmpty() ? data : out, blocked);
    }

    private static Map<String, Object> entity(Map<String, Object> data, String path, boolean fromFile, List<String> blocked) {
        String type = bare(String.valueOf(data.get("id")));
        boolean mob = SPAWNABLE.contains(type);
        if (type.equals("command_block_minecart") || (fromFile && !mob && !DECORATION.contains(type))) {
            blocked.add(path + type + ": entity type needs " + PRIVILEGED_NODE);
            return null;
        }
        Ctx ctx = new Ctx(type, blocked);
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : data.entrySet()) {
            String key = e.getKey(), at = path + type + "." + key;
            if (fromFile && mob && !MOB_KEYS.contains(key)) {
                blocked.add(at + ": not kept from a file");
                continue;
            }
            if (key.equals("Passengers") && e.getValue() instanceof List) {
                List<Object> riders = new ArrayList<>();
                for (Object rider : (List<?>) e.getValue()) {
                    Map<String, Object> kept = rider instanceof Map ? entity(asTree((Map<?, ?>) rider), at + ".", fromFile, blocked) : null;
                    if (kept != null) riders.add(kept);
                }
                out.put(key, riders);
                continue;
            }
            Object v = walk(e.getValue(), key, ctx);
            if (v != null) out.put(key, v);
        }
        return out;
    }

    /** The keys a block entity of {@code type} can carry, for the hint about a mistyped one; empty for a type not listed. */
    public static Set<String> knownKeys(String type) {
        Set<String> own = KEYS.get(bare(type));
        if (own == null) return Collections.emptySet();
        Set<String> all = new HashSet<>(COMMON);
        all.addAll(own);
        if (PRIVILEGED_TYPES.contains(bare(type))) all.add("Command");
        return all;
    }

    // ---------------------------------------------------------------- the value walk

    private static final class Ctx {
        final String type;
        final List<String> blocked;

        Ctx(String type, List<String> blocked) {
            this.type = type;
            this.blocked = blocked;
        }

        boolean spawner() {
            return type.equals("mob_spawner") || type.equals("trial_spawner");
        }
    }

    /** The checked copy of {@code v} at {@code path}, or null when the whole value is taken out. */
    private static Object walk(Object v, String path, Ctx ctx) {
        if (v instanceof String) return checkTextString((String) v, path, ctx);
        if (v instanceof List) {
            List<?> list = (List<?>) v;
            List<Object> out = new ArrayList<>(list.size());
            for (int i = 0; i < list.size(); i++) {
                Object c = walk(list.get(i), path + "[" + i + "]", ctx);
                if (c != null) out.add(c);
            }
            return out;
        }
        if (v instanceof Map) return walkCompound(asTree((Map<?, ?>) v), path, ctx);
        return v;
    }

    private static Object walkCompound(Map<String, Object> m, String path, Ctx ctx) {
        if (isItemStack(m)) {
            String item = bare(String.valueOf(m.get("id")));
            if (PRIVILEGED_ITEMS.contains(item)) {
                ctx.blocked.add(path + ": item " + item + " needs " + PRIVILEGED_NODE);
                return null;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : m.entrySet()) {
            String key = e.getKey();
            String at = path + "." + key;
            if (isClickKey(key) && blockedClick(e.getValue())) {
                ctx.blocked.add(at + ": click action " + clickAction(e.getValue()));
                continue;
            }
            if (endsWithKey(path, "components") && DANGEROUS_COMPONENTS.contains(bare(key))) {
                ctx.blocked.add(at + ": item component needs " + PRIVILEGED_NODE);
                continue;
            }
            if (endsWithKey(path, "tag") && DANGEROUS_LEGACY_TAGS.contains(key)) {
                ctx.blocked.add(at + ": item tag needs " + PRIVILEGED_NODE);
                continue;
            }
            Object value = e.getValue();
            if ((ctx.spawner() && key.equals("entity")) || (ctx.type.equals("beehive") && key.equals("entity_data"))) {
                value = checkSpawnEntity(value, at, ctx);
                if (value == null) continue;
            }
            Object c = walk(value, at, ctx);
            if (c != null) out.put(key, c);
        }
        return out;
    }

    /** A spawner's or hive's entity: an allowed type, and nothing but the type. */
    private static Object checkSpawnEntity(Object value, String path, Ctx ctx) {
        if (!(value instanceof Map)) return value;
        Map<?, ?> m = (Map<?, ?>) value;
        String id = bare(String.valueOf(m.get("id")));
        boolean allowed = ctx.type.equals("beehive") ? id.equals("bee") : SPAWNABLE.contains(id);
        if (!allowed) {
            ctx.blocked.add(path + ": entity type " + id + " needs " + PRIVILEGED_NODE);
            return null;
        }
        if (m.size() > 1) ctx.blocked.add(path + ": entity data beyond its type needs " + PRIVILEGED_NODE);
        Map<String, Object> only = new LinkedHashMap<>();
        only.put("id", m.get("id"));
        return only;
    }

    private static boolean isItemStack(Map<String, Object> m) {
        return m.get("id") instanceof String && (m.containsKey("count") || m.containsKey("Count"));
    }

    // ---------------------------------------------------------------- text components

    private static boolean isClickKey(String key) {
        return key.equals("clickEvent") || key.equals("click_event");
    }

    private static String clickAction(Object click) {
        if (click instanceof Map) return String.valueOf(((Map<?, ?>) click).get("action"));
        if (click instanceof JsonObject && ((JsonObject) click).has("action")) {
            return ((JsonObject) click).get("action").getAsString();
        }
        return "";
    }

    private static boolean blockedClick(Object click) {
        return BLOCKED_CLICKS.contains(clickAction(click));
    }

    /** A string that holds a JSON text component (signs, names, lore, book pages), with blocked clicks taken out. */
    private static String checkTextString(String s, String path, Ctx ctx) {
        String trimmed = s.trim();
        if (trimmed.isEmpty() || (trimmed.charAt(0) != '{' && trimmed.charAt(0) != '[')) return s;
        if (!trimmed.contains("lick")) return s;   // neither clickEvent nor click_event: nothing to check
        JsonElement json;
        try {
            json = new JsonParser().parse(trimmed);
        } catch (RuntimeException notJson) {
            return s;
        }
        int before = ctx.blocked.size();
        stripClicks(json, path, ctx);
        return ctx.blocked.size() == before ? s : json.toString();
    }

    private static void stripClicks(JsonElement e, String path, Ctx ctx) {
        if (e instanceof JsonArray) {
            JsonArray a = (JsonArray) e;
            for (int i = 0; i < a.size(); i++) stripClicks(a.get(i), path + "[" + i + "]", ctx);
        } else if (e instanceof JsonObject) {
            JsonObject o = (JsonObject) e;
            for (String key : new ArrayList<>(o.keySet())) {
                if (isClickKey(key) && blockedClick(o.get(key))) {
                    ctx.blocked.add(path + "." + key + ": click action " + clickAction(o.get(key)));
                    o.remove(key);
                } else {
                    stripClicks(o.get(key), path + "." + key, ctx);
                }
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private static boolean endsWithKey(String path, String key) {
        return path.equals(key) || path.endsWith("." + key);
    }

    private static String bare(String id) {
        if (id == null) return "";
        int colon = id.indexOf(':');
        return colon >= 0 ? id.substring(colon + 1) : id;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asTree(Map<?, ?> m) {
        return (Map<String, Object>) m;
    }

    private static Set<String> set(String... values) {
        return Collections.unmodifiableSet(new HashSet<>(Arrays.asList(values)));
    }

    private static void keys(String type, String[] base, String... more) {
        Set<String> s = new HashSet<>(Arrays.asList(base));
        s.addAll(Arrays.asList(more));
        KEYS.put(type, Collections.unmodifiableSet(s));
    }
}
