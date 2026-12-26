#!/bin/bash
# Runs both scripted clients at the same time and prints the outcome. Screenshots: build/demo
cd "$(dirname "$0")/.." && rm -rf build/demo && mkdir -p build/demo
./gradlew testClasses processResources --console=plain -q || exit 1
./gradlew runDemoA --console=plain > build/demo/A.log 2>&1 &
sleep 4
./gradlew runDemoB --console=plain > build/demo/B.log 2>&1 &
wait
grep -hE "DEMO|went wrong|CHECK FAILED|Caused by" build/demo/[AB].log | grep -vE " ok | signal " | cut -c1-220
