/**
 * The block-entity write policy: which block-entity data an actor (AI, player, operator) may write, decided in one
 * place for every path that puts block-entity data into the world. Entry classes: {@link
 * dev.buildpali.core.logic.blockentity.BlockEntityPolicy} (the decision), {@link
 * dev.buildpali.core.logic.blockentity.BlockEntityActor} (who writes) and {@link
 * dev.buildpali.core.logic.blockentity.BlockEntityWriteScope} (AI runs and history restores that change the actor).
 * Platform code converts its NBT to the plain tree the policy reads; it holds no Minecraft types.
 */
package dev.buildpali.core.logic.blockentity;
