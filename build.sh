#!/usr/bin/env bash
# Build the patch mod with everything contained inside this project folder:
#  - Gradle caches / userdev / MC decompile -> ./.gradle-home (not ~/.gradle)
#  - JDK 17 toolchain (the Minecraft 1.20.1 standard)
# Usage: ./build.sh [gradle args...]   (default task: build)
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export GRADLE_USER_HOME="$HERE/.gradle-home"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"
exec "$HERE/gradlew" --no-daemon "${@:-build}"
