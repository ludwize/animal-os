#!/usr/bin/env bash
# Install the play build, deny POST_NOTIFICATIONS, let a due reminder fire, check for crashes.
set -u
PKG=net.kravos.sharo
APK=app/build/outputs/apk/play/release/app-play-release.apk
adb install -r "$APK"
adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS || true
adb shell pm set-permission-flags $PKG android.permission.POST_NOTIFICATIONS user-fixed || true
echo "--- permission state:"
adb shell dumpsys package $PKG | grep -A1 POST_NOTIFICATIONS | head -4
adb logcat -c
# demo data has a reminder 2 h overdue; starting the app schedules an alarm for it right away
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity --ez demo true
sleep 10
# also run the WorkManager safety net (ReminderWorker -> fireDue)
for j in 0 1 2 3 4 5 6; do adb shell cmd jobscheduler run -f $PKG $j >/dev/null 2>&1 || true; done
sleep 10
# fire the alarm receiver directly as well
adb root >/dev/null 2>&1; sleep 3
adb shell am broadcast -n $PKG/com.ludwize.animalcare.remind.AlarmReceiver -a com.ludwize.animalcare.FIRE || true
# and wait past the next minute, with the app in the background
adb shell input keyevent KEYCODE_HOME
sleep 75
PID=$(adb shell pidof $PKG | tr -d '\r')
echo "--- pid after 75 s in background: '${PID}' (empty can mean Android stopped an idle app, not a crash)"
adb logcat -d > logcat.txt
echo "--- crashes:"
if grep -n -A 30 "FATAL EXCEPTION" logcat.txt | grep -B2 -A30 "$PKG\|com.ludwize"; then echo "RESULT: CRASH"; exit 1; fi
echo "none"
echo "--- app log:"
grep -E "AnimalOS|AlarmReceiver|ReminderWorker" logcat.txt | tail -40
echo "--- notifications posted by the app (expected none):"
adb shell dumpsys notification --noredact | grep -c "pkg=$PKG" || true
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity
sleep 5
echo "--- reopened, pid: $(adb shell pidof $PKG | tr -d '\r')"
echo "RESULT: NO CRASH"
