#!/bin/bash
# Проверка на эмуляторе: управляет страницей внутри приложения и шлёт настоящее push-уведомление
P=io.github.kar3m1.svoi; O=$PWD/out; mkdir -p $O; cd android/test
adb shell settings put global hide_error_dialogs 1; adb shell settings put secure anr_show_background 0; sleep 20
adb install -r ../app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS; adb shell pm grant $P android.permission.RECORD_AUDIO
adb push cat.mp4 /sdcard/Download/cat.mp4; adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1; adb logcat -c; adb shell am start -W -n $P/.MainActivity; sleep 15
adb forward tcp:9222 localabstract:webview_devtools_remote_$(adb shell pidof $P)
npm i --silent ws web-push
timeout -k 5 200 node video.mjs $O 2>&1 | tee $O/test.log
timeout 20 adb logcat -d | grep -iE "AndroidRuntime|svoi|chromium|unifiedpush|c2dm" | tail -150 > $O/logcat.txt
true
