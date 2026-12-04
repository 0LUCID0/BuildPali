"""One-off cleanup: optimizes Java imports and refreshes package-info files across the workspace."""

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
        
    # 4. Fallback to hardcoded path
    return r"c:\Users\kjm28\아무거나\Workspace\projects\buildpali"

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

def update_package_info(package_dir):
    package_info_path = os.path.join(package_dir, "package-info.java")
    if not os.path.exists(package_info_path):
        return
        
    java_files = [f for f in os.listdir(package_dir) if f.endswith(".java")]
    file_count = len(java_files)
    
    class_count = 0
    interface_count = 0
    
    classes_list = []
    interfaces_list = []
    
    for jf in java_files:
        if jf == "package-info.java":
            continue
        with open(os.path.join(package_dir, jf), "r", encoding="utf-8") as f:
            code = re.sub(r"//.*|/\*.*?\*/", "", f.read(), flags=re.DOTALL)
            
        class_matches = re.findall(r"\b(class|enum|record)\s+(\w+)\b", code)
        interface_matches = re.findall(r"\binterface\s+(\w+)\b", code)
        
        for kind, name in class_matches:
            class_count += 1
            classes_list.append(name)
        for name in interface_matches:
            interface_count += 1
            interfaces_list.append(name)
            
    with open(package_info_path, "r", encoding="utf-8") as f:
        content = f.read()
        
    pattern_stats = r"<strong>\d+\s+files</strong>\s*\|\s*<strong>\d+\s+classes</strong>(?:\s*\|\s*<strong>\d+\s+interfaces</strong>)?"
    new_stats = f"<strong>{file_count} files</strong> | <strong>{class_count} classes</strong>"
    if interface_count > 0 or "interfaces</strong>" in content:
        new_stats += f" | <strong>{interface_count} interfaces</strong>"
        
    modified = re.sub(pattern_stats, new_stats, content)
    
    if classes_list:
        impls_str = ", ".join(f"<code>{c}</code>" for c in sorted(classes_list))
        modified = re.sub(r"(<li><strong>Implementations:</strong>\s*)(.*)",
                          rf"\g<1>{impls_str}", modified)
    else:
        modified = re.sub(r"\s*\* <li><strong>Implementations:</strong>.*", "", modified)
        
    if interfaces_list:
        contracts_str = ", ".join(f"<code>{i}</code>" for i in sorted(interfaces_list))
        modified = re.sub(r"(<li><strong>Contracts:</strong>\s*)(.*)",
                          rf"\g<1>{contracts_str}", modified)
    else:
        modified = re.sub(r"\s*\* <li><strong>Contracts:</strong>.*", "", modified)
        
    if modified != content:
        with open(package_info_path, "w", encoding="utf-8") as f:
            f.write(modified)
        print(f"Dynamically updated package-info: {package_info_path}")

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

    # 5. Dynamically update package-info.java in dev.buildpali.core.logic.schematic
    core_package_dir = os.path.join(workspace, "core", "logic", "src", "main", "java", "dev", "buildpali", "core", "logic", "schematic")
    update_package_info(core_package_dir)

    # 6. Dynamically update package-info.java in dev.buildpali.gui.platform.fabric.v1_21_1.client.docking
    gui_package_dir = os.path.join(workspace, "gui", "mod-fabric-1_21_1", "src", "client", "java", "dev", "buildpali", "gui", "platform", "fabric", "v1_21_1", "client", "docking")
    update_package_info(gui_package_dir)

    print("Cleanup completed successfully.")

if __name__ == "__main__":
    main()
