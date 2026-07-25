import os
import re

gui_dir = r"c:\Users\kjm28\아무거나\Workspace\projects\buildpali\gui\mod-fabric-1_21_1\src\client\java\dev\buildpali\gui"

def wrap_buttons_in_file(filepath):
    with open(filepath, "r", encoding="utf-8") as f:
        content = f.read()

    orig = content

    # Add OwoCompat import if missing and we are wrapping
    if "import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;" not in content:
        # Add import after package or other imports
        content = re.sub(r'(package [^;]+;\n)', r'\1import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;\n', content, count=1)

    lines = content.split('\n')
    new_lines = []

    for line in lines:
        if "Components.button(" in line and not ("w(" in line or "ws(" in line or "OwoCompat.w(" in line or "OwoCompat.ws(" in line or "sqBtn(" in line or "iconBtn(" in line or "owoBtn(" in line or "moduleBtn(" in line):
            # Wrap Components.button(...) in OwoCompat.ws(...) or OwoCompat.w(...)
            # Case 1: .child(Components.button(...)) -> .child(OwoCompat.ws(Components.button(...)))
            if ".child(Components.button(" in line:
                line = line.replace(".child(Components.button(", ".child(OwoCompat.ws(Components.button(")
                # adjust closing paren
                line = re.sub(r'(\)\)\);|\)\);)', r')\1', line)
            # Case 2: var xyz = Components.button(...) -> var xyz = OwoCompat.ws(Components.button(...))
            elif " = Components.button(" in line:
                line = line.replace(" = Components.button(", " = OwoCompat.ws(Components.button(")
                line = re.sub(r'(\)\);)$', r')\1', line)
            else:
                line = line.replace("Components.button(", "OwoCompat.ws(Components.button(")
                line = re.sub(r'(\)\);|\)\);)', r')\1', line)
        new_lines.append(line)

    new_content = '\n'.join(new_lines)
    if new_content != orig:
        with open(filepath, "w", encoding="utf-8") as f:
            f.write(new_content)
        print(f"Wrapped buttons in {os.path.basename(filepath)}")

for root, dirs, files in os.walk(gui_dir):
    for file in files:
        if file.endswith(".java"):
            wrap_buttons_in_file(os.path.join(root, file))
