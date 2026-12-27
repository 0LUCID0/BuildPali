package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.util.Formatting;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases.*;

/**
 * Variables in the real chat box and the editor's palette: which words are red, what completion offers after a
 * {@code $name}, and that the typed line runs with the values.
 */
public final class ChatVariableCases {

    private ChatVariableCases() {}

    private static final String[][] VARIABLES = {{"bpt_num", "3"}, {"bpt_word", "stone"}, {"bpt_dir", "north"}};

    private static final List<String> problems = new ArrayList<>();
    private static Screen before;

    private static Object field(Class<?> owner, Object of, String name) {
        try {
            var f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(of);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static TextFieldWidget box() {
        return (TextFieldWidget) field(ChatScreen.class, MC.currentScreen, "chatField");
    }

    /** The part of the chat line drawn red, as the box draws it. */
    @SuppressWarnings("unchecked")
    private static String red() {
        TextFieldWidget box = box();
        var draw = (BiFunction<String, Integer, OrderedText>) field(TextFieldWidget.class, box, "renderTextProvider");
        StringBuilder red = new StringBuilder();
        draw.apply(box.getText(), 0).accept((index, style, codePoint) -> {
            var colour = style.getColor();
            if (colour != null && colour.getRgb() == Formatting.RED.getColorValue()) red.appendCodePoint(codePoint);
            return true;
        });
        return red.toString();
    }

    /** What the chat box offers now; null while the server has not answered. */
    @SuppressWarnings("unchecked")
    private static List<String> offered() {
        var suggestor = field(ChatScreen.class, MC.currentScreen, "chatInputSuggestor");
        var pending = (CompletableFuture<Suggestions>) field(ChatInputSuggestor.class, suggestor, "pendingSuggestions");
        if (pending == null || !pending.isDone()) return null;
        return pending.join().getList().stream().map(Suggestion::getText).toList();
    }

    private static void typeLine(String line) {
        step(2, () -> box().setText(line));
    }

    private static void expectRed(String line, String red) {
        typeLine(line);
        step(1, () -> {
            String got = red();
            seen.append(" red(").append(line).append(")=[").append(got).append(']');
            if (!got.equals(red)) problems.add(line + ": red is [" + got + "], not [" + red + "]");
        });
    }

    private static void judge(String line, List<String> got, List<String> want, List<String> not) {
        seen.append(" tab(").append(line).append(")=").append(got == null ? "no answer" : got.size() > 8 ? got.subList(0, 8) + "..." : got);
        for (String w : want) {
            if (got == null || got.stream().noneMatch(s -> s.contains(w))) problems.add(line + ": does not offer " + w + " " + got);
        }
        for (String n : not) if (got != null && got.stream().anyMatch(s -> s.contains(n))) problems.add(line + ": offers " + n);
    }

    private static void expectOffer(String line, List<String> want, List<String> not, String shot) {
        typeLine(line);
        stepUntil(3, 60, () -> offered() != null);
        step(4, () -> judge(line, offered(), want, not));
        if (shot != null) step(1, () -> HarnessUi.screenshot(shot));
    }

    public static void add(List<Case> CASES) {
        CASES.add(new Case("chat.variables_shown_and_completed", 245,
            () -> { },
            () -> {
                begin();
                problems.clear();
                step(2, () -> {
                    for (String[] v : VARIABLES) AliasArgCases.run("/bp custom arguments add " + v[0] + " " + v[1]);
                    before = MC.currentScreen;
                    MC.setScreen(new ChatScreen(""));
                });
                expectRed("/bp generate sphere $bpt_word $bpt_num", "");
                expectRed("/bp edit stack $bpt_num $bpt_dir", "");
                expectRed("/bp generate sphere stone $calc($bpt_num*2+1)", "");
                expectRed("/bp generate sphere $bpt_word abc", "abc");   // the control: a wrong word is still red
                expectOffer("/bp edit set $bpt", List.of("bpt_num", "bpt_word", "bpt_dir"), List.of(), "chat-variables-pattern.png");
                expectOffer("/bp generate sphere stone $bpt", List.of("bpt_num"), List.of("bpt_word", "bpt_dir"), "chat-variables-number.png");
                expectOffer("/bp generate sphere stone $calc($bpt", List.of("bpt_num"), List.of("bpt_word"), null);
                expectOffer("/bp generate sphere $bpt_word $bpt_num ma", List.of("mask="), List.of(), "chat-variables-after.png");
                step(2, () -> MC.setScreen(before));
                step(4, () -> {
                    // the editor's palette reads the same line through its own input
                    var hint = CommandAssist.of("/bp edit stack $bpt_num ");
                    seen.append(" palette=").append(hint);
                    if (hint == null || hint.error() != null && !hint.error().isEmpty()) problems.add("palette hint " + hint);
                    String line = "/bp edit set $bpt";
                    palette = CommandAutoCompleteHelper.getSuggestions(line, line.length());
                });
                stepUntil(3, 60, () -> palette.isDone());
                step(2, () -> judge("palette", palette.isDone() ? palette.join().stream().map(s -> s.insertText).toList() : null,
                    List.of("bpt_num", "bpt_word"), List.of()));
                // sent as the chat box sends it, through the network handler
                step(2, () -> MC.player.networkHandler.sendChatCommand("bp selection pos1 $bpt_num 64 $calc($bpt_num*2+1)"));
                stepUntil(3, 60, () -> "3 64 7".equals(AliasArgCases.pos1()));
                step(2, () -> {
                    String at = AliasArgCases.pos1();
                    seen.append(" ran=").append(at);
                    if (!"3 64 7".equals(at)) problems.add("the sent line set pos1 to " + at + ", not 3 64 7");
                    for (String[] v : VARIABLES) AliasArgCases.run("/bp custom arguments delete " + v[0]);
                });
            },
            () -> { },
            MouseCases::run,
            () -> (problems.isEmpty() && !seen.toString().contains(" threw ") ? "PASS" : "FAIL " + problems) + " ||" + seen, 0));
    }

    private static CompletableFuture<List<CommandAutoCompleteHelper.SuggestionItem>> palette;
}
