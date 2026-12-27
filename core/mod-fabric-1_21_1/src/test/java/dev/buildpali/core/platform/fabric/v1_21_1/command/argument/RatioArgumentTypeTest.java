package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A share is 0..1, and a percentage is refused with the share it stands for. */
class RatioArgumentTypeTest {

    private static TranslatableTextContent refusal(String typed) {
        StringReader reader = new StringReader(typed);
        CommandSyntaxException e = assertThrows(CommandSyntaxException.class, () -> RatioArgumentType.ratio().parse(reader), typed);
        assertEquals(0, reader.getCursor(), "the word stays unread, so chat marks it");
        return (TranslatableTextContent) ((Text) e.getRawMessage()).getContent();
    }

    @Test
    void aShareIsRead() throws Exception {
        assertEquals(0.3, RatioArgumentType.ratio().parse(new StringReader("0.3 mask=air")));
        assertEquals(0.0, RatioArgumentType.ratio().parse(new StringReader("0")));
        assertEquals(1.0, RatioArgumentType.ratio().parse(new StringReader("1")));
    }

    @Test
    void aPercentageIsRefusedWithItsShare() {
        assertEquals("msg.arg.ratio_percent", refusal("30").getKey());
        assertArrayEquals(new Object[]{"30", "0.3"}, refusal("30").getArgs());
        assertArrayEquals(new Object[]{"12.5", "0.125"}, refusal("12.5").getArgs());
        for (String bad : new String[]{"101", "-0.1"}) assertEquals("msg.arg.ratio_range", refusal(bad).getKey());
    }

    /** The options slot beside a number takes any text: the refusal still has to be the number's. */
    @Test
    void aNumberBesideOptionsIsRefusedAsANumber() {
        var share = CommandManager.literal("flora").then(CommandManager.argument("density", RatioArgumentType.ratio())).build();
        assertEquals("msg.arg.ratio_percent",
            ((TranslatableTextContent) OptionsArgument.numberRefusal(share, "30 mask=air").getContent()).getKey());
        assertNull(OptionsArgument.numberRefusal(share, "mask=air"));
        assertNull(OptionsArgument.numberRefusal(share, "-h"));
        assertNull(OptionsArgument.numberRefusal(share, "0.3"));
        var whole = CommandManager.literal("erode").then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 5))).build();
        assertNotNull(OptionsArgument.numberRefusal(whole, "9"));
    }

    @Test
    void sharesAndPercentsConvert() {
        assertEquals("0.3", RatioArgumentType.ofPercent(30));
        assertEquals("1", RatioArgumentType.ofPercent(100));
        assertEquals("0.0001", RatioArgumentType.text(0.0001));
        assertEquals(1, RatioArgumentType.percent(0.001));
        assertEquals(0, RatioArgumentType.percent(0));
    }
}
