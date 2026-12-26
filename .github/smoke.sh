set -euo pipefail
package=ir.pxcommunity.scaniadtc
curl -fsSL --retry 3 https://github.com/ImSoheilPx/scaniadtc-app/releases/download/v0.2.0/scaniadtc-v0.2.0.apk -o "$RUNNER_TEMP/previous.apk"
adb install --no-streaming "$RUNNER_TEMP/previous.apk"
adb install --no-streaming -r artifact/*.apk
adb shell am start -W -n "$package/.MainActivity"
sleep 5
adb exec-out screencap -p > preview.png
adb shell pidof "$package"
adb shell uiautomator dump /sdcard/screen.xml
adb exec-out cat /sdcard/screen.xml | grep 'android.widget.EditText' > /dev/null
