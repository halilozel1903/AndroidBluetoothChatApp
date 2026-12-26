#!/usr/bin/env bash
# Opens the app, runs the UI test on the emulator and copies its screenshots to screenshots/.
set -euo pipefail
PKG=com.halil.ozel.bluetoothchatapp

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell settings put global hide_error_dialogs 1
sleep 20
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter > /dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 > /dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false > /dev/null

# The app itself, with the Bluetooth of the emulator
adb logcat -c
for permission in "" android.permission.BLUETOOTH_CONNECT; do
  if [ -n "$permission" ]; then adb shell pm grant "$PKG" "$permission"; fi
  adb shell am start -W -n "$PKG/.MainActivity"
  sleep 6
  if adb logcat -d -s AndroidRuntime:E | grep -A 20 "FATAL EXCEPTION"; then exit 1; fi
  adb shell pidof "$PKG" > /dev/null
  adb shell am force-stop "$PKG"
done

adb shell am instrument -w "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee instrument.log
grep -q "^OK (" instrument.log
mkdir -p screenshots
for name in devices failed chat; do
  adb pull "/sdcard/Android/data/$PKG/files/$name.png" "screenshots/$name.png"
done
