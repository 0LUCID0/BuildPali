package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.ArrayList;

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
        var plates = new ArrayList<Plate>();
        for (int i = 0; i < NUMBERS.length; i++) {
            plates.add(new Plate(NUMBERS[i], BOX_X, TOP + i * ROW + 11, BOX_W, NUMBERS[i], 1_000_000, 1, "", true));
        }
        PLATES = List.copyOf(plates);
    }

    private static final List<String> LEVERS = List.of("commandBlockOutput", "sendCommandFeedback", "logAdminCommands",
        "reducedDebugInfo", "announceAdvancements", "showDeathMessages", "globalSoundEvents", "spectatorsGenerateChunks",
        "disableElytraMovementCheck");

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
        // deepslate, and a run of command blocks as the game draws them: an impulse block, then chain blocks (how
        // long such a run may be is the first number below), each twice its size
        for (int r = HEADER; r < H; r += GameArt.B) {   // the chamber's deepslate wall (the back layer, darker)
            for (int c = 0; c * GameArt.B < W; c++) {
                int w = Math.min(GameArt.B, W - c * GameArt.B), h = Math.min(GameArt.B, H - r);
                GameArt.texture(ctx, "block/deepslate", bx + c * GameArt.B, by + r, w, h, 0, 0, w, h, 16, 16, new float[]{0.42f, 0.42f, 0.42f});
            }
        }
        ctx.fill(bx + 6, by + HEADER + 3, bx + W - 6, by + HEADER + 41, 0x9918181E);
        String[] run = {"command_block_front", "chain_command_block_front", "chain_command_block_front"};
        for (int i = 0; i < run.length; i++) {
            int x = bx + 12 + i * 40;
            drawBlock(ctx, run[i], x, by + HEADER + 6, 32);
            if (i > 0) ctx.drawText(font, "▶", x - 7, by + HEADER + 18, 0xFFC8C8D2, false);
        }
        // the number rules, a row each on a dark panel
        ctx.fill(bx + 4, by + TOP - 4, bx + W - 4, by + TOP + NUMBERS.length * ROW, 0xEE18181E);
        for (int i = 0; i < NUMBERS.length; i++) {
            ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule." + NUMBERS[i]).getString(), W - 16),
                bx + 8, by + TOP + i * ROW, 0xFFDCDCE8, false);
        }
    }
}
