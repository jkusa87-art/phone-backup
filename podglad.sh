set -x
mkdir -p out; P=pl.paker.phonebackup
adb install android/app/build/outputs/apk/release/app-release.apk
shot() { sleep 2; adb exec-out screencap -p > out/$1.png; }
key() { for k in "$@"; do adb shell input keyevent $k; sleep 0.4; done; }
run() { adb shell am force-stop $P; adb shell wm size $1; adb shell wm density $2; sleep 5; adb shell am start -W -n $P/.MainActivity; sleep 5; }
adb logcat -c; adb shell settings put system accelerometer_rotation 0
adb root; sleep 3
for d in com.google.android.documentsui com.android.documentsui; do adb shell pm disable-user --user 0 $d; done
run 1920x1080 320; key 4; key 20 22 20 20 20; shot 1przed
key 23; shot 2bez-okna
sleep 4; shot 3dalej
key 22 19; shot 4przywroc
key 23; shot 5bez-okna2
adb shell pidof $P > out/pid.txt
adb logcat -d -s AndroidRuntime:E | tail -40 | tee out/log.txt
