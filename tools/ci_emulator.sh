#!/bin/bash
# Runs inside the CI emulator step, with aeroplane mode on.
mkdir -p out/screens
adb logcat -c
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure show_ime_with_hard_keyboard 0
adb shell cmd connectivity airplane-mode enable
sleep 12
timeout 1500 ./gradlew connectedDebugAndroidTest -Pabis=x86_64 --console=plain 2>&1 | tee out/connected.log
rc=${PIPESTATUS[0]}
adb logcat -d -v time | grep -E "AndroidRuntime|FATAL|TestRunner|pmpmastery|System.out|litert" | tail -700 > out/logcat.txt
find app/build/outputs/connected_android_test_additional_output -name '*.png' -exec cp {} out/screens/ \; 2>/dev/null
exit $rc
