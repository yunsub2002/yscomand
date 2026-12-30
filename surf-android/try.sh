#!/bin/bash
# 가상 폰에서 앱을 켜고 첫 화면과 경기 화면을 찍는다. 어느 단계든 오래 걸리면 끊고 다음으로 간다
A=com.yunsub2002.bigwavesurf
mkdir -p out
timeout 120 adb install -r out/bigwave-test.apk || { echo "INSTALL FAILED" > out/log.txt; exit 1; }
timeout 20 adb logcat -c
shot() { timeout 40 adb exec-out screencap -p > "$1"; }
timeout 40 adb shell am start -n $A/.GameActivity --ez light true
sleep 60; shot out/1_menu.png
timeout 20 adb shell am force-stop $A
timeout 40 adb shell am start -n $A/.GameActivity --ez light true --ez autoplay true
sleep 75; shot out/2_play.png
timeout 30 adb logcat -d | grep -E "AndroidRuntime|chromium|bigwavesurf" | tail -80 > out/log.txt
if [ -n "$(timeout 20 adb shell pidof $A)" ]; then echo "EMULATOR OK" >> out/log.txt; else echo "APP CLOSED" >> out/log.txt; exit 1; fi
