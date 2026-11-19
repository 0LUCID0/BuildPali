package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Axiom's building capabilities, toggled in the World panel. Bulldozer and Fast Place act on
 * the client's own cooldowns; Replace Mode, Tinker and Angel Placement turn clicks into
 * editor packets; Infinite Reach asks the server for a longer reach.
 */
public final class CapabilityState {

    public static boolean infiniteReach = false;
    /** Holding left-click breaks a block every tick (creative). */
    public static boolean bulldozer = false;
    /** Holding right-click places a block every tick. */
    public static boolean fastPlace = false;
    /** Right-click with a block in the air places it in front of you. */
    public static boolean angelPlacement = false;
    /** Right-click a block with a block to replace it. */
    public static boolean replaceMode = false;
    /** Right-click a block with an empty hand to turn it (sneak: flip it). */
    public static boolean tinker = false;
    /** Blocks go where you click even where vanilla refuses them (a torch on nothing). */
    public static boolean forcePlace = false;
    /** Fly through blocks (the server is told too: it checks moves). */
    public static boolean noClip = false;
    /** Pressure plates, tripwires and trampling ignore you (server-side). */
    public static boolean phantom = false;
    /** Your own placing and breaking sets off no updates (server-side). */
    public static boolean noUpdates = false;

    /** How far in front of the eye an angel block goes. */
    public static final double ANGEL_DISTANCE = 4;

    private CapabilityState() {}

    public static void setNoClip(boolean on) {
        noClip = on;
        GuiEditorPackets.capFlag("no_clip", on);
    }

    public static void setPhantom(boolean on) {
        phantom = on;
        GuiEditorPackets.capFlag("phantom", on);
    }

    public static void setNoUpdates(boolean on) {
        noUpdates = on;
        GuiEditorPackets.capFlag("no_updates", on);
    }

    public static void setInfiniteReach(boolean on) {
        infiniteReach = on;
        GuiEditorPackets.capReach(on);
    }

    /** Resets all client-side capability flags (e.g. on server disconnect). */
    public static void resetAll() {
        infiniteReach = false;
        bulldozer = false;
        fastPlace = false;
        angelPlacement = false;
        replaceMode = false;
        tinker = false;
        forcePlace = false;
        noClip = false;
        phantom = false;
        noUpdates = false;
    }

    /** Where Angel Placement would put a block now, or null (not on, not holding a block, or aiming at a block). */
    public static BlockPos angelTarget() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!angelPlacement || mc.player == null || !mc.player.isCreative()) return null;
        if (!(mc.player.getMainHandStack().getItem() instanceof BlockItem)) return null;
        if (mc.crosshairTarget != null && mc.crosshairTarget.getType() == HitResult.Type.BLOCK) return null;
        Vec3d at = mc.player.getEyePos().add(mc.player.getRotationVec(1f).multiply(ANGEL_DISTANCE));
        return BlockPos.ofFloored(at);
    }
}
