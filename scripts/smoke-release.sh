#!/bin/sh
# Installs the minified release build and checks that its keyboard starts without crashing.
set -e
./gradlew :app:installRelease -PsmokeSign
ime=uz.ozkey.app/uz.ozkey.keyboard.service.OzkeyImeService
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell ime enable $ime
adb shell ime set $ime
adb logcat -c || true # not supported on every old emulator
adb shell am start -W -n uz.ozkey.app/.MainActivity
sleep 3
# A search field in system settings brings the keyboard up.
adb shell am start -W -a android.settings.APP_SEARCH_SETTINGS
sleep 8
if adb logcat -d -s AndroidRuntime:E | grep -q "uz.ozkey"; then
    adb logcat -d -s AndroidRuntime:E | tail -60
    exit 1
fi
adb shell dumpsys input_method | grep -E "mInputShown|mCurMethodId|mCurId" || true
adb shell dumpsys input_method | grep -q "mInputShown=true" || { echo "keyboard was not shown"; exit 1; }
