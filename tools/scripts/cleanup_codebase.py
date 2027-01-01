"""One-off cleanup: updates legacy source comments and cleans up Java imports."""

import os
import sys
import shutil
import re

def find_workspace():
    # 1. Check if workspace path was passed as an argument
    if len(sys.argv) > 1:
        return os.path.abspath(sys.argv[1])
    
    # 2. Traverse up from the script's location to find settings.gradle.kts
    current = os.path.abspath(os.path.dirname(__file__))
    while current and current != os.path.dirname(current):
        if os.path.exists(os.path.join(current, "settings.gradle.kts")):
            return current
        current = os.path.dirname(current)
        
    # 3. Traverse up from the current working directory to find settings.gradle.kts
    current = os.path.abspath(os.getcwd())
    while current and current != os.path.dirname(current):
        if os.path.exists(os.path.join(current, "settings.gradle.kts")):
            return current
        current = os.path.dirname(current)
        
    sys.exit("No settings.gradle.kts above this script or the current folder: pass the workspace path")

def optimize_imports(file_path):
    if not os.path.exists(file_path):
        return
    with open(file_path, "r", encoding="utf-8") as f:
        content = f.read()
    
    # Strip comments for unused check
    code_without_comments = re.sub(r"//[^\r\n]*|/\*.*?\*/", "", content, flags=re.DOTALL)
    # Strip import statements themselves so they don't match the check
    code_body = re.sub(r"^import\s+.*?;", "", code_without_comments, flags=re.MULTILINE)
    
    lines = content.splitlines()
    import_pattern = re.compile(r"^import\s+(?:static\s+)?([\w\.]+)\s*;")
    
    new_lines = []
    removed_any = False
    
    for line in lines:
        match = import_pattern.match(line.strip())
        if match:
            full_import = match.group(1)
            class_name = full_import.split(".")[-1]
            if class_name == "*":
                new_lines.append(line)
                continue
            
            word_pattern = re.compile(r"\b" + re.escape(class_name) + r"\b")
            if len(word_pattern.findall(code_body)) == 0:
                print(f"Unused import detected and removed: {line.strip()}")
                removed_any = True
                continue
        new_lines.append(line)
        
    if removed_any:
        with open(file_path, "w", encoding="utf-8") as f:
            f.write("\n".join(new_lines) + "\n")

def main():
    workspace = find_workspace()
    print(f"BuildPali Codebase Cleanup Script starting in: {workspace}")
    if not os.path.exists(workspace):
        print(f"Error: Workspace path '{workspace}' does not exist.")
        sys.exit(1)

    # 1. Paths to delete
    to_delete = [
        os.path.join(workspace, "gui", "mod-fabric-1_21_1", "src", "client", "java", "dev", "buildpali", "gui", "GuiWidget.java"),
        os.path.join(workspace, "gui", "mod-fabric-1_21_1", "src", "client", "java", "dev", "buildpali", "gui", "widgets"),
        os.path.join(workspace, "core", "logic", "src", "main", "java", "dev", "buildpali", "core", "logic", "schematic", "SchematicFormat.java")
    ]

    for path in to_delete:
        if os.path.exists(path):
            if os.path.isdir(path):
                shutil.rmtree(path)
                print(f"Deleted directory: {path}")
            else:
                os.remove(path)
                print(f"Deleted file: {path}")
        else:
            print(f"Already deleted or not found: {path}")

    # 2. Clean up deprecated methods in InventoryClickHandler.java
    handler_path = os.path.join(workspace, "gui", "mod-fabric-1_21_1", "src", "client", "java", "dev", "buildpali", "gui", "platform", "fabric", "v1_21_1", "client", "input", "InventoryClickHandler.java")
    if os.path.exists(handler_path):
        with open(handler_path, "r", encoding="utf-8") as f:
            content = f.read()
        
        pattern = r"/\*\*\s*[*] 더블클릭 아이템 모으기 \(커서 기준\).*?public static void handleCollectItemsFromCursor\(.*?\}\n\n"
        modified, count = re.subn(pattern, "", content, flags=re.DOTALL)
        if count > 0:
            with open(handler_path, "w", encoding="utf-8") as f:
                f.write(modified)
            print(f"Removed deprecated handleCollectItemsFromCursor from {handler_path}")
        else:
            print(f"Method handleCollectItemsFromCursor already removed from {handler_path}")

    # 3. Clean up deprecated methods in WorldEditorPanelRenderer.java
    renderer_path = os.path.join(workspace, "gui", "mod-fabric-1_21_1", "src", "client", "java", "dev", "buildpali", "gui", "platform", "fabric", "v1_21_1", "client", "panel", "WorldEditorPanelRenderer.java")
    if os.path.exists(renderer_path):
        with open(renderer_path, "r", encoding="utf-8") as f:
            content = f.read()

        pattern = r"\s*// ══════════════ 하위 호환용 유틸 ══════════════\s*/\*\* @deprecated.*?\}\s*\}"
        modified, count = re.subn(pattern, "\n}", content, flags=re.DOTALL)
        if count > 0:
            with open(renderer_path, "w", encoding="utf-8") as f:
                f.write(modified)
            print(f"Removed deprecated methods from {renderer_path}")
        else:
            print(f"Deprecated methods already removed from {renderer_path}")

    # 4. Dynamically optimize imports in SchematicReader.java
    reader_path = os.path.join(workspace, "core", "logic", "src", "main", "java", "dev", "buildpali", "core", "logic", "clipboard", "schematic", "SchematicReader.java")
    optimize_imports(reader_path)

    print("Cleanup completed successfully.")

if __name__ == "__main__":
    main()
