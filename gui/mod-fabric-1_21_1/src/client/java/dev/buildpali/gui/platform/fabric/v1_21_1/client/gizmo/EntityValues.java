package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The selected entity's values as the entity window shows them, read from the entity itself: the gizmo, the window and an
 * undo all change that one, so none of them can show an older value.
 *
 * @param turn    degrees about x, y and z in the gizmo rings' sense (an entity without a model: pitch, yaw, 0)
 * @param size    of a display's model along its own axes; null for any other entity
 * @param content a display's block id, item id or text; empty for any other entity
 * @param options an armor stand's switches and pose, or how a display is drawn; empty for any other entity
 */
public record EntityValues(Vec3d pos, Vector3f turn, Vector3f size, String content, NbtCompound options) {

    private static final String[] STAND_KEYS = {"ShowArms", "NoBasePlate", "Small", "Invisible", "NoGravity", "Pose"};
    private static final String[] DISPLAY_KEYS = {"billboard", "view_range", "interpolation_duration", "brightness", "alignment",
        "line_width", "shadow", "see_through", "background", "default_background"};

    public static EntityValues of(Entity e) {
        if (e instanceof DisplayEntity) {
            NbtCompound nbt = e.writeNbt(new NbtCompound());
            NbtCompound t = nbt.getCompound("transformation");
            NbtList left = t.getList("left_rotation", NbtElement.FLOAT_TYPE), size = t.getList("scale", NbtElement.FLOAT_TYPE);
            return new EntityValues(e.getPos(),
                EntityGizmoMath.turnDegrees(e.getYaw(), e.getPitch(),
                    new Quaternionf(left.getFloat(0), left.getFloat(1), left.getFloat(2), left.getFloat(3))),
                new Vector3f(size.getFloat(0), size.getFloat(1), size.getFloat(2)), content(e, nbt), only(nbt, DISPLAY_KEYS));
        }
        if (e instanceof ArmorStandEntity) {
            return new EntityValues(e.getPos(), new Vector3f(e.getPitch(), e.getYaw(), 0f), null, "",
                only(e.writeNbt(new NbtCompound()), STAND_KEYS));
        }
        return new EntityValues(e.getPos(), new Vector3f(e.getPitch(), e.getYaw(), 0f), null, "", new NbtCompound());
    }

    private static NbtCompound only(NbtCompound nbt, String[] keys) {
        NbtCompound out = new NbtCompound();
        for (String key : keys) {
            if (nbt.contains(key)) out.put(key, nbt.get(key));
        }
        return out;
    }

    private static String content(Entity e, NbtCompound nbt) {
        if (nbt.contains("block_state")) return plain(nbt.getCompound("block_state").getString("Name"));
        if (nbt.contains("item")) return plain(nbt.getCompound("item").getString("id"));
        if (!nbt.contains("text")) return "";
        Text text = Text.Serialization.fromJson(nbt.getString("text"), e.getRegistryManager());
        return text == null ? "" : text.getString();
    }

    private static String plain(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }
}
