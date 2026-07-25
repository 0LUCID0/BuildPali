import os
import re

gui_dir = r"c:\Users\kjm28\아무거나\Workspace\projects\buildpali\gui\mod-fabric-1_21_1\src\client\java"

# Patterns to fix:
# 1. BaseOwoEditorPanel closeBtn:
#    Components.button(Text.literal("✖"), ...) -> ws(Components.button(Text.literal("✖"), ...))
# 2. OwoCompat helper: ws(Component c) -> c.sizing(Sizing.fixed(18), Sizing.fixed(18)); return w(c);

def patch_file(filepath):
    with open(filepath, "r", encoding="utf-8") as f:
        content = f.read()
    
    orig = content
    filename = os.path.basename(filepath)

    # 1. BuildPaliStatusBar minus/plus buttons: wrap in w()
    if filename == "BuildPaliStatusBar.java":
        content = content.replace("speedMinusBtn = Components.button", "speedMinusBtn = w(Components.button")
        content = content.replace("speedPlusBtn = Components.button", "speedPlusBtn = w(Components.button")
        content = content.replace("distMinusBtn = Components.button", "distMinusBtn = w(Components.button")
        content = content.replace("distPlusBtn = Components.button", "distPlusBtn = w(Components.button")
        # Ensure closing bracket for w(...)
        content = re.sub(r'(speedMinusBtn = w\(Components\.button\(.*?\);)', r'\1'.replace(');', '));'), content)
    
    # 2. WelcomeOverlayBuilder
    if filename == "WelcomeOverlayBuilder.java":
        content = re.sub(r'var confirmBtn = Components\.button\(Text\.literal\("✔"\),', r'var confirmBtn = ws(Components.button(Text.literal("✔"),', content)
        content = re.sub(r'var selectBtn = Components\.button\(Text\.literal\("▼"\),', r'var selectBtn = ws(Components.button(Text.literal("▼"),', content)
        content = re.sub(r'var optBtn = Components\.button\(Text\.literal\("•"\),', r'var optBtn = ws(Components.button(Text.literal("•"),', content)

    if content != orig:
        with open(filepath, "w", encoding="utf-8") as f:
            f.write(content)
        print(f"Patched {filename}")

for root, dirs, files in os.walk(gui_dir):
    for file in files:
        if file.endswith(".java"):
            patch_file(os.path.join(root, file))
