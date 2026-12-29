/**
 * Server-side voxel objects: each player's recognized objects and selection, finding them in the world, and saving or placing {@code .bpobj} archives.
 *
 * <p>The archive format itself and telling objects apart are core logic ({@code VoxelObjectArchiveCodec},
 * {@code RuleObjectClassifier}); the
 * {@code /bp object} commands are registered in the command package. This package keeps the per-player state and file IO.
 *
 * <p>Entry points: {@link VoxelObjectSessionManager}, {@link ObjectScanService}, {@link VoxelObjectArchiveService}.
 */
package dev.buildpali.core.platform.fabric.v1_21_1.object;
