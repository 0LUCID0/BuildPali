package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The command block's detail screen: the deep chamber with the command block, the server's number rules as boxes
 * (command chain length, fork count, block modification limit, the nether portal delays) and, under the scene, a lever
 * for each of its on/off rules (command output and feedback, logs, debug info, messages, sounds...).
 */
public final class ServerDetail extends DetailScreen {

    /** A row: the rule's name on a line (it has the screen's width), its box under it with ▼ and ▲ beside. */
    private static final int H = 196, ROW = 26, TOP = 58, BOX_X = 46, BOX_W = 44;
    private static final String[] NUMBERS = {"maxCommandChainLength", "maxCommandForkCount", "commandModificationBlockLimit",
        "playersNetherPortalDefaultDelay", "playersNetherPortalCreativeDelay"};
    private static final List<Plate> PLATES;

    static {
        var plates = new java.util.ArrayList<Plate>();
        for (int i = 0; i < NUMBERS.length; i++) {
            plates.add(new Plate(NUMBERS[i], BOX_X, TOP + i * ROW + 11, BOX_W, NUMBERS[i], 1_000_000, 1, "", true));
        }
        PLATES = List.copyOf(plates);
    }

    private static final List<String> LEVERS = List.of("commandBlockOutput", "sendCommandFeedback", "logAdminCommands",
        "reducedDebugInfo", "announceAdvancements", "showDeathMessages", "globalSoundEvents", "spectatorsGenerateChunks",
        "disableElytraMovementCheck");
    private static final Identifier CMD = Identifier.of("buildpali", "textures/gui/world_slice/server_on.png");

    public ServerDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                        BiConsumer<String, String> setValue, Runnable onBack) {
        super(ruleNumber, ruleOn, setValue, onBack);
    }

    @Override
    protected int sceneHeight() {
        return H;
    }

    @Override
    protected String titleKey() {
        return "gui.panel.world.slice.server";
    }

    @Override
    protected List<Plate> plates() {
        return PLATES;
    }

    @Override
    protected List<Toggle> toggles() {
        return List.of();
    }

    @Override
    protected List<String> leverRules() {
        return LEVERS;
    }

    @Override
    protected void paintScene(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var font = MinecraftClient.getInstance().textRenderer;
        // deepslate, the chamber, the command block three times its size
        for (int r = HEADER; r < H; r++) ctx.fill(bx, by + r, bx + W, by + r + 1, (r % 3 == 0) ? 0xFF404046 : 0xFF4A4A50);
        ctx.fill(bx + 40, by + HEADER + 3, bx + W - 40, by + HEADER + 39, 0xFF1C1C22);
        ctx.drawTexture(CMD, bx + W / 2 - 18, by + HEADER + 6, 36, 30, 0, 0, 12, 10, 12, 10);
        // the number rules, a row each on a dark panel
        ctx.fill(bx + 4, by + TOP - 4, bx + W - 4, by + TOP + NUMBERS.length * ROW, 0xEE18181E);
        for (int i = 0; i < NUMBERS.length; i++) {
            ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule." + NUMBERS[i]).getString(), W - 16),
                bx + 8, by + TOP + i * ROW, 0xFFDCDCE8, false);
        }
    }
}
