#!/usr/bin/env bash
# Cần JDK 17+ và kotlinc. Chạy test lõi dẫn đường (32 test): ./run.sh
set -e
kotlinc ../android-app/app/src/main/kotlin/navcore/*.kt TestMain.kt -include-runtime -d core-test.jar
java -jar core-test.jar
