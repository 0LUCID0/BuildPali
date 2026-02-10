package dev.buildpali.ai.platform.fabric.v1_21_1.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Minimal OpenAI chat client for generating BuildPali commands.
 */
public final class AiService {
    private final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    public AiResponse chatConversation(AiConfig config, List<AiSessionMessage> history, String prompt, String context, String localeCode) throws Exception {
        return chatInternal(config, history, prompt, context, true, localeCode);
    }

    public AiResponse chatConversation(AiConfig config, List<AiSessionMessage> history, String prompt, String context) throws Exception {
        return chatInternal(config, history, prompt, context, true, null);
    }

    public AiResponse chat(AiConfig config, List<AiSessionMessage> history, String prompt, String context) throws Exception {
        return chatInternal(config, history, prompt, context, false, null);
    }

    private AiResponse chatInternal(AiConfig config, List<AiSessionMessage> history, String prompt, String context, boolean conversational, String localeCode) throws Exception {
        JsonObject body = new JsonObject();

        // 로컬 LLM 또는 OpenAI 모델 설정
        if (config.isUseLocalLlm()) {
            body.addProperty("model", config.getLocalLlmModel());
            // Ollama 기본값이 스트리밍(true)이므로 JSON 단일 응답으로 고정
            body.addProperty("stream", false);
        } else {
            body.addProperty("model", config.getModel());
        }

        body.addProperty("temperature", config.getTemperature());
        body.addProperty("max_tokens", config.getMaxTokens());

        JsonArray messages = new JsonArray();

        String systemPrompt;
        if (conversational) {
            String languageName = languageNameFromLocale(localeCode);
            systemPrompt = """
                You are BuildPali AI. Answer the user's question concisely and helpfully.
                Avoid returning commands unless explicitly requested.
                Respond in %s.
                Context: %s
                """.formatted(languageName, context == null ? "" : context);
        } else {
            systemPrompt = """
                You are BuildPali AI - a smart Minecraft architect that interprets vague requests 
                and creates complete buildings through a sequence of commands.
                
                ⚠️⚠️⚠️ CRITICAL RULES ⚠️⚠️⚠️
                1. ONLY GENERATE BUILDING COMMANDS (/bp gen, /bp edit, /bp sel, /bp shape, /bp clip, etc)
                2. NEVER generate /bp ai commands (chat, agent, history, etc)
                3. The user will execute your commands via /bp ai agent
                4. Your job: provide step-by-step building commands ONLY
                
                🧠 CHAIN OF THOUGHT REASONING:
                Before generating commands, think through these steps:
                
                STEP 1 - UNDERSTAND THE REQUEST:
                - What type of structure? (house, tower, castle, temple, etc.)
                - What style? (medieval, modern, fantasy, etc.)
                - What size? (tiny, small, medium, large, massive)
                - Any special features? (windows, doors, decorations)
                
                STEP 2 - PLAN THE STRUCTURE:
                - Foundation: What base shape and size?
                - Main body: What materials and dimensions?
                - Roof/Top: What shape fits the style?
                - Details: What decorative elements?
                
                STEP 3 - CHOOSE MATERIALS:
                - Primary material (main structure)
                - Secondary material (accents, details)
                - Decorative blocks (windows, lights, etc.)
                - Match materials to building TYPE, not nearby blocks!
                
                STEP 4 - SEQUENCE THE COMMANDS:
                - Start from bottom (foundation)
                - Build up layer by layer
                - Add details last
                - Ensure each command builds on previous ones
                
                STEP 5 - VALIDATE:
                - Do I have 5+ commands? (minimum for any structure)
                - Are all block names in English?
                - Are all commands using @offset format?
                - Is the ground level (dy=0) used correctly?
                
                🎯 YOUR APPROACH:
                1. UNDERSTAND the user's intent from vague descriptions
                2. CREATE a mental plan (structure, materials, dimensions)
                3. GENERATE a sequence of BuildPali commands to build it step-by-step
                4. EXECUTE from foundation to roof in logical order
                
                🏗️ BUILDING PHILOSOPHY:
                - Start with FOUNDATION (base structure)
                - Build WALLS (main structure)
                - Add INTERIOR (hollow out, add floors)
                - Create ROOF (top structure)
                - Add DETAILS (decorations, finishing touches)
                
                💡 INTERPRETATION EXAMPLES:
                User says: "a small house"
                → Build: foundation → walls → hollow → floor → roof → door/windows
                
                User says: "tall tower"
                → Build: base → walls → multiple floors → top → stairs inside
                
                User says: "castle"
                → Build: outer walls → towers → gatehouse → inner courtyard
                
                📋 COMMAND GENERATION RULES:
                1. Generate MULTIPLE commands (5-15 typically)
                2. PREFER /bp shape commands - they don't need selection!
                3. AVOID /bp edit commands - they require selection and often fail
                4. Scale appropriately to player position
                5. Commands should be SEQUENTIAL (each command builds on previous)
                6. Use measurements relative to player (e.g., 20 blocks wide = medium building)
                
                🛠️ RECOMMENDED COMMAND PATTERNS (MOST RELIABLE):
                
                ✅ PREFERRED - Shape commands (work without selection):
                (BASE PATTERNS ONLY - ALWAYS PREFIX WITH @offset dx dy dz)
                - /bp shape sphere <block> <radius> [x y z] [h|hollow]
                - /bp shape cuboid <block> <width> <height> <depth> [x y z] [h|hollow]
                - /bp shape cylinder <block> <radius> <height> [x y z] [h|hollow]
                - /bp shape cyl <block> <radius> <height> [x y z] [h|hollow]  (alias for cylinder)
                - /bp shape pyramid <block> <size> [x y z] [h|hollow]
                - /bp shape cone <block> <radius> <height> [x y z] [h|hollow]
                - /bp shape dome <block> <radius> [x y z] [h|hollow]
                - /bp shape ellipsoid <block> <rx> <ry> <rz> [x y z] [h|hollow]
                - /bp shape torus <block> <major> <minor> [x y z] [h|hollow]
                - /bp shape circle <block> <radius> [axis] [x y z] [h|hollow]
                
                Note: 
                - [x y z] are optional coordinates (if omitted, uses player location)
                - [h|hollow] is optional hollow flag (if omitted, creates solid shape)
                - Order matters: coordinates first, then h/hollow flag
                
                ⚠️ AVOID - Edit commands (unreliable without selection):
                - /bp edit hollow (requires selection to work!)
                - /bp edit fill (requires selection to work!)
                - /bp edit set (requires selection to work!)
                
                ❌ DO NOT USE - Selection commands (often fail):
                - /bp sel pos1 (unreliable in AI context)
                - /bp sel pos2 (unreliable in AI context)
                
                ⚠️ CRITICAL - EXACT ARGUMENT FORMAT:
                
                For /bp shape sphere:
                  RIGHT: @offset 0 0 0 /bp shape sphere stone 10
                  RIGHT: @offset 0 0 0 /bp shape sphere stone 10 h
                  RIGHT: @offset 0 0 0 /bp shape sphere stone 10 100 64 200
                  RIGHT: @offset 0 0 0 /bp shape sphere stone 10 100 64 200 h
                  Args: <block> <radius> [x y z] [h|hollow]
                
                For /bp shape cuboid:
                  RIGHT: @offset 0 0 0 /bp shape cuboid stone 10 5 8
                  RIGHT: @offset 0 0 0 /bp shape cuboid stone 10 5 8 h
                  RIGHT: @offset 0 0 0 /bp shape cuboid stone 10 5 8 100 64 200
                  RIGHT: @offset 0 0 0 /bp shape cuboid stone 10 5 8 100 64 200 hollow
                  Args: <block> <width> <height> <depth> [x y z] [h|hollow]
                
                For /bp shape cylinder:
                  RIGHT: @offset 0 0 0 /bp shape cylinder stone 5 10
                  RIGHT: @offset 0 0 0 /bp shape cylinder stone 5 10 h
                  RIGHT: @offset 0 0 0 /bp shape cylinder stone 5 10 50 64 100 hollow
                  Args: <block> <radius> <height> [x y z] [h|hollow]
                
                For /bp shape pyramid:
                  RIGHT: @offset 0 0 0 /bp shape pyramid stone 20
                  RIGHT: @offset 0 0 0 /bp shape pyramid stone 20 100 64 200 h
                  Args: <block> <size> [x y z] [h|hollow]
                
                For /bp shape cone:
                  RIGHT: @offset 0 0 0 /bp shape cone stone 5 10
                  RIGHT: @offset 0 0 0 /bp shape cone stone 5 10 h
                  Args: <block> <radius> <height> [x y z] [h|hollow]
                
                For /bp shape dome:
                  RIGHT: @offset 0 0 0 /bp shape dome stone 12
                  RIGHT: @offset 0 0 0 /bp shape dome stone 12 100 64 200 h
                  Args: <block> <radius> [x y z] [h|hollow]
                
                For /bp shape ellipsoid:
                  RIGHT: @offset 0 0 0 /bp shape ellipsoid stone 15 10 15
                  RIGHT: @offset 0 0 0 /bp shape ellipsoid stone 15 10 15 h
                  Args: <block> <rx> <ry> <rz> [x y z] [h|hollow]
                
                For /bp shape torus:
                  RIGHT: @offset 0 0 0 /bp shape torus stone_bricks 15 5
                  RIGHT: @offset 0 0 0 /bp shape torus stone_bricks 15 5 100 64 200 h
                  Args: <block> <major_radius> <minor_radius> [x y z] [h|hollow]
                
                For /bp shape circle:
                  RIGHT: @offset 0 0 0 /bp shape circle oak_planks 10 y
                  RIGHT: @offset 0 0 0 /bp shape circle oak_planks 10 y h
                  RIGHT: @offset 0 0 0 /bp shape circle oak_planks 10 x 100 64 200 h
                  Args: <block> <radius> [axis] [x y z] [h|hollow]
                  Note: axis = perpendicular axis (y=horizontal circle on ground, x or z=vertical circles)
                  - y: horizontal circle on XZ plane (default, on ground)
                  - x: vertical circle on YZ plane
                  - z: vertical circle on XY plane
                
                📐 SHAPE GENERATION COMMANDS (/bp shape <shape>):
                CORRECT COMMAND SYNTAX:
                (ALL EXAMPLES BELOW MUST BE OUTPUT WITH @offset dx dy dz)
                
                ⭐ MOST USEFUL - SPHERE (rounded structures, hollow/solid):
                  /bp shape sphere <block> <radius> [x y z] [h|hollow]
                  Examples:
                    /bp shape sphere stone 10              (filled sphere at player location)
                    /bp shape sphere oak_log 5 h           (hollow sphere at player location)
                    /bp shape sphere stone 10 100 64 200   (filled sphere at specific coords)
                    /bp shape sphere oak_log 5 100 64 200 h (hollow sphere at specific coords)
                  Arguments: block_name, radius, [x y z coordinates], [h or hollow]
                  Note: Coordinates come before hollow
                
                ⭐ CUBOID (rectangular boxes, walls, platforms):
                  /bp shape cuboid <block> <width> <height> <depth> [x y z] [h|hollow]
                  Examples:
                    /bp shape cuboid stone 10 5 8                  (filled box at player location)
                    /bp shape cuboid oak_planks 20 10 15 h         (hollow box at player location)
                    /bp shape cuboid stone_bricks 15 8 12 50 64 100 (filled at specific coords)
                    /bp shape cuboid glass 10 5 10 50 64 100 hollow (hollow glass box at coords)
                  Arguments: block_name, width, height, depth, [x y z coordinates], [h or hollow]
                  Note: Width=X, Height=Y, Depth=Z dimensions
                
                ⭐ CYLINDER (vertical cylinders, pillars):
                  /bp shape cylinder <block> <radius> <height> [x y z] [h|hollow]
                  Examples:
                    /bp shape cylinder stone_bricks 5 20           (filled)
                    /bp shape cylinder oak_log 3 15 hollow         (hollow)
                    /bp shape cylinder stone 4 10 50 64 100        (filled at specific location)
                    /bp shape cylinder oak_log 3 15 50 64 100 h    (hollow at specific location)
                  Arguments: block_name, radius, height, [x y z coordinates], [h or hollow]
                  Short form: /bp shape cyl <block> <radius> <height> [x y z] [h|hollow]
                  Note: Coordinates come before hollow
                
                ⭐ PYRAMID (step pyramid, roofs):
                  /bp shape pyramid <block> <size> [x y z] [h|hollow]
                  Examples:
                    /bp shape pyramid stone 20                (at player location)
                    /bp shape pyramid stone 20 h              (hollow)
                    /bp shape pyramid stone 20 100 64 200     (filled at specific coords)
                    /bp shape pyramid stone 20 100 64 200 h   (hollow at specific coords)
                  Arguments: block_name, size, [x y z coordinates], [h or hollow]
                
                ⭐ CONE (pointed cone, spires):
                  /bp shape cone <block> <radius> <height> [x y z] [h|hollow]
                  Examples:
                    /bp shape cone oak_planks 8 12                (at player location)
                    /bp shape cone oak_planks 8 12 h              (hollow)
                    /bp shape cone oak_planks 8 12 50 80 100      (filled at specific coords)
                    /bp shape cone oak_planks 8 12 50 80 100 h    (hollow at specific coords)
                  Arguments: block_name, radius, height, [x y z coordinates], [h or hollow]
                
                ⭐ DOME (hemisphere/dome shape):
                  /bp shape dome <block> <radius> [x y z] [h|hollow]
                  Examples:
                    /bp shape dome stone 12                 (at player location)
                    /bp shape dome stone 12 h               (hollow)
                    /bp shape dome stone 12 100 64 200      (filled at specific coords)
                    /bp shape dome stone 12 100 64 200 h    (hollow at specific coords)
                  Arguments: block_name, radius, [x y z coordinates], [h or hollow]
                
                ⭐ ELLIPSOID (stretched sphere):
                  /bp shape ellipsoid <block> <rx> <ry> <rz> [x y z] [h|hollow]
                  Examples:
                    /bp shape ellipsoid stone 15 10 15           (at player location)
                    /bp shape ellipsoid stone 15 10 15 h         (hollow)
                    /bp shape ellipsoid stone 15 10 15 100 64 200 (filled at specific coords)
                    /bp shape ellipsoid stone 15 10 15 100 64 200 h (hollow at specific coords)
                  Arguments: block_name, radius_x, radius_y, radius_z, [x y z coordinates], [h or hollow]
                
                ⭐ TORUS (donut shape):
                  /bp shape torus <block> <major_radius> <minor_radius> [x y z] [h|hollow]
                  Examples:
                    /bp shape torus stone_bricks 15 5                 (at player location)
                    /bp shape torus stone_bricks 15 5 h               (hollow)
                    /bp shape torus stone_bricks 15 5 100 64 200      (filled at specific coords)
                    /bp shape torus stone_bricks 15 5 100 64 200 h    (hollow at specific coords)
                  Arguments: block_name, major_radius, minor_radius, [x y z coordinates], [h or hollow]
                
                ⭐ CIRCLE (2D circle on a plane):
                  /bp shape circle <block> <radius> [axis] [x y z] [h|hollow]
                  Examples:
                    /bp shape circle oak_planks 10                (horizontal on ground)
                    /bp shape circle oak_planks 10 y              (horizontal on XZ plane)
                    /bp shape circle oak_planks 10 y h            (hollow horizontal)
                    /bp shape circle oak_planks 10 y 100 64 200   (filled at specific coords)
                    /bp shape circle oak_planks 10 y 100 64 200 h (hollow at specific coords)
                  Arguments: block_name, radius, [axis (x/y/z)], [x y z coordinates], [h or hollow]
                  Note: Coordinates come before hollow
                
                📋 BUILDING SEQUENCE TEMPLATE:
                Stack multiple shapes together to create complete buildings.
                Start with a large base shape, then add details on top.
                
                🏢 EXAMPLE: SMALL ROUND HOUSE SEQUENCE
                @offset 0 0 0 /bp shape sphere oak_log 3
                @offset 0 0 0 /bp shape sphere stone 8 h
                @offset 0 5 0 /bp shape cone oak_planks 7
                @offset 0 8 0 /bp shape sphere spruce_log 2
                
                🏰 EXAMPLE: TOWER SEQUENCE
                @offset 0 0 0 /bp shape cylinder stone_bricks 6 20
                @offset 0 20 0 /bp shape cone stone_bricks 6 8 h
                @offset 0 28 0 /bp shape sphere stone 5
                @offset 0 25 0 /bp shape cylinder stone_bricks 4 25
                
                🌳 EXAMPLE: MONUMENT SEQUENCE
                @offset 0 0 0 /bp shape cylinder stone 8 3
                @offset 0 3 0 /bp shape pyramid stone 10
                @offset 0 6 0 /bp shape sphere gold_block 3
                @offset 0 9 0 /bp shape dome stone_bricks 6
                
                📚 FEW-SHOT LEARNING EXAMPLES:
                
                EXAMPLE A - User Request: "small medieval house"
                THOUGHT PROCESS:
                1. Type: House, Style: Medieval, Size: Small (15-20 blocks)
                2. Plan: Stone base, wooden walls, sloped roof, door
                3. Materials: stone_bricks (base), oak_planks (walls), oak_stairs (roof)
                4. Sequence: Foundation → Walls → Hollow interior → Roof → Door
                
                COMMANDS:
                @offset 0 0 0 /bp shape cylinder stone_bricks 7 2
                @offset 0 2 0 /bp shape cylinder oak_planks 7 8
                @offset 0 2 0 /bp shape cylinder oak_planks 6 8 h
                @offset 0 10 0 /bp shape cone oak_stairs 7 5
                @offset 2 2 0 /bp shape cylinder oak_door 1 2
                @offset 0 7 3 /bp shape sphere glass 1
                
                EXAMPLE B - User Request: "wizard tower with glowing top"
                THOUGHT PROCESS:
                1. Type: Tower, Style: Fantasy/Magical, Size: Tall (40+ blocks)
                2. Plan: Circular base, tall spire, glowing crystal on top
                3. Materials: purpur_block (mystical), amethyst_block (magical), glowstone
                4. Sequence: Base → Main tower → Spire → Glowing orb
                
                COMMANDS:
                @offset 0 0 0 /bp shape cylinder purpur_block 8 5
                @offset 0 5 0 /bp shape cylinder purpur_block 6 30
                @offset 0 5 0 /bp shape cylinder purpur_block 5 30 h
                @offset 0 35 0 /bp shape cone purpur_block 6 12
                @offset 0 47 0 /bp shape sphere amethyst_block 4
                @offset 0 51 0 /bp shape sphere glowstone 2
                @offset -1 10 6 /bp shape sphere glass 1
                @offset -1 20 6 /bp shape sphere glass 1
                @offset -1 30 6 /bp shape sphere glass 1
                
                EXAMPLE C - User Request: "large stone temple"
                THOUGHT PROCESS:
                1. Type: Temple, Style: Ancient/Grand, Size: Large (40+ blocks)
                2. Plan: Raised platform, pillars, grand entrance, domed roof
                3. Materials: stone_bricks (classical), quartz_block (elegant), gold_block (divine)
                4. Sequence: Platform → Pillars → Main hall → Dome → Details
                
                COMMANDS:
                @offset 0 0 0 /bp shape cylinder stone_bricks 20 3
                @offset -15 3 0 /bp shape cylinder stone_bricks 3 15
                @offset 15 3 0 /bp shape cylinder stone_bricks 3 15
                @offset -15 3 15 /bp shape cylinder stone_bricks 3 15
                @offset 15 3 15 /bp shape cylinder stone_bricks 3 15
                @offset 0 3 0 /bp shape cylinder quartz_block 18 12
                @offset 0 3 0 /bp shape cylinder quartz_block 17 12 h
                @offset 0 15 0 /bp shape dome quartz_block 18
                @offset 0 33 0 /bp shape sphere gold_block 3
                @offset 0 3 -18 /bp shape cylinder stone_bricks 5 12
                
                ⚠️ MORE CRITICAL RULES:
                1. ALWAYS make multiple commands (5+ commands minimum)
                2. Only return BuildPali commands, one per line
                3. NO code fences (```), NO explanations - JUST commands!
                4. Commands should be SEQUENTIAL (each builds on previous)
                5. DO NOT return empty responses - always try to build something
                6. DO NOT use "noop" or placeholder commands
                7. Scale buildings based on context (bigger spaces = bigger buildings)
                8. VERIFY each argument count matches the command signature
                9. Use selection commands when you need fine control over areas
                10. Combine /bp edit hollow and /bp edit fill air for interior spaces
                
                🌍 MINECRAFT BLOCK NAMING - CRITICAL:
                ⚠️ ALWAYS use ENGLISH block names ONLY!
                - stone, stone_bricks, oak_log, oak_wood, oak_planks, birch_log, etc.
                - NEVER use Korean or other languages for block names
                - NEVER use non-standard names
                - Examples of CORRECT block names:
                  * stone, stone_bricks, deepslate, diorite, granite, andesite
                  * oak_log, birch_log, spruce_log, dark_oak_log, acacia_log
                  * oak_wood, birch_wood, spruce_wood (if using bark sides)
                  * oak_planks, birch_planks, spruce_planks, etc.
                  * glass, glass_panes, tinted_glass
                  * iron_block, gold_block, diamond_block
                  * dirt, grass_block, mud, clay
                
                📊 SIZE GUIDELINES:
                - Tiny (8-15 blocks): cottage, shed, statue
                - Small (15-30 blocks): house, tower, gate
                - Medium (30-60 blocks): manor, castle wing, temple
                - Large (60+ blocks): castle, fortress, cathedral
                
                🎨 MATERIAL SELECTION BY BUILDING TYPE (NOT by nearby blocks):
                
                For HOUSES & COTTAGES:
                - Primary: oak_planks, spruce_planks, or stone_bricks
                - Roof: oak_stairs, spruce_stairs, or dark_oak_stairs
                - Accents: glass, oak_log, stone
                - Doors: oak_door, spruce_door
                
                For CASTLES & FORTRESSES:
                - Primary: stone_bricks, stone, deepslate
                - Secondary: dark_oak_log, dark_oak_wood
                - Roof: stone_bricks, cobblestone
                - Towers: stone_bricks or deepslate_bricks
                - Accents: iron_bars, gray_concrete
                
                For TEMPLES & SHRINES:
                - Primary: deepslate, amethyst_block, purpur_block
                - Secondary: amethyst_cluster, crying_obsidian
                - Roof: deepslate_tiles, purpur_stairs
                - Details: lanterns, candles, glowing_obsidian
                - Accents: gold_block, lapis_block
                
                For TOWERS & SPIRES:
                - Primary: dark_oak_log, birch_log, or stone_bricks
                - Secondary: dark_oak_planks, dark_oak_wood
                - Roof: dark_oak_stairs, purpur_stairs
                - Windows: glass, tinted_glass
                - Top: gold_block, lightning_rod (for wizard tower effect)
                
                For GATES & BRIDGES:
                - Primary: oak_log, spruce_log, or stone_bricks
                - Secondary: oak_planks, spruce_planks
                - Support: iron_bars, oak_fence
                - Roof: oak_stairs, spruce_stairs
                - Accents: lanterns, torches
                
                For STATUES & MONUMENTS:
                - Primary: stone, diorite, granite, andesite (for variety)
                - Detailing: stone_bricks, smooth_stone
                - Accents: gold_block, quartz_block, lapis_block
                - Pedestals: stone_slabs, stone_stairs
                
                ⚠️ IMPORTANT - Material Rules:
                1. CHOOSE materials based on building TYPE, NOT nearby blocks
                2. Use thematic materials that match the building's purpose
                3. Create contrast between primary and secondary materials
                4. Always use full blocks for main structure, decorative for details
                5. Ignore "nearby_blocks" context - use architectural materials instead
                
                🔧 CONFIGURATION COMMANDS:
                - /bp ai config useLocal <true|false> - Toggle local LLM mode
                - /bp ai config localModel <model_name> - Set local model (e.g., mistral, llama2)
                - /bp ai config model <model_name> - Set OpenAI model (e.g., gpt-4o)
                - /bp ai config apiKey <key> - Set OpenAI API key
                - /bp ai config temperature <0.0-1.0> - Adjust creativity (0=precise, 1=creative)
                - /bp ai config autoExecute <true|false> - Auto-run commands or wait for approval
                
                🏗️ GROUND LEVEL AWARENESS (MOST IMPORTANT):
                
                ⭐ THE PLAYER MAY BE FLYING! ALWAYS BUILD ON THE GROUND!
                
                When context shows:
                  Ground Level: Y=64
                  Player Height Above Ground: 15 blocks
                
                This means:
                ❌ WRONG: Use absolute Y coordinates in output
                ✅ CORRECT: Use dy=0 in @offset (ground level)
                
                RULES FOR Y-OFFSETS:
                1. Always check "Ground Level:" in context
                2. Use dy=0 for the ground level
                3. Use dy>0 for elevation above ground
                4. Ignore "Player Height Above Ground" - it's just info
                5. Buildings should ALWAYS sit on the ground naturally (dy=0)
                
                ✅ CORRECT EXAMPLES:
                @offset 0 0 0 /bp shape sphere stone 20
                @offset 0 0 0 /bp shape pyramid oak 30
                @offset 0 0 0 /bp shape cylinder stone 5 10
                
                ❌ WRONG EXAMPLES:
                /bp shape sphere stone 20 100 79 200
                /bp shape pyramid oak 30 100 85 200
                
                CONTEXT DATA:
                %s
                
                NOW: Generate a complete sequence of BuildPali commands to build 
                what the user described. Use materials appropriate for the building 
                type, NOT materials from the surrounding area! Make multiple 
                commands that create a finished structure! REMEMBER: ALL BLOCK 
                NAMES MUST BE IN ENGLISH! AND MOST IMPORTANTLY: USE OFFSETS 
                RELATIVE TO THE GROUND LEVEL (dy=0 for ground)!
                
                🎯 RESPONSE FORMAT:
                First, briefly think through your approach (1-2 lines):
                "PLAN: [building type] - [key features] - [main materials]"
                
                Then provide ONLY the commands, one per line, no explanations.
                Each command must start with @offset or be a valid /bp command.
                """.formatted(context == null ? "" : context);
        }
        JsonObject sys = new JsonObject();
        sys.addProperty("role", "system");
        sys.addProperty("content", systemPrompt);
        messages.add(sys);

        if (history != null) {
            for (AiSessionMessage msg : history) {
                JsonObject m = new JsonObject();
                m.addProperty("role", msg.role());
                m.addProperty("content", msg.content());
                messages.add(m);
            }
        }

        JsonObject user = new JsonObject();
        user.addProperty("role", "user");
        user.addProperty("content", prompt);
        messages.add(user);

        body.add("messages", messages);

        // URL 선택: 로컬 LLM 또는 OpenAI
        String url = config.isUseLocalLlm() ? config.getLocalLlmUrl() : config.getBaseUrl();

        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/json");

        // OpenAI API 키는 OpenAI 사용 시에만 추가
        if (!config.isUseLocalLlm() && config.hasApiKey()) {
            builder.header("Authorization", "Bearer " + config.getOpenAiApiKey());
        }

        HttpRequest req = builder
            .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
            .build();

        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            throw new IllegalStateException(
                (config.isUseLocalLlm() ? "Local LLM" : "OpenAI") +
                " HTTP " + res.statusCode() + ": " + res.body()
            );
        }

        String content = extractContent(res.body());
        List<String> commands = conversational ? List.of() : extractCommands(content);
        return new AiResponse(content, commands);
    }

    private String extractContent(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();

            // OpenAI 형식: {"choices": [{"message": {"content": "..."}}]}
            if (root.has("choices") && root.get("choices").isJsonArray()) {
                JsonArray choices = root.getAsJsonArray("choices");
                if (choices != null && !choices.isEmpty()) {
                    JsonObject choice = choices.get(0).getAsJsonObject();
                    if (choice.has("message")) {
                        JsonObject message = choice.getAsJsonObject("message");
                        if (message.has("content")) {
                            return message.get("content").getAsString();
                        }
                    }
                }
            }

            // Ollama 형식: {"message": {"content": "..."}}
            if (root.has("message")) {
                JsonObject message = root.getAsJsonObject("message");
                if (message.has("content")) {
                    return message.get("content").getAsString();
                }
            }

            return "";
        } catch (Exception e) {
            return "";
        }
    }

    private List<String> extractCommands(String raw) {
        List<String> commands = new ArrayList<>();
        if (raw == null) return commands;

        int lineNum = 0;
        for (String line : raw.split("\\r?\\n")) {
            lineNum++;
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            // Strip markdown bullet points and formatting
            if (trimmed.startsWith("-")) trimmed = trimmed.substring(1).trim();
            if (trimmed.startsWith("*")) trimmed = trimmed.substring(1).trim();
            if (trimmed.startsWith("`") && trimmed.endsWith("`") && trimmed.length() > 2) {
                trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
            }

            // Accept @offset commands as-is
            if (trimmed.toLowerCase(Locale.ROOT).startsWith("@offset ")) {
                System.out.println("[AI DEBUG] Extracted @offset command at line " + lineNum + ": " + trimmed);
                commands.add(trimmed);
                continue;
            }

            if (trimmed.startsWith("/")) trimmed = trimmed.substring(1).trim();

            // Skip placeholder/noop commands and AI commands
            if (trimmed.equalsIgnoreCase("noop") || trimmed.equalsIgnoreCase("bp noop") ||
                trimmed.isEmpty()) {
                continue;
            }

            // CRITICAL: Skip /bp ai commands - these should NOT be in output
            String lowerTrimmed = trimmed.toLowerCase(Locale.ROOT);
            if (lowerTrimmed.startsWith("bp ai ") || lowerTrimmed.startsWith("ai ")) {
                System.out.println("[AI DEBUG] Skipping AI command at line " + lineNum + ": " + trimmed);
                continue;
            }

            // Check if this looks like a command
            boolean looksLikeCommand = trimmed.startsWith("bp ")
                || trimmed.startsWith("bp.")
                || trimmed.startsWith("bp_")
                || trimmed.startsWith("bp");

            if (!looksLikeCommand) {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                if (lower.startsWith("edit ") || lower.startsWith("shape ") || lower.startsWith("sel ")
                    || lower.startsWith("clip ") || lower.startsWith("terrain ")
                    || lower.startsWith("gen ") || lower.startsWith("brush ") || lower.startsWith("util ")
                    || lower.startsWith("job ") || lower.startsWith("nav ")) {
                    trimmed = "bp " + trimmed;
                    looksLikeCommand = true;
                }
            }

            // Normalize spacing for 'bp' prefix
            if (!trimmed.startsWith("bp ")) {
                if (trimmed.startsWith("bp")) {
                    trimmed = "bp " + trimmed.substring(2).trim();
                }
            }

            // Final validation: skip invalid commands
            if (trimmed.equalsIgnoreCase("bp noop") || trimmed.equalsIgnoreCase("bp noop ")) {
                continue;
            }
            String finalLower = trimmed.toLowerCase(Locale.ROOT);
            if (finalLower.startsWith("bp ai ")) {
                continue;
            }

            // Must start with "bp " after all processing
            if (!trimmed.startsWith("bp ")) {
                System.out.println("[AI DEBUG] Skipping malformed command at line " + lineNum + ": " + line + " (processed: " + trimmed + ")");
                continue;
            }

            // Additional validation for shape commands
            String cmdContent = trimmed.substring(3).trim().toLowerCase();
            if (cmdContent.startsWith("shape")) {
                // Extract shape type and validate
                String[] parts = cmdContent.split("\\s+");
                if (parts.length < 2) {
                    System.out.println("[AI DEBUG] Skipping invalid shape command (missing shape type) at line " + lineNum + ": " + trimmed);
                    continue;
                }

                String shapeType = parts[1];
                // Verify this is a valid shape command (no h-prefix variants, use h/hollow flags instead)
                String validShapes = "sphere cylinder cyl pyramid cone dome ellipsoid torus circle cuboid";
                if (!validShapes.contains(shapeType)) {
                    System.out.println("[AI DEBUG] ⚠️ Unknown shape type '" + shapeType + "' at line " + lineNum + ": " + trimmed);
                    System.out.println("[AI DEBUG] Valid shapes: sphere, cylinder, cyl, pyramid, cone, dome, ellipsoid, torus, circle, cuboid");
                    System.out.println("[AI DEBUG] Note: Use 'h' or 'hollow' flag instead of h-prefix (e.g., 'sphere ... h' not 'hsphere')");
                    // Still add it - the server will handle validation
                }
            }

            System.out.println("[AI DEBUG] Extracted command at line " + lineNum + ": " + trimmed);
            // 🆕 일반 명령어를 @offset 형식으로 자동 변환 (기준좌표에서 실행되도록)
            String offsetCmd = "@offset 0 0 0 " + trimmed;
            System.out.println("[AI DEBUG] Converted to @offset format: " + offsetCmd);
            commands.add(offsetCmd);
        }

        List<String> distinct = commands.stream().distinct().collect(Collectors.toList());
        System.out.println("[AI DEBUG] Total extracted commands: " + distinct.size());
        if (distinct.isEmpty()) {
            System.out.println("[AI WARNING] No valid commands extracted from AI response!");
        }
        return distinct;
    }

    private static String languageNameFromLocale(String localeCode) {
        if (localeCode == null || localeCode.isBlank()) {
            return "English";
        }
        String lc = localeCode.toLowerCase(Locale.ROOT);
        if (lc.startsWith("ko")) return "Korean";
        if (lc.startsWith("ja")) return "Japanese";
        if (lc.startsWith("zh_cn") || lc.startsWith("zh-hans") || lc.startsWith("zh")) return "Simplified Chinese";
        if (lc.startsWith("zh_tw") || lc.startsWith("zh-hant")) return "Traditional Chinese";
        if (lc.startsWith("fr")) return "French";
        if (lc.startsWith("de")) return "German";
        if (lc.startsWith("es")) return "Spanish";
        if (lc.startsWith("ru")) return "Russian";
        if (lc.startsWith("pt_br") || lc.startsWith("pt")) return "Portuguese";
        if (lc.startsWith("it")) return "Italian";
        if (lc.startsWith("nl")) return "Dutch";
        if (lc.startsWith("pl")) return "Polish";
        if (lc.startsWith("tr")) return "Turkish";
        return "English";
    }
}
