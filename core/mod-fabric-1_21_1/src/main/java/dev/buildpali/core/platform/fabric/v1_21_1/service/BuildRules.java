package dev.buildpali.core.platform.fabric.v1_21_1.service;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.GameRules;

/**
 * Game rules builders flip while they work (Axiom's World Properties): falling blocks that
 * stay put, farmland nobody tramples, a player nothing hurts. Block drops are vanilla's
 * {@code doTileDrops}. The rules act through the mixins that read them.
 */
public final class BuildRules {

    /** Sand, gravel, concrete powder and anvils fall. */
    public static GameRules.Key<GameRules.BooleanRule> BLOCK_GRAVITY;
    /** Landing on farmland turns it to dirt. */
    public static GameRules.Key<GameRules.BooleanRule> TRAMPLE_FARMLAND;
    /** Players take no damage (except what bypasses invulnerability: the void, /kill). */
    public static GameRules.Key<GameRules.BooleanRule> PLAYER_INVULNERABILITY;

    private BuildRules() {}

    public static void register() {
        if (BLOCK_GRAVITY != null) return;
        BLOCK_GRAVITY = GameRuleRegistry.register("buildpaliDoBlockGravity",
            GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));
        TRAMPLE_FARMLAND = GameRuleRegistry.register("buildpaliDoTrampleFarmland",
            GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));
        PLAYER_INVULNERABILITY = GameRuleRegistry.register("buildpaliPlayerInvulnerability",
            GameRules.Category.PLAYER, GameRuleFactory.createBooleanRule(false));
    }

    /** The rule's value in {@code rules}, or {@code fallback} before the rules are registered. */
    public static boolean get(GameRules rules, GameRules.Key<GameRules.BooleanRule> key, boolean fallback) {
        return key == null || rules == null ? fallback : rules.getBoolean(key);
    }
}
