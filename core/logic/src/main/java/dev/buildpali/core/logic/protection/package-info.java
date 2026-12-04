/**
 * Land protection during edits: asks whether a block may be changed and skips protected blocks, counting them.
 *
 * <p>Holds only the platform-independent contract and the per-edit guard. Talking to a real protection mod is the
 * platform module's job, which implements {@link LandProtectionChecker}.
 *
 * <p>Entry points: {@link LandProtectionChecker}, {@link LandProtectionGuard}, {@link ProtectedWorldAccess}.
 */
package dev.buildpali.core.logic.protection;
