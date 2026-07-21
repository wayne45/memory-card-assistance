#!/bin/bash
cd "$(dirname "$0")"

# Generate gradle wrapper if missing
if [ ! -f "./gradlew" ]; then
    echo "Generating gradle wrapper..."
    gradle wrapper
    chmod +x ./gradlew
fi

echo "Building debug APK..."
./gradlew assembleDebug

if [ $? -eq 0 ]; then
    APK="app/build/outputs/apk/debug/app-debug.apk"
    echo ""
    echo "✓ APK built: $APK"
    echo ""
    echo "Install via USB: adb install $APK"
else
    echo "Build failed."
    exit 1
fi
