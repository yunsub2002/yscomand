#!/bin/bash
# 가상 폰에서 앱을 켜고 첫 화면과 경기 화면을 찍는다
A=com.yunsub2002.bigwavesurf
mkdir -p out
adb install -r out/bigwave-test.apk
adb logcat -c
adb shell am start -W -n $A/.GameActivity
sleep 75; adb exec-out screencap -p > out/1_menu.png
adb shell am force-stop $A
adb shell am start -W -n $A/.GameActivity --ez autoplay true
sleep 90; adb exec-out screencap -p > out/2_play.png
adb logcat -d | grep -E "AndroidRuntime|chromium" | tail -80 > out/log.txt
if adb shell pidof $A > /dev/null; then echo "EMULATOR OK" >> out/log.txt; else echo "APP CLOSED" >> out/log.txt; exit 1; fi
