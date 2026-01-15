#!/bin/bash
# BuildPali Minecraft Test Launcher
# Wrapper for tools/scripts/test_minecraft.sh

if [ ! -f "tools/scripts/test_minecraft.sh" ]; then
    echo "Error: tools/scripts/test_minecraft.sh not found"
    exit 1
fi

bash tools/scripts/test_minecraft.sh

