#!/bin/bash
# BuildPali Mod Installer
# Wrapper for tools/scripts/install_mod.sh

if [ ! -f "tools/scripts/install_mod.sh" ]; then
    echo "Error: tools/scripts/install_mod.sh not found"
    echo "Creating installer script..."

    # Create install_mod.sh if it doesn't exist
    mkdir -p tools/scripts
    cat > tools/scripts/install_mod.sh << 'EOF'
#!/bin/bash
# BuildPali Mod Installer for Linux/Mac

echo "================================"
echo "BuildPali Mod Installer"
echo "================================"
echo ""

# Build the mod
echo "[1/3] Building mod..."
./gradlew :core:mod-fabric-1_21_1:build

if [ $? -ne 0 ]; then
    echo ""
    echo "ERROR: Build failed"
    exit 1
fi

# Find the built JAR
JAR_FILE=$(find core/mod-fabric-1_21_1/build/libs -name "*.jar" ! -name "*-sources.jar" ! -name "*-dev.jar" | head -n 1)

if [ -z "$JAR_FILE" ]; then
    echo ""
    echo "ERROR: Built JAR not found"
    exit 1
fi

echo "[2/3] Built JAR: $JAR_FILE"

# Determine Minecraft mods directory
if [ "$(uname)" == "Darwin" ]; then
    # macOS
    MODS_DIR="$HOME/Library/Application Support/minecraft/mods"
else
    # Linux
    MODS_DIR="$HOME/.minecraft/mods"
fi

# Create mods directory if it doesn't exist
mkdir -p "$MODS_DIR"

# Copy the JAR
echo "[3/3] Installing to: $MODS_DIR"
cp "$JAR_FILE" "$MODS_DIR/"

if [ $? -eq 0 ]; then
    echo ""
    echo "✅ Installation complete!"
    echo "Restart Minecraft to load the mod."
else
    echo ""
    echo "ERROR: Failed to copy JAR file"
    exit 1
fi
EOF
    chmod +x tools/scripts/install_mod.sh
fi

bash tools/scripts/install_mod.sh

