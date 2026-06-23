package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * Operations Panel — //fill, //replace, //set, //overlay, //naturalize,
 *                    //walls, //faces, //hollow, //stack, //move, //smooth, //deform
 */
public class OperationsPanel extends BasePanel {

    private DropdownWidget dirDropdown;
    private TextInputWidget fillBlockInput;
    private TextInputWidget replaceFromInput;
    private TextInputWidget replaceToInput;
    private TextInputWidget deformExprInput;
    private SliderWidget hollowSlider;
    private SliderWidget stackSlider;
    private SliderWidget moveSlider;
    private SliderWidget smoothSlider;
    private ButtonWidget fillBtn, setBtn, overlayBtn, natBtn, wallsBtn;
    private ButtonWidget replaceBtn;
    private ButtonWidget hollowBtn, facesBtn, smoothBtn;
    private ButtonWidget stackBtn, moveBtn;
    private ButtonWidget deformBtn;

    public OperationsPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int cx = x + 15, cw = width - 30, cy = y + 15;
        int half = (cw - 8) / 2;

        // ─ Fill / Set ─
        addWidget(new LabelWidget(cx, cy, "▶ 채우기 / Set", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "블록:", 0xFFFFFFFF));
        fillBlockInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("stone"));
        addWidget(fillBlockInput);
        cy += 26;

        fillBtn = new ButtonWidget(cx, cy, (cw-8)/4-2, 20, Text.literal("Fill"),
            b -> CommandBuilder.sendFillCommand(fillBlockInput.getText()));
        setBtn = new ButtonWidget(cx + (cw-8)/4 + 2, cy, (cw-8)/4-2, 20, Text.literal("Set"),
            b -> CommandBuilder.sendSetCommand(fillBlockInput.getText()));
        overlayBtn = new ButtonWidget(cx + 2*((cw-8)/4+2), cy, (cw-8)/4-2, 20, Text.literal("Overlay"),
            b -> CommandBuilder.sendOverlayCommand(fillBlockInput.getText()));
        natBtn = new ButtonWidget(cx + 3*((cw-8)/4+2), cy, (cw-8)/4-2, 20, Text.literal("Naturalize"),
            b -> CommandBuilder.sendNaturalizeCommand());
        addWidget(fillBtn); addWidget(setBtn); addWidget(overlayBtn); addWidget(natBtn);
        cy += 30;

        wallsBtn = new ButtonWidget(cx, cy, half, 20, Text.literal("Walls"),
            b -> CommandBuilder.sendWallsCommand(fillBlockInput.getText()));
        ButtonWidget facesWBtn = new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("Faces"),
            b -> CommandBuilder.sendFacesCommand(fillBlockInput.getText()));
        addWidget(wallsBtn); addWidget(facesWBtn);
        cy += 36;

        // ─ Replace ─
        addWidget(new LabelWidget(cx, cy, "▶ Replace", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "대상:", 0xFFFFFFFF));
        replaceFromInput = new TextInputWidget(cx + 30, cy, cw - 30, 20, Text.literal("stone"));
        addWidget(replaceFromInput);
        cy += 26;
        addWidget(new LabelWidget(cx, cy, "교체:", 0xFFFFFFFF));
        replaceToInput = new TextInputWidget(cx + 30, cy, cw - 30 - half - 8, 20, Text.literal("air"));
        addWidget(replaceToInput);
        replaceBtn = new ButtonWidget(cx + cw - half, cy, half, 20, Text.literal("Replace"),
            b -> CommandBuilder.sendReplaceCommand(replaceFromInput.getText(), replaceToInput.getText()));
        addWidget(replaceBtn);
        cy += 36;

        // ─ Structure ─
        addWidget(new LabelWidget(cx, cy, "▶ 구조 변형", 0xFFFFAA00));
        cy += 16;
        addWidget(new LabelWidget(cx, cy, "두께 (Hollow):", 0xFFFFFFFF));
        hollowSlider = new SliderWidget(cx, cy + 14, cw - 55, 20, 1, 10, 1);
        addWidget(hollowSlider);
        hollowBtn = new ButtonWidget(cx + cw - 50, cy + 14, 50, 20, Text.literal("Hollow"),
            b -> CommandBuilder.sendHollowCommand((int) hollowSlider.getValue()));
        addWidget(hollowBtn);
        cy += 46;

        addWidget(new LabelWidget(cx, cy, "Smooth 횟수:", 0xFFFFFFFF));
        smoothSlider = new SliderWidget(cx, cy + 14, cw - 60, 20, 1, 10, 1);
        addWidget(smoothSlider);
        smoothBtn = new ButtonWidget(cx + cw - 55, cy + 14, 55, 20, Text.literal("Smooth"),
            b -> CommandBuilder.sendSmoothCommand((int) smoothSlider.getValue()));
        addWidget(smoothBtn);
        cy += 46;

        // ─ Stack / Move ─
        addWidget(new LabelWidget(cx, cy, "▶ Stack / Move", 0xFFFFAA00));
        cy += 16;
        dirDropdown = new DropdownWidget(cx, cy, cw, 20, "방향 선택",
            new String[]{"북(N)", "남(S)", "동(E)", "서(W)", "위(U)", "아래(D)"});
        addWidget(dirDropdown);
        cy += 26;
        addWidget(new LabelWidget(cx, cy, "횟수/거리:", 0xFFFFFFFF));
        stackSlider = new SliderWidget(cx, cy + 14, cw - 55, 20, 1, 64, 1);
        addWidget(stackSlider);
        cy += 46;
        stackBtn = new ButtonWidget(cx, cy, half, 20, Text.literal("Stack"),
            b -> CommandBuilder.sendStackCommand((int) stackSlider.getValue(),
                dirIdFromLabel(dirDropdown.getSelectedValue())));
        moveBtn = new ButtonWidget(cx + half + 8, cy, half, 20, Text.literal("Move"),
            b -> CommandBuilder.sendMoveCommand((int) stackSlider.getValue(),
                dirIdFromLabel(dirDropdown.getSelectedValue())));
        addWidget(stackBtn); addWidget(moveBtn);
        cy += 36;

        // ─ Deform ─
        addWidget(new LabelWidget(cx, cy, "▶ Deform 표현식", 0xFFFFAA00));
        cy += 16;
        deformExprInput = new TextInputWidget(cx, cy, cw - 55, 20, Text.literal("y+=sin(x*0.3)"));
        addWidget(deformExprInput);
        deformBtn = new ButtonWidget(cx + cw - 50, cy, 50, 20, Text.literal("실행"),
            b -> CommandBuilder.sendDeformCommand(deformExprInput.getText()));
        addWidget(deformBtn);
    }

    private static String dirIdFromLabel(String label) {
        if (label == null) return "up";
        if (label.contains("북")) return "north";
        if (label.contains("남")) return "south";
        if (label.contains("동")) return "east";
        if (label.contains("서")) return "west";
        if (label.contains("위")) return "up";
        if (label.contains("아래")) return "down";
        return "up";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }
}

