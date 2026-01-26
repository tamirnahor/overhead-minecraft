#!/bin/bash
# Build script for OverheadCursor Minecraft plugin
# Uses Homebrew's OpenJDK 21

export JAVA_HOME="$(brew --prefix openjdk@21)"
export PATH="$JAVA_HOME/bin:$PATH"

echo "Using Java:"
java -version

echo ""
echo "Building..."
./gradlew build --no-daemon

echo ""
echo "JAR location: build/libs/"
ls -la build/libs/*.jar 2>/dev/null

