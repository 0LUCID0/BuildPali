package dev.buildpali.ai.logic.interaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Version-aware logic matrix providing precise understanding of redstone mechanics
 * and command block syntax across Minecraft versions (1.13 through 1.21.4+ and 1.22+).
 */
public final class VersionLogicMatrix {

    private VersionLogicMatrix() {}

    /**
     * Evaluates available redstone features and mechanical best practices for the given game version.
     */
    public static List<String> getRedstoneCapabilities(String gameVersion) {
        List<String> caps = new ArrayList<String>();
        caps.add("Pistons, Sticky Pistons, Repeaters, Comparators, Observers, Droppers, Hoppers (Classic Redstone Standard)");

        if (isAtLeast(gameVersion, "1.15")) {
            caps.add("1.15+ Honey Blocks: Does not stick to Slime Blocks. Allows multi-column compact flying machines and flush 3x3 piston doors without obsidian dividers.");
        }
        if (isAtLeast(gameVersion, "1.16")) {
            caps.add("1.16+ Target Block: Redirects adjacent redstone dust paths without repeaters, enabling ultra-compact vertical and horizontal signal routing.");
        }
        if (isAtLeast(gameVersion, "1.19")) {
            caps.add("1.19+ Sculk Sensor: Wireless vibration detection (movement, block placement, door clicks) across up to 8 blocks.");
        }
        if (isAtLeast(gameVersion, "1.20")) {
            caps.add("1.20+ Chiseled Bookshelf: Outputs comparator signal strength 1..6 based on book slot interacted with (ideal for secret passcodes).");
            caps.add("1.20+ Calibrated Sculk Sensor: Frequency-based wireless redstone (15 frequency channels via comparator back-input).");
        }
        if (isAtLeast(gameVersion, "1.21")) {
            caps.add("1.21+ Copper Bulb: Instant 1-block T-Flip-Flop toggle with 1-tick delay (replaces multi-block dropper/hopper latches).");
            caps.add("1.21+ Crafter: Pulse-driven automated crafting table with configurable slot masks and comparator output.");
        }
        if (isAtLeast(gameVersion, "1.21.4")) {
            caps.add("1.21.4+ Eyeblossom: Natural day/night detector (opens at night, closes at day) emitting comparator output.");
        }

        return caps;
    }

    /**
     * Evaluates available command features, entity mechanics, and syntax rules for the given game version.
     */
    public static List<String> getCommandCapabilities(String gameVersion) {
        List<String> caps = new ArrayList<String>();

        if (isAtLeast(gameVersion, "1.13")) {
            caps.add("1.13+ Modern /execute: '/execute as @a at @s positioned ~ ~ ~ if block ~ ~-1 ~ stone run ...'");
            caps.add("Flattened Block IDs (no numeric IDs or data values, e.g. 'minecraft:stone_stairs[facing=north,half=bottom]').");
        } else {
            caps.add("Legacy pre-1.13 syntax: /testfor and numeric IDs (Warning: Incompatible with modern versions).");
            return caps;
        }

        if (isAtLeast(gameVersion, "1.19.4")) {
            caps.add("1.19.4+ 'minecraft:interaction' Entity: Invisible, lag-free clickable hitbox for custom right-click/left-click quest dialogues and secret switches (replaces armor stands).");
            caps.add("1.19.4+ Display Entities ('minecraft:block_display', 'minecraft:item_display', 'minecraft:text_display'): Ultra smooth floating 3D props and holographic text with matrix transformations.");
            caps.add("1.19.4+ /damage command for custom hazard zones and traps.");
        }

        if (isAtLeast(gameVersion, "1.20.2")) {
            caps.add("1.20.2+ /tick freeze, /tick rate, /tick step for cutscene freeze and time manipulation.");
            caps.add("1.20.2+ Command Macros: Function execution with dynamic arguments ('with macro').");
        }

        if (isAtLeast(gameVersion, "1.20.5")) {
            caps.add("1.20.5+ Component-Based Item Syntax: Use '[minecraft:custom_data={...},minecraft:item_name=\"...\"]', do NOT use root NBT '{...}' in commands!");
        } else {
            caps.add("Pre-1.20.5 NBT Item Syntax: Uses root NBT '{CustomModelData:...,display:{...}}'.");
        }

        return caps;
    }

    /**
     * Recommends the optimal architecture implementation based on interaction tier and version.
     */
    public static String recommendArchitecture(InteractionTier tier, String useCase, String gameVersion) {
        String caseNorm = useCase == null ? "" : useCase.toLowerCase();
        StringBuilder sb = new StringBuilder();

        sb.append("[Interactivity Recommendation: ").append(tier.name()).append(" on MC ").append(gameVersion).append("]\n");

        if (tier == InteractionTier.REDSTONE_SURVIVAL) {
            sb.append("• Constraint: Pure survival mechanics (No command blocks, no OP permissions).\n");
            if (caseNorm.contains("door") || caseNorm.contains("gate") || caseNorm.contains("entrance")) {
                if (isAtLeast(gameVersion, "1.21")) {
                    sb.append("• Secret Door Logic: Use 'minecraft:copper_bulb' for instant 1-block T-flip-flop toggle. ");
                    sb.append("Pair with 'minecraft:chiseled_bookshelf' (slot 3) or target block redirection for concealed wiring.\n");
                } else if (isAtLeast(gameVersion, "1.20")) {
                    sb.append("• Secret Door Logic: Use 'minecraft:chiseled_bookshelf' with comparator for secret passcode door. ");
                    sb.append("Use standard 2x2 sticky piston flush mechanism.\n");
                } else if (isAtLeast(gameVersion, "1.15")) {
                    sb.append("• Piston Door Logic: Alternate 'minecraft:honey_block' and 'minecraft:slime_block' columns to build multi-block flush doors without obsidian dividers.\n");
                } else {
                    sb.append("• Piston Door Logic: Classic sticky piston Jeb-door with repeaters on 1-tick and 2-tick delays.\n");
                }
            } else if (caseNorm.contains("switch") || caseNorm.contains("toggle")) {
                if (isAtLeast(gameVersion, "1.21")) {
                    sb.append("• Toggle Logic: Place a button into 'minecraft:copper_bulb' with comparator output. 1 block total size!\n");
                } else {
                    sb.append("• Toggle Logic: 2 droppers facing into each other with hopper and single item T-flip-flop.\n");
                }
            } else if (caseNorm.contains("trap") || caseNorm.contains("alarm")) {
                if (isAtLeast(gameVersion, "1.20")) {
                    sb.append("• Trap Trigger: 'minecraft:calibrated_sculk_sensor' set to frequency 6 (stepping) or 11 (chest opening) with wireless bell/TNT trigger.\n");
                } else {
                    sb.append("• Trap Trigger: Tripwire hook with string or trapped chest with comparator.\n");
                }
            } else {
                sb.append("• General Logic: Utilize repeaters for signal boosting and observers for edge detection.\n");
            }
        } else if (tier == InteractionTier.COMMAND_BLOCK_ADVENTURE) {
            sb.append("• Capability: Command blocks, scoreboard systems, entity triggers enabled.\n");
            if (caseNorm.contains("npc") || caseNorm.contains("dialogue") || caseNorm.contains("quest")) {
                if (isAtLeast(gameVersion, "1.19.4")) {
                    sb.append("• Interaction Logic: Summon 'minecraft:interaction' hitbox over NPC model. ");
                    sb.append("Command block: '/execute as @e[type=interaction,tag=npc_quest] on target run tellraw @s [{\"text\":\"[Quest] Welcome traveler!\",\"color\":\"gold\"}]'\n");
                } else {
                    sb.append("• Interaction Logic: Armor stand with custom name; test player distance with '@p[distance=..3]' in repeating command block.\n");
                }
            } else if (caseNorm.contains("door") || caseNorm.contains("gate")) {
                sb.append("• Gate Logic: /fill x1 y1 z1 x2 y2 z2 air replace stone, coupled with /playsound minecraft:block.iron_door.open and particle effects.\n");
            } else {
                sb.append("• Automation: Use repeating command blocks (Unconditional) leading into chain conditional command blocks.\n");
            }
        } else { // HYBRID
            sb.append("• Hybrid Logic: Conceal a physical switch/pressure plate that powers a hidden impulse command block. ");
            sb.append("Combines natural in-world tactile feedback with rich particle effects, sounds, and scoreboard tracking.\n");
        }

        return sb.toString();
    }

    /**
     * Checks if currentVersion is greater than or equal to targetVersion (e.g. "1.21.1" >= "1.20").
     */
    public static boolean isAtLeast(String currentVersion, String targetVersion) {
        if (currentVersion == null || targetVersion == null) {
            return false;
        }

        int[] curr = parseVersion(currentVersion);
        int[] target = parseVersion(targetVersion);

        for (int i = 0; i < 3; i++) {
            if (curr[i] > target[i]) return true;
            if (curr[i] < target[i]) return false;
        }
        return true; // Exactly equal
    }

    private static int[] parseVersion(String v) {
        int[] out = new int[]{0, 0, 0};
        String clean = v.trim().replaceAll("[^0-9.]", "");
        String[] parts = clean.split("\\.");
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException ignored) {}
        }
        return out;
    }
}
