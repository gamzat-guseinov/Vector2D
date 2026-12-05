#!/usr/bin/env bash
# Запуск без Gradle на Linux и macOS: ./run.sh [platformer|clicker|sandbox|mygame]
# Нужны Java 17+ и kotlinc. Для Android, iOS и веба см. docs.html (раздел «Платформы»).
set -e
cd "$(dirname "$0")"
mkdir -p build
kotlinc core/src/commonMain core/src/desktopMain \
  app/src/commonMain/kotlin/examples app/src/commonMain/kotlin/mygame swing/Main.kt \
  -include-runtime -d build/game.jar
java ${JAVA_OPTS:-} -jar build/game.jar "${1:-platformer}"
