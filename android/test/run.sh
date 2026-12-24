#!/bin/bash
# Проверка на эмуляторе: управляет страницей внутри приложения и шлёт настоящее push-уведомление
P=io.github.kar3m1.svoi; O=$PWD/out; mkdir -p $O; cd android/test
adb install -r ../app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $P android.permission.POST_NOTIFICATIONS; adb shell pm grant $P android.permission.RECORD_AUDIO
adb logcat -c; adb shell am start -W -n $P/.MainActivity; sleep 15
adb forward tcp:9222 localabstract:webview_devtools_remote_$(adb shell pidof $P)
npm i --silent ws web-push
timeout 240 node t.mjs $O 2>&1 | tee $O/test.log
adb logcat -d | grep -iE "AndroidRuntime|svoi|chromium|unifiedpush|c2dm" | tail -150 > $O/logcat.txt
true
