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
# The try-it field is at the bottom of the setup screen: scroll there and tap it.
size=$(adb shell wm size | tail -1 | grep -o "[0-9]*x[0-9]*")
width=${size%x*} height=${size#*x}
for _ in 1 2 3 4 5 6; do adb shell input swipe $((width / 2)) $((height * 3 / 4)) $((width / 2)) $((height / 4)) 150; sleep 1; done
adb shell uiautomator dump /sdcard/ui.xml
bounds=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep 'class="android.widget.EditText"' |
    sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p' | head -1)
[ -n "$bounds" ] || { echo "text field not found"; exit 1; }
set -- $bounds
adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2))
sleep 8
if adb logcat -d -s AndroidRuntime:E | grep -q "uz.ozkey"; then
    adb logcat -d -s AndroidRuntime:E | tail -60
    exit 1
fi
adb shell dumpsys input_method | grep -E "mInputShown|mCurMethodId|mCurId" || true
adb shell dumpsys input_method | grep -q "mInputShown=true" || { echo "keyboard was not shown"; exit 1; }
