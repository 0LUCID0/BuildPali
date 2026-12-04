/**
 * Mixins the AI module needs inside Minecraft itself; registered in the AI module's mixins JSON.
 *
 * Hooks only; the work they trigger lives in the AI command support classes.
 * Entry point: {@link dev.buildpali.ai.platform.fabric.v1_21_1.mixin.WorldSetBlockStateMixin} (forgets AI-recognised objects
 * when blocks around them change).
 */
package dev.buildpali.ai.platform.fabric.v1_21_1.mixin;
