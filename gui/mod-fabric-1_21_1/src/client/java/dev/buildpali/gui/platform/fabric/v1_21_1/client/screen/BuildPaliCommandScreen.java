package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ToolPresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.Text;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.validation.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.component.ValidatedTextBoxComponent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.CommandPresetStore.PresetData;

/**
 * External GUI-library based editor screen.
 * Uses owo-lib instead of vanilla-only widgets.
 */
public class BuildPaliCommandScreen extends BaseOwoScreen<FlowLayout> {

    private static final int RECENT_LIMIT = 6;
    private static final String[] BLOCK_CHOICES = {"stone", "dirt", "grass_block", "stone_bricks"};
    private static final int[] RADIUS_CHOICES = {3, 5, 8, 12};
    private static final String[] BIOME_CHOICES = {"minecraft:plains", "minecraft:forest", "minecraft:desert", "minecraft:badlands"};
    private static final ArrayDeque<String> RECENT_COMMANDS = new ArrayDeque<String>();
    private static final List<String> FAVORITES = Arrays.asList(
        "edit set stone",
        "edit smooth 2",
        "brush apply",
        "history undo",
        "gen tree oak"
    );

    private static final List<PaletteEntry> PALETTE = Arrays.asList(
        entry("edit set stone", "edit", "build"),
        entry("edit replace stone dirt", "edit", "build"),
        entry("edit smooth 2", "edit", "terrain"),
        entry("edit mask >air", "edit", "mask"),
        entry("edit count stone", "edit", "region"),
        entry("brush sphere stone 5", "brush", "terrain"),
        entry("brush erosion 4", "brush", "terrain"),
        entry("brush apply", "brush", "terrain"),
        entry("gen tree oak", "gen", "generate"),
        entry("gen caves 0.55", "gen", "generate"),
        entry("gen generatebiome minecraft:plains", "gen", "biome"),
        entry("clip copy", "clip", "clipboard"),
        entry("clip paste", "clip", "clipboard"),
        entry("history undo", "history", "history"),
        entry("history redo", "history", "history"),
        entry("tool selwand", "tool", "selection"),
        entry("sel info", "sel", "selection"),
        entry("nav unstuck", "nav", "navigation"),
        entry("ai status", "ai", "ai"),
        entry("ai history list", "ai", "ai"),
        entry("ai history undo", "ai", "history"),
        entry("ai history redo", "ai", "history"),
        entry("ai config", "ai", "config"),
        entry("ai config useLocal true", "ai", "config"),
        entry("ai config autoExecute true", "ai", "config"),
        entry("ai config chainOfThought true", "ai", "config"),
        entry("ai config fewShot true", "ai", "config"),
        entry("ai plan start build a medieval tower", "ai", "plan"),
        entry("ai plan status", "ai", "plan"),
        entry("ai plan next", "ai", "plan"),
        entry("ai plan execute", "ai", "plan"),
        entry("ai plan finalize", "ai", "plan"),
        entry("ai plan refine improve symmetry", "ai", "plan"),
        entry("ai approve", "ai", "agent"),
        entry("ai reject", "ai", "agent"),
        entry("ai strategy status", "ai", "strategy"),
        entry("ai strategy preset balanced", "ai", "strategy"),
        entry("ai strategy preset conservative", "ai", "strategy"),
        entry("ai strategy preset aggressive", "ai", "strategy"),
        entry("ai strategy compare", "ai", "strategy"),
        entry("ai strategy reset", "ai", "strategy"),
        entry("terrain brush smooth 5 0.5", "terrain", "brush"),
        entry("terrain brush erode 6 0.4", "terrain", "brush"),
        entry("terrain brush raise 5 0.6", "terrain", "brush"),
        entry("terrain brush lower 5 0.4", "terrain", "brush"),
        entry("terrain apply", "terrain", "brush"),
        entry("terrain generate perlin 32", "terrain", "generate"),
        entry("terrain generate simplex 32", "terrain", "generate"),
        entry("terrain generate flat 24", "terrain", "generate"),
        entry("schem save quick", "3dio", "schem"),
        entry("schem load quick", "3dio", "schem"),
        entry("schem list", "3dio", "schem"),
        entry("schem delete quick", "3dio", "schem")
    );

    private final String activeFilter;
    private String searchQuery;
    private String selectedBlock;
    private int selectedRadius;
    private String selectedBiome;
    private String lastExecutionMessage = "idle";
    private String lastExecutedCommand = "";
    private String lastFailedCommand = "";
    private final PresetData presets;
    private FlowLayout searchResultsContainer;

    public BuildPaliCommandScreen() {
        this("all", "", "stone", 5, "minecraft:plains");
    }

    public BuildPaliCommandScreen(net.minecraft.client.gui.screen.Screen parentScreen) {
        this("all", "", "stone", 5, "minecraft:plains");
    }

    public BuildPaliCommandScreen(String activeFilter) {
        this(activeFilter, "", "stone", 5, "minecraft:plains");
    }

    public BuildPaliCommandScreen(String activeFilter, String searchQuery, String selectedBlock, int selectedRadius, String selectedBiome) {
        this.activeFilter = activeFilter == null ? "all" : activeFilter;
        this.searchQuery = searchQuery == null ? "" : searchQuery;
        this.selectedBlock = selectedBlock == null || selectedBlock.isEmpty() ? "stone" : selectedBlock;
        this.selectedRadius = selectedRadius <= 0 ? 5 : selectedRadius;
        this.selectedBiome = selectedBiome == null || selectedBiome.isEmpty() ? "minecraft:plains" : selectedBiome;
        this.presets = PresetData.defaults();
    }

    @Override
    protected OwoUIAdapter<FlowLayout> createAdapter() {
        return OwoUIAdapter.create(this, Containers::verticalFlow);
    }

    @Override
    protected void build(FlowLayout root) {
        loadPresetsIfPossible();
        root.padding(Insets.of(8));
        root.gap(6);

        root.child(Components.label(Text.literal("BuildPali AXIOM UI (owo-lib)")));
        root.child(Components.label(Text.literal("AXIOM-style command deck + palette (non-vanilla UI)")));
        root.child(Components.label(Text.literal("Palette filter: " + this.activeFilter)));
        root.child(Components.label(Text.literal("Search: " + (this.searchQuery.isEmpty() ? "(none)" : this.searchQuery))));
        root.child(buildExecutionStatusRow());
        root.child(Components.label(Text.literal("Form: block=" + this.selectedBlock + ", radius=" + this.selectedRadius + ", biome=" + this.selectedBiome)));

        root.child(buildSearchInputRow());
        root.child(buildParameterInputRow());
        root.child(buildValidationStatusRow());
        root.child(buildParameterActionsRow());
        root.child(buildGeneratedWorkflowRow());
        root.child(buildBlockChooserRow());
        root.child(buildRadiusChooserRow());
        root.child(buildBiomeChooserRow());

        root.child(buildFilterRow());
        this.searchResultsContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        root.child(this.searchResultsContainer);
        refreshSearchResultsRow();
        root.child(buildFavoritesRow());

        // Core /bp categories
        root.child(actionRow("Selection", "bp sel ", "sel wand", "sel info", "sel clear"));
        root.child(actionRow("Edit", "bp edit ", "edit set stone", "edit replace stone dirt", "edit smooth 2"));
        root.child(actionRow("Shape", "bp shape ", "shape sphere stone 5", "shape cyl stone 5 8", "shape line stone"));
        root.child(actionRow("Brush", "bp brush ", "brush sphere stone 5", "brush smooth 4", "brush apply"));
        root.child(actionRow("Generate", "bp gen ", "gen tree oak", "gen ore iron_ore 6 12", "gen noise perlin 1.00"));
        root.child(actionRow("Clipboard", "bp clip ", "clip copy", "clip paste", "clip clear"));
        root.child(actionRow("History", "bp history ", "history undo", "history redo", "history clear"));
        root.child(actionRow("Tool", "bp tool ", "tool repeater", "tool selwand", "tool none"));
        root.child(actionRow("Schematic", "bp schem ", "schem list", "schem snapshot quick", "schem restore quick"));
        root.child(actionRow("System", "bp sys ", "sys gui", "sys menu", "sys gui"));
        root.child(actionRow("Navigation", "bp nav ", "nav up 5", "nav ceil", "nav unstuck"));
        root.child(actionRow("Jobs", "bp job ", "job list", "job pause", "job resume"));
        root.child(actionRow("Macro", "bp macro ", "macro list", "macro play quick", "macro stop"));
        root.child(actionRow("Args", "bp args ", "args list", "args add speed 2", "args clear"));
        root.child(actionRow("Utility", "bp util ", "util area", "util count stone", "util distr"));

        // AXIOM-level editor workflows (Axiom/Bedrock style)
        root.child(actionRow("Operations", "bp edit ", "edit overlay grass_block", "edit walls stone_bricks", "edit stack 3 north"));
        root.child(actionRow("Pattern", "bp edit ", "edit set 70%stone,30%cobblestone", "edit set stone,dirt,andesite", "edit replace stone granite"));
        root.child(actionRow("Brush Workflow", "bp brush ", "brush sphere stone 5", "brush erosion 4", "brush apply"));
        root.child(actionRow("Generate Workflow", "bp gen ", "gen tree oak", "gen caves 0.55", "gen ore iron_ore 8 16"));
        root.child(actionRow("Mask & Region", "bp edit ", "edit mask >air", "edit count stone", "edit distr"));
        root.child(actionRow("Biome", "bp gen ", "gen generatebiome minecraft:plains", "gen generatebiome minecraft:forest", "gen generatebiome minecraft:desert"));
        root.child(actionRow("AI Workflow", "bp ai ", "ai status", "ai chat build a small tower", "ai history list"));
        root.child(actionRow("AI History", "bp ai ", "ai history undo", "ai history redo", "ai history clear"));
        root.child(actionRow("AI Plan", "bp ai ", "ai plan start build a tower", "ai plan next", "ai plan execute"));
        root.child(actionRow("AI Plan Ctrl", "bp ai ", "ai plan status", "ai plan refine improve symmetry", "ai plan finalize"));
        root.child(actionRow("AI Config", "bp ai ", "ai config autoExecute true", "ai config useLocal false", "ai config chainOfThought true"));
        root.child(actionRow("AI Strategy", "bp ai ", "ai strategy status", "ai strategy preset balanced", "ai strategy compare"));
        root.child(actionRow("AI Strategy+", "bp ai ", "ai strategy preset conservative", "ai strategy preset aggressive", "ai strategy reset"));
        root.child(actionRow("AI Agent", "bp ai ", "ai agent build a medieval tower", "ai approve", "ai reject"));
        root.child(actionRow("Terrain Brush", "bp terrain ", "terrain brush smooth 5 0.5", "terrain brush erode 6 0.4", "terrain brush raise 5 0.6"));
        root.child(actionRow("Terrain Gen", "bp terrain ", "terrain generate perlin 32", "terrain generate simplex 32", "terrain apply"));
        root.child(actionRow("3DIO Schem", "bp schem ", "schem list", "schem save quick", "schem load quick"));

        root.child(buildUserPresetsRow());
        root.child(buildScenarioRow());
        root.child(buildRecentRow());

        // Module command prefixes (if registered by other modules)
        FlowLayout modulePaletteRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modulePaletteRow.gap(4);
        add(modulePaletteRow, Components.button(Text.literal("Terrain Palette"), button -> openCommandPalette("bp terrain ")));
        add(modulePaletteRow, Components.button(Text.literal("AI Palette"), button -> openCommandPalette("bp ai ")));
        add(modulePaletteRow, Components.button(Text.literal("3DIO Palette"), button -> openCommandPalette("bp 3dio ")));
        root.child(modulePaletteRow);

        FlowLayout paletteRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        paletteRow.gap(4);
        add(paletteRow, Components.button(Text.literal("Global Command Palette"), button -> openCommandPalette("bp ")));
        add(paletteRow, Components.button(Text.literal("Close"), button -> this.close()));
        root.child(paletteRow);
        UIButtonStyler.apply(root);
    }

    /**
     * owo-lib 0.12.x에서 ButtonComponent/TextBoxComponent/SliderComponent 등은
     * Minecraft 기본 위젯을 상속하며 Component 인터페이스는 Mixin으로 런타임에 추가됨.
     * 컴파일 타임에 FlowLayout.child(Component) 호출을 위해 캐스트 헬퍼 사용.
     */
    private static FlowLayout add(FlowLayout container, Object widget) {
        return container.child((Component) widget);
    }

    private FlowLayout actionRow(String category, String palettePrefix, String cmd1, String cmd2, String cmd3) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal(category), button -> openCommandPalette(palettePrefix)));
        add(row, Components.button(Text.literal(cmd1), button -> sendBpCommand(cmd1)));
        add(row, Components.button(Text.literal(cmd2), button -> sendBpCommand(cmd2)));
        add(row, Components.button(Text.literal(cmd3), button -> sendBpCommand(cmd3)));
        return row;
    }

    private FlowLayout buildRecentRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Recent"), button -> openCommandPalette("bp ")));

        List<String> snapshot = new ArrayList<String>(RECENT_COMMANDS);
        if (snapshot.isEmpty()) {
            add(row, Components.button(Text.literal("(empty)"), button -> openCommandPalette("bp ")));
            return row;
        }

        int count = 0;
        for (String cmd : snapshot) {
            if (count >= 3) break;
            add(row, Components.button(Text.literal(cmd), button -> sendBpCommand(cmd)));
            count++;
        }
        return row;
    }

    private FlowLayout buildFilterRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Filter"), button -> openCommandPalette("bp ")));
        add(row, Components.button(Text.literal("all"), button -> reopenWithFilter("all")));
        add(row, Components.button(Text.literal("build"), button -> reopenWithFilter("build")));
        add(row, Components.button(Text.literal("terrain"), button -> reopenWithFilter("terrain")));
        add(row, Components.button(Text.literal("biome"), button -> reopenWithFilter("biome")));
        add(row, Components.button(Text.literal("ai"), button -> reopenWithFilter("ai")));
        add(row, Components.button(Text.literal("3dio"), button -> reopenWithFilter("3dio")));
        add(row, Components.button(Text.literal("schem"), button -> reopenWithFilter("schem")));
        add(row, Components.button(Text.literal("history"), button -> reopenWithFilter("history")));
        add(row, Components.button(Text.literal("mask"), button -> reopenWithFilter("mask")));
        add(row, Components.button(Text.literal("strategy"), button -> reopenWithFilter("strategy")));
        return row;
    }

    private FlowLayout buildSearchInputRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Search Box"), button -> openCommandPalette("bp ")));

        TextBoxComponent searchBox = Components.textBox(Sizing.fixed(220), this.searchQuery);
        searchBox.onChanged().subscribe(value -> updateSearchQuery(value));
        add(row, searchBox);

        add(row, Components.button(Text.literal("Clear Query"), button -> reopenWithState(this.activeFilter, "", this.selectedBlock, this.selectedRadius, this.selectedBiome)));
        return row;
    }

    private FlowLayout buildExecutionStatusRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Execution"), button -> openCommandPalette("bp ")));
        add(row, Components.button(Text.literal(this.lastExecutionMessage), button -> openCommandPalette("bp ")));
        add(row, Components.button(Text.literal("Retry Last"), button -> retryLastCommand()));
        add(row, Components.button(Text.literal("Retry Failed"), button -> retryFailedCommand()));
        return row;
    }

    private FlowLayout buildParameterActionsRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Form Actions"), button -> openCommandPalette("bp ")));
        add(row, Components.button(Text.translatable("gui.button.set"), button -> sendBpCommand(buildSetCommand())));
        add(row, Components.button(Text.literal("Sphere Brush"), button -> sendBpCommand(buildSphereBrushCommand())));
        add(row, Components.button(Text.literal("Smooth"), button -> sendBpCommand(buildSmoothCommand())));
        add(row, Components.button(Text.literal("Biome"), button -> sendBpCommand(buildBiomeCommand())));
        return row;
    }

    private FlowLayout buildValidationStatusRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Validation"), button -> openCommandPalette("bp ")));

        // 폼 전체 검증
        FormInputValidator.FormValidationResult validation =
            FormInputValidator.validateForm(this.selectedBlock, this.selectedBiome, this.selectedRadius);

        // 상태 표시
        if (validation.isValid()) {
            row.child(Components.label(Text.literal("[OK] all inputs are valid")));
        } else {
            // 오류/경고 개수 표시
            if (validation.hasErrors()) {
                row.child(Components.label(Text.literal("[ERR] " + validation.getErrorCount() + " errors")));
            }
            if (validation.getWarningCount() > 0) {
                row.child(Components.label(Text.literal("[WARN] " + validation.getWarningCount() + " warnings")));
            }
        }

        // 각 필드 상태 표시
        add(row, Components.button(Text.literal("Block: " +
            (validation.block.valid ? "OK" : validation.block.type == FormInputValidator.ValidationResult.Type.ERROR ? "ERR" : "WARN")),
            button -> {
                if (!validation.block.valid && validation.block.suggestion != null) {
                    this.selectedBlock = validation.block.suggestion;
                    saveFormState();
                }
            }));

        add(row, Components.button(Text.literal("Biome: " +
            (validation.biome.valid ? "OK" : validation.biome.type == FormInputValidator.ValidationResult.Type.ERROR ? "ERR" : "WARN")),
            button -> {
                if (!validation.biome.valid && validation.biome.suggestion != null) {
                    this.selectedBiome = validation.biome.suggestion;
                    saveFormState();
                }
            }));

        add(row, Components.button(Text.literal("Radius: " +
            (validation.radius.valid ? "OK" : validation.radius.type == FormInputValidator.ValidationResult.Type.ERROR ? "ERR" : "WARN")),
            button -> {
                if (!validation.radius.valid && validation.radius.suggestion != null) {
                    try {
                        this.selectedRadius = Integer.parseInt(validation.radius.suggestion);
                        saveFormState();
                    } catch (NumberFormatException e) {
                        // ignore
                    }
                }
            }));

        return row;
    }

    private FlowLayout buildParameterInputRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Form Inputs"), button -> openCommandPalette("bp ")));

        // ===== Block Input with Validation & Autocomplete =====
        ValidatedTextBoxComponent blockBox = ValidatedTextBoxComponent.forBlock(Sizing.fixed(130));
        blockBox.setText(this.selectedBlock);
        blockBox.setupAutoValidation();
        blockBox.onChanged().subscribe(value -> {
            // Get autocomplete suggestion
            String suggested = BlockAutocomplete.suggest(value).length > 0
                ? BlockAutocomplete.suggest(value)[0]
                : value;

            // Run validation
            FormInputValidator.ValidationResult validation = FormInputValidator.validateBlock(value);

            // Auto-correct namespace format
            String corrected = validation.valid
                ? value
                : BlockValidator.normalize(value);

            this.selectedBlock = sanitizeToken(corrected, "stone");

            // Show validation feedback
            if (!validation.valid && this.client != null && this.client.player != null) {
                this.client.player.sendMessage(
                    Text.literal("[Block] " + validation.errorMessage + " -> " + validation.suggestion),
                    true
                );
            }

            saveFormState();
        });
        add(row, blockBox);

        DiscreteSliderComponent radiusSlider = Components.discreteSlider(Sizing.fixed(140), 1, 20)
            .setFromDiscreteValue(this.selectedRadius)
            .decimalPlaces(0);
        radiusSlider.message(value -> Text.literal("r=" + value));
        radiusSlider.onChanged().subscribe(value -> {
            this.selectedRadius = Math.max(1, FormInputValidator.autocorrectRadius((int) Math.round(value)));
            saveFormState();
        });
        add(row, radiusSlider);

        // ===== Biome Input with Validation & Autocomplete =====
        ValidatedTextBoxComponent biomeBox = ValidatedTextBoxComponent.forBiome(Sizing.fixed(180));
        biomeBox.setText(this.selectedBiome);
        biomeBox.setupAutoValidation();
        biomeBox.onChanged().subscribe(value -> {
            // Get autocomplete suggestion
            String suggested = BiomeAutocomplete.suggest(value).length > 0
                ? BiomeAutocomplete.suggest(value)[0]
                : value;

            // Run validation
            FormInputValidator.ValidationResult validation = FormInputValidator.validateBiome(value);

            // Auto-correct namespace format
            String corrected = validation.valid
                ? value
                : BiomeValidator.normalize(value);

            this.selectedBiome = sanitizeToken(corrected, "minecraft:plains");

            // Show validation feedback
            if (!validation.valid && this.client != null && this.client.player != null) {
                this.client.player.sendMessage(
                    Text.literal("[Biome] " + validation.errorMessage + " -> " + validation.suggestion),
                    true
                );
            }

            saveFormState();
        });
        add(row, biomeBox);

        add(row, Components.button(Text.literal("Apply"), button -> {
            // Validate all form inputs before applying
            FormInputValidator.FormValidationResult result =
                FormInputValidator.validateForm(this.selectedBlock, this.selectedBiome, this.selectedRadius);

            if (!result.isValid()) {
                // Show summary feedback message
                if (this.client != null && this.client.player != null) {
                    this.client.player.sendMessage(
                        Text.literal("[Form] " + result.getErrorCount() + " errors, " +
                                   result.getWarningCount() + " warnings"),
                        true
                    );
                }
            }

            this.selectedRadius = Math.max(1, (int) Math.round(radiusSlider.discreteValue()));
            saveFormState();
            this.lastExecutionMessage = "form applied";
        }));

        return row;
    }

    private FlowLayout buildGeneratedWorkflowRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Generated"), button -> openCommandPalette("bp ")));
        add(row, Components.button(Text.literal("Terraform Run"), button -> sendBpBatch(
            buildSmoothCommand(),
            "edit naturalize",
            buildSphereBrushCommand()
        )));
        add(row, Components.button(Text.literal("Builder Run"), button -> sendBpBatch(
            buildSetCommand(),
            "edit walls " + this.selectedBlock,
            "edit hollow 1"
        )));
        add(row, Components.button(Text.literal("Biome Run"), button -> sendBpBatch(
            "edit mask >air",
            buildBiomeCommand(),
            "edit unmask"
        )));
        return row;
    }

    private FlowLayout buildBlockChooserRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Block"), button -> openCommandPalette("bp edit set ")));

        // Default choices
        for (String block : BLOCK_CHOICES) {
            add(row, Components.button(Text.literal(block), button -> reopenWithState(this.activeFilter, this.searchQuery, block, this.selectedRadius, this.selectedBiome)));
        }

        // Add autocomplete suggestions based on current block input
        String[] suggestions = BlockAutocomplete.suggest(this.selectedBlock);
        int shown = 0;
        for (String suggested : suggestions) {
            if (shown >= 3) break;  // show at most 3 extra suggestions
            if (!Arrays.asList(BLOCK_CHOICES).contains(suggested) && !suggested.equals(this.selectedBlock)) {
                String shortName = BlockValidator.shortName(suggested);
                add(row, Components.button(Text.literal(shortName), button ->
                    reopenWithState(this.activeFilter, this.searchQuery, suggested, this.selectedRadius, this.selectedBiome)));
                shown++;
            }
        }

        return row;
    }

    private FlowLayout buildRadiusChooserRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Radius"), button -> openCommandPalette("bp brush sphere " + this.selectedBlock + " ")));
        for (int radius : RADIUS_CHOICES) {
            add(row, Components.button(Text.literal(String.valueOf(radius)), button -> reopenWithState(this.activeFilter, this.searchQuery, this.selectedBlock, radius, this.selectedBiome)));
        }
        return row;
    }

    private FlowLayout buildBiomeChooserRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Biome"), button -> openCommandPalette("bp gen generatebiome ")));

        // Default choices
        for (String biome : BIOME_CHOICES) {
            add(row, Components.button(Text.literal(shortBiome(biome)), button -> reopenWithState(this.activeFilter, this.searchQuery, this.selectedBlock, this.selectedRadius, biome)));
        }

        // Add autocomplete suggestions based on current biome input
        String[] suggestions = BiomeAutocomplete.suggest(this.selectedBiome);
        int shown = 0;
        for (String suggested : suggestions) {
            if (shown >= 3) break;  // show at most 3 extra suggestions
            if (!Arrays.asList(BIOME_CHOICES).contains(suggested) && !suggested.equals(this.selectedBiome)) {
                String shortName = BiomeValidator.shortName(suggested);
                add(row, Components.button(Text.literal(shortName), button ->
                    reopenWithState(this.activeFilter, this.searchQuery, this.selectedBlock, this.selectedRadius, suggested)));
                shown++;
            }
        }

        return row;
    }

    private FlowLayout buildSearchResultsRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Search"), button -> openCommandPalette("bp ")));

        List<String> matches = searchByFilter(this.activeFilter, this.searchQuery);
        if (matches.isEmpty()) {
            add(row, Components.button(Text.literal("(no match)"), button -> openCommandPalette("bp ")));
            return row;
        }

        int shown = 0;
        for (String cmd : matches) {
            if (shown >= 4) break;
            add(row, Components.button(Text.literal(cmd), button -> sendBpCommand(cmd)));
            shown++;
        }
        return row;
    }

    private void refreshSearchResultsRow() {
        if (this.searchResultsContainer == null) {
            return;
        }
        this.searchResultsContainer.clearChildren();
        FlowLayout row = buildSearchResultsRow();
        for (var child : row.children()) {
            this.searchResultsContainer.child(child);
        }
        UIButtonStyler.apply(this.searchResultsContainer);
    }

    private FlowLayout buildFavoritesRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Favorites"), button -> openCommandPalette("bp ")));

        for (String cmd : FAVORITES) {
            add(row, Components.button(Text.literal(cmd), button -> sendBpCommand(cmd)));
        }
        return row;
    }

    private FlowLayout buildScenarioRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("Scenarios"), button -> openCommandPalette("bp ")));

        add(row, Components.button(Text.literal("Terraform Starter"), button -> sendBpBatch(
            "sel wand",
            "edit smooth 2",
            "edit naturalize",
            "brush smooth 4"
        )));

        add(row, Components.button(Text.literal("Builder Starter"), button -> sendBpBatch(
            "tool selwand",
            "edit set stone",
            "edit walls stone_bricks",
            "edit hollow 1"
        )));

        add(row, Components.button(Text.literal("Biome Paint"), button -> sendBpBatch(
            "edit mask >air",
            "gen generatebiome minecraft:plains",
            "edit unmask"
        )));

        return row;
    }

    private FlowLayout buildUserPresetsRow() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        add(row, Components.button(Text.literal("My Presets"), button -> openCommandPalette("bp ")));

        for (int i = 0; i < this.presets.slotCount(); i++) {
            final int idx = i;
            final String name = this.presets.getSlotName(i);
            add(row, Components.button(Text.literal((i + 1) + ":" + name), button -> applyPresetSlot(idx + 1)));
            add(row, Components.button(Text.literal("Set" + (i + 1)), button -> setPresetFromCurrentFilter(idx)));
        }

        return row;
    }

    private boolean sendBpCommand(String commandArgs) {
        if (this.client == null || this.client.player == null || this.client.player.networkHandler == null) {
            this.lastExecutionMessage = "network unavailable";
            return false;
        }

        String bare = commandArgs.startsWith("bp ") ? commandArgs.substring(3).trim() : commandArgs.trim();
        String normalized = commandArgs.startsWith("bp ") ? commandArgs : "bp " + commandArgs;

        try {
            rememberRecent(bare);
            this.client.player.networkHandler.sendChatCommand(normalized);
            this.client.player.sendMessage(Text.literal("[BuildPali AXIOM UI] /" + normalized), true);

            this.lastExecutedCommand = bare;
            this.lastExecutionMessage = "ok: " + bare;
            return true;
        } catch (Exception e) {
            this.lastExecutedCommand = bare;
            this.lastFailedCommand = bare;
            this.lastExecutionMessage = "fail: " + bare;
            return false;
        }
    }

    private static void rememberRecent(String commandArgs) {
        if (commandArgs == null || commandArgs.isEmpty()) {
            return;
        }

        RECENT_COMMANDS.remove(commandArgs);
        RECENT_COMMANDS.addFirst(commandArgs);
        while (RECENT_COMMANDS.size() > RECENT_LIMIT) {
            RECENT_COMMANDS.removeLast();
        }
    }

    private void sendBpBatch(String... commands) {
        if (commands == null || commands.length == 0) {
            return;
        }

        int success = 0;
        int failed = 0;
        for (String command : commands) {
            if (sendBpCommand(command)) {
                success++;
            } else {
                failed++;
            }
        }

        this.lastExecutionMessage = "batch ok=" + success + ", fail=" + failed;
    }

    private void retryLastCommand() {
        if (this.lastExecutedCommand == null || this.lastExecutedCommand.isEmpty()) {
            this.lastExecutionMessage = "no last command";
            return;
        }
        sendBpCommand(this.lastExecutedCommand);
    }

    private void retryFailedCommand() {
        if (this.lastFailedCommand == null || this.lastFailedCommand.isEmpty()) {
            this.lastExecutionMessage = "no failed command";
            return;
        }
        sendBpCommand(this.lastFailedCommand);
    }

    private void setPresetFromCurrentFilter(int index) {
        List<String> matches = searchByFilter(this.activeFilter, this.searchQuery);
        if (index < 0 || index >= this.presets.slotCount()) {
            return;
        }

        if (matches.isEmpty()) {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal("[BuildPali UI] No command matches the current filter."), true);
            }
            return;
        }

        this.presets.setSlot(
            index,
            "Preset " + (index + 1),
            matches.get(0),
            this.selectedBlock,
            this.selectedRadius,
            this.selectedBiome
        );
        this.presets.selectedBlock = this.selectedBlock;
        this.presets.selectedRadius = this.selectedRadius;
        this.presets.selectedBiome = this.selectedBiome;
        CommandPresetStore.save(this.client, this.presets.copy());

        if (this.client != null && this.client.player != null) {
            this.client.player.sendMessage(Text.literal("[BuildPali UI] preset " + (index + 1) + " saved: " + this.presets.getSlotCommand(index)), true);
            this.client.setScreen(new BuildPaliCommandScreen(this.activeFilter, this.searchQuery, this.selectedBlock, this.selectedRadius, this.selectedBiome));
        }
    }

    private void applyPresetSlot(int slotNumber) {
        ToolPresetManager.activatePreset(String.valueOf(slotNumber));
        PresetData loaded = CommandPresetStore.load(this.client);
        if (loaded == null) {
            return;
        }
        reopenWithState(this.activeFilter, this.searchQuery, loaded.selectedBlock, loaded.selectedRadius, loaded.selectedBiome);
    }

    private void loadPresetsIfPossible() {
        if (this.client == null) {
            return;
        }
        PresetData loaded = CommandPresetStore.load(this.client);
        if (loaded == null || loaded.slotCount() != this.presets.slotCount()) {
            return;
        }
        for (int i = 0; i < this.presets.slotCount(); i++) {
            this.presets.setSlot(
                i,
                loaded.getSlotName(i),
                loaded.getSlotCommand(i),
                loaded.getSlotBlock(i),
                loaded.getSlotRadius(i),
                loaded.getSlotBiome(i)
            );
        }
        this.selectedBlock = loaded.selectedBlock;
        this.selectedRadius = loaded.selectedRadius;
        this.selectedBiome = loaded.selectedBiome;
    }

    private void openCommandPalette(String prefilled) {
        if (this.client == null) {
            return;
        }
        this.client.setScreen(new ChatScreen(prefilled));
    }

    private void reopenWithFilter(String filter) {
        reopenWithState(filter, this.searchQuery, this.selectedBlock, this.selectedRadius, this.selectedBiome);
    }

    private void reopenWithState(String filter, String searchQuery, String block, int radius, String biome) {
        if (this.client == null) {
            return;
        }
        this.presets.selectedBlock = block;
        this.presets.selectedRadius = radius;
        this.presets.selectedBiome = biome;
        CommandPresetStore.save(this.client, this.presets.copy());
        this.client.setScreen(new BuildPaliCommandScreen(filter, searchQuery, block, radius, biome));
    }

    private void updateSearchQuery(String value) {
        this.searchQuery = value == null ? "" : value.trim();
        refreshSearchResultsRow();
    }

    private String sanitizeToken(String value, String fallback) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            return fallback;
        }
        return v.replaceAll("[^a-zA-Z0-9_:/.\\-]", "");
    }

    private void saveFormState() {
        this.presets.selectedBlock = this.selectedBlock;
        this.presets.selectedRadius = this.selectedRadius;
        this.presets.selectedBiome = this.selectedBiome;
        CommandPresetStore.save(this.client, this.presets.copy());
    }

    private static List<String> searchByFilter(String filter, String query) {
        List<String> result = new ArrayList<String>();
        String normalizedQuery = query == null ? "" : query.toLowerCase();

        if (filter == null || filter.isEmpty() || "all".equalsIgnoreCase(filter)) {
            for (PaletteEntry entry : PALETTE) {
                if (matchesQuery(entry, normalizedQuery)) {
                    result.add(entry.command);
                }
            }
            return result;
        }

        String normalized = filter.toLowerCase();
        for (PaletteEntry entry : PALETTE) {
            if ((entry.tag1.contains(normalized) || entry.tag2.contains(normalized) || entry.command.contains(normalized))
                && matchesQuery(entry, normalizedQuery)) {
                result.add(entry.command);
            }
        }
        return result;
    }

    private static boolean matchesQuery(PaletteEntry entry, String normalizedQuery) {
        if (normalizedQuery == null || normalizedQuery.isEmpty()) {
            return true;
        }
        return entry.command.contains(normalizedQuery)
            || entry.tag1.contains(normalizedQuery)
            || entry.tag2.contains(normalizedQuery);
    }

    private static PaletteEntry entry(String command, String tag1, String tag2) {
        return new PaletteEntry(command, tag1.toLowerCase(), tag2.toLowerCase());
    }

    private String buildSetCommand() {
        return "edit set " + this.selectedBlock;
    }

    private String buildSphereBrushCommand() {
        return "brush sphere " + this.selectedBlock + " " + this.selectedRadius;
    }

    private String buildSmoothCommand() {
        return "edit smooth " + Math.max(1, this.selectedRadius / 2);
    }

    private String buildBiomeCommand() {
        return "gen generatebiome " + this.selectedBiome;
    }

    private static String shortBiome(String biome) {
        if (biome == null) {
            return "?";
        }
        int idx = biome.indexOf(':');
        return idx >= 0 ? biome.substring(idx + 1) : biome;
    }

    private static final class PaletteEntry {
        private final String command;
        private final String tag1;
        private final String tag2;

        private PaletteEntry(String command, String tag1, String tag2) {
            this.command = command;
            this.tag1 = tag1;
            this.tag2 = tag2;
        }
    }
}
