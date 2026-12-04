/**
 * Server-side voxel objects: each player's recognized objects and selection, and saving or placing {@code .bpobj} archives.
 *
 * <p>The archive format itself and object recognition are core logic ({@code VoxelObjectArchiveCodec}); the
 * {@code /bp object} commands are registered in the command package. This package keeps the per-player state and file IO.
 *
 * <p>Entry points: {@link VoxelObjectSessionManager}, {@link VoxelObjectArchiveService}.
 */
package dev.buildpali.core.platform.fabric.v1_21_1.object;
