#!/usr/bin/env bash
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DIST_DIR="$SCRIPT_DIR/dist"
STAGING_DIR="$SCRIPT_DIR/target/jpackage-input"
mkdir -p "$DIST_DIR"

echo "Building and verifying fat JAR with Maven..."
(cd "$SCRIPT_DIR" && mvn -B -ntp clean verify)

echo "Staging executable JAR for jpackage..."
rm -rf "$STAGING_DIR"
mkdir -p "$STAGING_DIR"
cp "$SCRIPT_DIR/target/app.jar" "$STAGING_DIR/app.jar"

echo "Packaging standalone bundle with jpackage..."
if command -v jpackage &> /dev/null; then
    rm -rf "$DIST_DIR/RestaurantPOS"
    jpackage \
        --input "$SCRIPT_DIR/target/jpackage-input" \
        --name "RestaurantPOS" \
        --main-jar "app.jar" \
        --main-class "com.restaurant.pos.Main" \
        --type app-image \
        --dest "$DIST_DIR" \
        --app-version "1.0.0" \
        --vendor "Restaurant POS Enterprise"
    echo "Application image created at: $DIST_DIR/RestaurantPOS"
else
    echo "jpackage CLI not found; executable JAR is at $SCRIPT_DIR/target/app.jar"
fi
