package dev.buildpali.gui.panels;

import dev.buildpali.gui.BasePanel;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.widgets.ButtonWidget;
import dev.buildpali.gui.widgets.LabelWidget;
import dev.buildpali.gui.widgets.TextInputWidget;
import dev.buildpali.gui.widgets.DropdownWidget;
import dev.buildpali.gui.widgets.ScrollableListWidget;

import net.minecraft.text.Text;

/**
 * Panel for 3D I/O operations.
 * Provides UI for:
 * - Schematic file selection
 * - Import/Export operations
 * - File management
 */
public class IoPanel extends BasePanel {

    private DropdownWidget fileFormatDropdown;
    private ScrollableListWidget fileListWidget;
    private TextInputWidget fileNameInput;
    private ButtonWidget listButton;
    private ButtonWidget importButton;
    private ButtonWidget exportButton;
    private ButtonWidget deleteButton;

    public IoPanel(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void init() {
        if (initialized) return;
        initialized = true;

        int contentX = x + 15;
        int contentY = y + 15;
        int controlWidth = width - 30;

        // Title
        addWidget(new LabelWidget(
                contentX, contentY,
                "3D I/O 관리 (스키매틱)",
                0xFFFFFF
        ));

        contentY += 30;

        // File format selector
        addWidget(new LabelWidget(
                contentX, contentY,
                "파일 형식:",
                0xFFFFFF
        ));

        fileFormatDropdown = new DropdownWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                "NBT 형식 선택",
                new String[] {
                    "NBT (.nbt)",
                    "Schematic (.schematic)",
                    "Structure (.nbt)"
                }
        );
        addWidget(fileFormatDropdown);

        contentY += 50;

        // File list
        addWidget(new LabelWidget(
                contentX, contentY,
                "저장된 파일:",
                0xFFFFFF
        ));

        fileListWidget = new ScrollableListWidget(
                contentX, contentY + 15,
                controlWidth, 80
        );
        addWidget(fileListWidget);

        // Add sample files
        fileListWidget.addItem("structure_01.nbt");
        fileListWidget.addItem("castle_template.schematic");
        fileListWidget.addItem("bridge_design.nbt");

        contentY += 110;

        // File name input
        addWidget(new LabelWidget(
                contentX, contentY,
                "파일 이름:",
                0xFFFFFF
        ));

        fileNameInput = new TextInputWidget(
                contentX, contentY + 15,
                controlWidth, 20,
                Text.literal("새 구조물")
        );
        addWidget(fileNameInput);

        contentY += 50;

        // Buttons
        int buttonWidth = (controlWidth - 30) / 4;

        listButton = new ButtonWidget(
                contentX, contentY,
                buttonWidth, 25,
                Text.literal("목록"),
                button -> onList()
        );
        addWidget(listButton);

        importButton = new ButtonWidget(
                contentX + buttonWidth + 10, contentY,
                buttonWidth, 25,
                Text.literal("불러오기"),
                button -> onImport()
        );
        addWidget(importButton);

        exportButton = new ButtonWidget(
                contentX + (buttonWidth + 10) * 2, contentY,
                buttonWidth, 25,
                Text.literal("내보내기"),
                button -> onExport()
        );
        addWidget(exportButton);

        deleteButton = new ButtonWidget(
                contentX + (buttonWidth + 10) * 3, contentY,
                buttonWidth, 25,
                Text.literal("삭제"),
                button -> onDelete()
        );
        addWidget(deleteButton);
    }

    private void onList() {
        CommandBuilder.sendSchematicListCommand();
    }

    private void onImport() {
        String target = getSelectedOrTypedName();
        if (target != null && !target.isBlank()) {
            CommandBuilder.sendSchematicLoadCommand(target);
        }
    }

    private void onExport() {
        String fileName = fileNameInput.getText();
        if (fileName != null && !fileName.isBlank()) {
            CommandBuilder.sendSchematicSaveCommand(fileName);
        }
    }

    private void onDelete() {
        String target = getSelectedOrTypedName();
        if (target != null && !target.isBlank()) {
            CommandBuilder.sendSchematicDeleteCommand(target);
        }
    }

    private String getSelectedOrTypedName() {
        String selectedFile = fileListWidget.getSelectedItem();
        if (selectedFile != null && !selectedFile.isBlank()) {
            return selectedFile;
        }
        return fileNameInput.getText();
    }
}

