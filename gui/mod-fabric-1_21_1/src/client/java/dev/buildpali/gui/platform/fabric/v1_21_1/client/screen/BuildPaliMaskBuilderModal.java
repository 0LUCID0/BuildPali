package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MaskRecipe;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Putting a mask together from conditions instead of typing it: groups of conditions, a block matching when all of any
 * one group's hold. Each condition is picked from a row of buttons (on top of, touching, height, slope, sees the sky...),
 * its blocks and numbers typed in its row, and "not" turns it round. The mask text it makes shows as it changes, with
 * whether the server reads it; Apply hands that text back to the field it was opened from. Opened with that field's
 * text, read into conditions (what it has no form for stays as text).
 */
public final class BuildPaliMaskBuilderModal {

    private final Consumer<String> onApply;
    private final Runnable onClose;
    private final MaskRecipe recipe;

    private FlowLayout groupsBox;
    private LabelComponent textLabel;
    private LabelComponent statusLabel;

    /** The kinds in the order their buttons show, with their icons. */
    private static final MaskRecipe.Kind[] KINDS = {
        MaskRecipe.Kind.BLOCK, MaskRecipe.Kind.ON_TOP_OF, MaskRecipe.Kind.UNDER, MaskRecipe.Kind.TOUCHING,
        MaskRecipe.Kind.BESIDE, MaskRecipe.Kind.HEIGHT, MaskRecipe.Kind.ANGLE, MaskRecipe.Kind.SURFACE,
        MaskRecipe.Kind.IN_SELECTION, MaskRecipe.Kind.SEES_SKY, MaskRecipe.Kind.BIOME, MaskRecipe.Kind.RANDOM,
        MaskRecipe.Kind.TEXT
    };

    private static Identifier icon(MaskRecipe.Kind k) {
        switch (k) {
            case BLOCK: return GuiIconResources.MATERIAL;
            case ON_TOP_OF: return GuiIconResources.ARROW_UP;
            case UNDER: return GuiIconResources.ARROW_DOWN;
            case TOUCHING: return GuiIconResources.FACES;
            case BESIDE: return GuiIconResources.WALL;
            case HEIGHT: return GuiIconResources.AXIS_Y;
            case ANGLE: return GuiIconResources.WEDGE;
            case SURFACE: return GuiIconResources.SURFACE;
            case IN_SELECTION: return GuiIconResources.REGION;
            case SEES_SKY: return GuiIconResources.SUN;
            case BIOME: return GuiIconResources.BIOME;
            case RANDOM: return GuiIconResources.SCATTER;
            default: return GuiIconResources.CODE;
        }
    }

    private static String key(MaskRecipe.Kind k) {
        return "gui.mask_builder.kind." + k.name().toLowerCase(java.util.Locale.ROOT);
    }

    public BuildPaliMaskBuilderModal(String initial, Consumer<String> onApply, Runnable onClose) {
        this.onApply = onApply;
        this.onClose = onClose;
        this.recipe = MaskRecipe.parse(initial);
        if (recipe.groups.isEmpty()) recipe.groups.add(new ArrayList<MaskRecipe.Cond>());
    }

    public FlowLayout buildModal() {
        FlowLayout overlay = ModalChrome.backdrop(this::closeModal);
        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.autoCard(0.8, 0.85, 460, 760, 360, 640));
        card.child(ModalChrome.headerBlock(Text.translatable("gui.mask_builder.title"), null, "mask_builder.close", this::closeModal));

        FlowLayout middle = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        middle.gap(ModalChrome.CARD_GAP);
        middle.child(muted(Text.translatable("gui.mask_builder.desc").getString()));
        // the mask text it makes, and whether the server reads it
        FlowLayout out = ModalChrome.insetBox();
        textLabel = Components.label(Text.literal(""));
        textLabel.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        textLabel.horizontalSizing(Sizing.fill(100));
        out.child(textLabel);
        statusLabel = Components.label(Text.literal(""));
        statusLabel.horizontalSizing(Sizing.fill(100));
        out.child(statusLabel);
        middle.child(out);
        groupsBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        groupsBox.gap(ModalChrome.CARD_GAP);
        middle.child(groupsBox);
        card.child(middle);

        FlowLayout actions = ModalChrome.footer();
        actions.child(w(ModalChrome.neutralButton(Text.translatable("gui.modal.cancel"), "mask_builder.cancel", b -> closeModal())));
        actions.child(w(ModalChrome.primaryButton(Text.translatable("gui.mask_builder.apply"), "mask_builder.apply", b -> apply())));
        card.child(actions);
        AdaptiveContainer.scrollMiddle(card);
        ModalChrome.bindEscape(card, this::closeModal);
        overlay.child(card);
        rebuildGroups();
        return overlay;
    }

    private static LabelComponent muted(String s) {
        LabelComponent l = Components.label(Text.literal(s));
        l.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        l.horizontalSizing(Sizing.fill(100));
        return l;
    }

    /** The groups and their conditions laid out again (after one is added or removed). */
    private void rebuildGroups() {
        groupsBox.clearChildren();
        for (int gi = 0; gi < recipe.groups.size(); gi++) {
            if (gi > 0) groupsBox.child(muted(Text.translatable("gui.mask_builder.or").getString()));
            groupsBox.child(groupCard(gi));
        }
        groupsBox.child(w(ModalChrome.neutralButton(Text.translatable("gui.mask_builder.add_group"), "mask_builder.add_group", b -> {
            recipe.groups.add(new ArrayList<MaskRecipe.Cond>());
            rebuildGroups();
        })));
        refreshText();
    }

    private FlowLayout groupCard(int gi) {
        List<MaskRecipe.Cond> g = recipe.groups.get(gi);
        FlowLayout card = ModalChrome.sectionCard();
        FlowLayout head = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        head.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent title = Components.label(Text.translatable("gui.mask_builder.group", gi + 1));
        title.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        title.horizontalSizing(Sizing.expand());
        head.child(title);
        if (recipe.groups.size() > 1) {
            head.child(w(BPViewBuilder.squareIconBtn(GuiIconResources.CLEAR, 18, "mask_builder.group." + gi + ".remove",
                Text.translatable("gui.mask_builder.remove_group"), b -> {
                    recipe.groups.remove(gi);
                    rebuildGroups();
                })));
        }
        card.child(head);
        if (g.isEmpty()) card.child(muted(Text.translatable("gui.mask_builder.empty_group").getString()));
        for (int ci = 0; ci < g.size(); ci++) card.child(condRow(g, ci, gi));
        // add a condition: one button for each kind (the tooltip says what it tests)
        card.child(muted(Text.translatable("gui.mask_builder.add").getString()));
        FlowLayout kinds = BPViewBuilder.iconGrid(3);
        for (MaskRecipe.Kind k : KINDS) {
            kinds.child(w(BPViewBuilder.squareIconBtn(icon(k), 22, "mask_builder.group." + gi + ".add." + k.name().toLowerCase(java.util.Locale.ROOT),
                Text.translatable(key(k) + ".tip"), b -> {
                    g.add(new MaskRecipe.Cond(k));
                    rebuildGroups();
                })));
        }
        card.child(kinds);
        return card;
    }

    private FlowLayout condRow(List<MaskRecipe.Cond> g, int ci, int gi) {
        MaskRecipe.Cond c = g.get(ci);
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        row.padding(Insets.vertical(1));
        String id = "mask_builder.group." + gi + ".cond." + ci;
        row.child(w(BPViewBuilder.squareToggleBtn(GuiIconResources.SWAP, 20, id + ".not",
            Text.translatable("gui.mask_builder.not"), () -> c.not, b -> {
                c.not = !c.not;
                rebuildGroups();
            })));
        LabelComponent name = Components.label(Text.translatable(key(c.kind)));
        name.color(Color.ofArgb(EditorStyle.get(c.not ? Token.ACCENT : Token.TEXT)));
        name.margins(Insets.top(6));
        row.child(name);
        if (c.hasWhat()) {
            TextBoxComponent box = Components.textBox(Sizing.fixed(c.kind == MaskRecipe.Kind.TEXT ? 200 : 140), c.what);
            box.setMaxLength(512);
            box.onChanged().subscribe(v -> {
                c.what = v;
                refreshText();
            });
            row.child(w(box));
        }
        int nums = c.numbers();
        if (nums >= 1) row.child(w(numberBox(c.a, v -> c.a = v)));
        if (nums >= 2) {
            LabelComponent to = Components.label(Text.literal("~"));
            to.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            to.margins(Insets.top(6));
            row.child(to);
            row.child(w(numberBox(c.b, v -> c.b = v)));
        }
        row.child(w(BPViewBuilder.squareIconBtn(GuiIconResources.CLEAR, 20, id + ".remove",
            Text.translatable("gui.mask_builder.remove"), b -> {
                g.remove(ci);
                rebuildGroups();
            })));
        return row;
    }

    private TextBoxComponent numberBox(int value, java.util.function.IntConsumer set) {
        TextBoxComponent box = Components.textBox(Sizing.fixed(44), String.valueOf(value));
        box.setMaxLength(6);
        box.onChanged().subscribe(v -> {
            try {
                set.accept(Integer.parseInt(v.trim()));
            } catch (NumberFormatException ignored) {
                // a half-typed number keeps the last one
            }
            refreshText();
        });
        return box;
    }

    /** The mask text and whether the server's parser takes it. */
    private void refreshText() {
        String text = recipe.text();
        textLabel.text(Text.literal(text.isEmpty() ? Text.translatable("gui.mask_builder.everything").getString() : text));
        String status;
        int color;
        try {
            dev.buildpali.core.logic.edit.mask.MaskParser.parse(text);
            status = Text.translatable("gui.mask_builder.ok").getString();
            color = EditorStyle.semanticSuccessText();
        } catch (RuntimeException e) {
            status = Text.translatable("gui.mask_builder.bad", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()).getString();
            color = EditorStyle.semanticDangerText();
        } catch (Throwable t) {   // no block registry on this side: cannot tell here
            status = Text.translatable("gui.mask_builder.unchecked").getString();
            color = EditorStyle.get(Token.TEXT_MUTED);
        }
        statusLabel.text(Text.literal(status));
        statusLabel.color(Color.ofArgb(color));
    }

    private void apply() {
        if (onApply != null) onApply.accept(recipe.text());
        closeModal();
    }

    public void closeModal() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
        if (onClose != null) onClose.run();
    }
}
