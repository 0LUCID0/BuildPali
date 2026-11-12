package dev.buildpali.ai.logic.interaction;

/**
 * Defines the execution tier of interactivity in the Minecraft world.
 */
public enum InteractionTier {

    /**
     * Pure survival-friendly mechanical interaction.
     * Uses physical redstone components only (buttons, levers, pressure plates, redstone dust,
     * repeaters, comparators, observers, pistons, hoppers, droppers, copper bulbs, crafters, sculk sensors).
     * No command blocks or operator permissions required.
     */
    REDSTONE_SURVIVAL,

    /**
     * Mapmaking / Adventure mode interaction.
     * Uses command blocks (Impulse, Chain, Repeat), functions, scoreboards, titles,
     * particle effects, audio triggers, interaction entities (1.19.4+), and display entities.
     * Enables complex quests, dialogue, teleportation, and custom mechanics.
     */
    COMMAND_BLOCK_ADVENTURE,

    /**
     * Hybrid interaction combining physical survival triggers with concealed command blocks.
     * E.g. A physical lever or secret book pulling that powers a hidden command block
     * triggering a cutscene, scoreboard objective, or sound effect.
     */
    HYBRID
}
