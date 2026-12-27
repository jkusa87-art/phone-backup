set -x
mkdir -p out; P=pl.paker.phonebackup
adb install android/app/build/outputs/apk/release/app-release.apk
shot() { sleep 2; adb exec-out screencap -p > out/$1.png; }
key() { for k in "$@"; do adb shell input keyevent $k; sleep 0.4; done; }
run() { adb shell am force-stop $P; adb shell wm size $1; adb shell wm density $2; sleep 5; adb shell am start -W -n $P/.MainActivity; sleep 5; }
adb logcat -c; adb shell settings put system accelerometer_rotation 0
run 1920x1080 320; shot 1zgoda
key 4; shot 2start
key 20; shot 3pilot
key 20 20 20 20; shot 4dol
key 22; shot 5prawo
key 20 20 20; shot 6dol
key 22; shot 7prawo2
key 20 20 20; shot 8dol
adb shell cmd uimode night yes; adb shell cmd locale set-app-locales $P --locales de; run 1920x1080 320; key 4; shot 9niem-ciemny; adb shell cmd uimode night no
adb shell cmd locale set-app-locales $P --locales pl
run 1920x1080 320; key 4; shot 10pl
adb shell pm disable-user --user 0 com.google.android.documentsui; adb shell pm disable-user --user 0 com.android.documentsui; key 20 22 20 20 20 23; shot 11bez-okna
run 1080x2340 420; key 4; shot 12tel
run 2340x1080 420; key 4; shot 13bok
adb logcat -d -s AndroidRuntime:E | tail -40 | tee out/log.txt
