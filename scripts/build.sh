#!/bin/bash
#
# build.sh - Compile and package Orbital Stability Simulator
#
set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
BUILD_DIR="$PROJECT_DIR/build"
DIST_DIR="$PROJECT_DIR/dist"

echo "=== Orbital Stability Simulator Build Script ==="
echo "Project directory: $PROJECT_DIR"

# Clean previous builds
rm -rf "$BUILD_DIR" "$DIST_DIR"
mkdir -p "$BUILD_DIR" "$DIST_DIR"

# Compile Java sources
echo "Compiling Java sources..."

cd "$PROJECT_DIR"
javac -d "$BUILD_DIR" \
    -sourcepath . \
    -Xlint:-deprecation -Xlint:-removal \
    astro/galaxy/Stability.java \
    astro/galaxy/StabCanv.java \
    astro/galaxy/Body.java \
    astro/galaxy/Data.java \
    myutil/AppletFrame.java \
    myutil/GL.java \
    myutil/SL.java \
    myutil/Format.java

# Create JAR file
echo "Creating JAR file..."
cd "$BUILD_DIR"
jar cfe "$DIST_DIR/StabilitySim.jar" astro.galaxy.Stability astro/ myutil/

echo "Build complete!"
echo "JAR file: $DIST_DIR/StabilitySim.jar"
echo ""
echo "To run: java -jar $DIST_DIR/StabilitySim.jar"
