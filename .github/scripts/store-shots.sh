#!/usr/bin/env bash
# Store screenshots: English made-up data (DemoEn), 1080x1920, clean status bar.
set -u
OUT=shots
mkdir -p "$OUT"
APK=$(ls out/*.apk | head -1)
PKG=net.kravos.sharo
adb install -r "$APK" > "$OUT/install.txt" 2>&1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell wm size 1080x1920
adb shell wm density 420
# clean status bar
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile hide >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
sleep 2
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity --ez demo_en true > "$OUT/start.txt" 2>&1
sleep 8
SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
W=${SIZE%x*}; H=${SIZE#*x}
shot() { adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $1" >> "$OUT/steps.txt"; }

# tap_text <text> : exact text/content-desc match, then "contains" match; "@edit:N" taps the N-th text field
tap_text() {
  rm -f "$OUT/ui.xml"
  for try in 1 2 3; do
    adb shell rm -f /sdcard/ui.xml
    DUMP=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1 | tr -d '\r')
    adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
    if [ -s "$OUT/ui.xml" ]; then break; fi
    echo "dump failed ($1, try $try): $DUMP" >> "$OUT/dump-errors.txt"
    sleep 3
  done
  python3 - "$1" "$OUT/ui.xml" ${2:+exact} <<'PY' > "$OUT/tap.txt"
import re, sys, xml.etree.ElementTree as ET
want, path = sys.argv[1], sys.argv[2]
try:
    root = ET.parse(path).getroot()
except Exception:
    sys.exit(0)
nodes = list(root.iter('node'))
def center(n):
    x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
    return (x1 + x2) // 2, (y1 + y2) // 2
hit = None
if want.startswith('@edit:'):
    edits = [n for n in nodes if n.get('class') == 'android.widget.EditText']
    i = int(want[6:])
    if i < len(edits): hit = edits[i]
else:
    hit = next((n for n in nodes if n.get('text') == want or n.get('content-desc') == want), None)
    if hit is None and len(sys.argv) < 4:
        hit = next((n for n in nodes if want in (n.get('text') or '') or want in (n.get('content-desc') or '')), None)
if hit is not None:
    print(*center(hit))
PY
  if [ -s "$OUT/tap.txt" ]; then
    adb shell input tap $(cat "$OUT/tap.txt")
    echo "tapped $1" >> "$OUT/steps.txt"
  else
    case "$1" in
      "Dodaj životinju"|"Novi podsetnik"|"Novi slučaj")
        # the FAB is drawn but uiautomator does not report it: tap its usual spot
        adb shell input tap $((W * 68 / 100)) $((H * 81 / 100))
        echo "tapped $1 (FAB position)" >> "$OUT/steps.txt"; sleep 2; return ;;
    esac
    echo "NOT FOUND: $1" >> "$OUT/steps.txt"
    N=$(grep -c "NOT FOUND" "$OUT/steps.txt")
    [ -s "$OUT/ui.xml" ] && cp "$OUT/ui.xml" "$OUT/notfound-$N.xml"
  fi
  sleep 2
}

scroll() { adb shell input swipe $((W / 2)) $((H * 3 / 4)) $((W / 2)) $((H / 4)) 400; sleep 2; }
back() { adb shell input keyevent KEYCODE_BACK; sleep 2; }
# scroll down until an exact text is visible, then tap it
tap_find() {
  for k in 1 2 3 4 5 6; do
    tap_text "$1" exact
    if ! tail -1 "$OUT/steps.txt" | grep -q "NOT FOUND"; then return; fi
    scroll
  done
}


shot 01-animals
tap_text "Max" exact
sleep 2
shot 02-max
for i in 1 2 3 4 5; do scroll; shot 0${i}-max-scroll-$i; done
for i in 1 2 3 4 5 6; do adb shell input swipe $((W / 2)) $((H / 4)) $((W / 2)) $((H * 3 / 4)) 300; done
sleep 1
tap_text "Share record"
shot 04-share-dialog
tap_text "PDF document"
sleep 5
shot 05-pdf-share
back
back
back
sleep 1
tap_text "Reminders" exact
shot 06-reminders
tap_text "Settings" exact
shot 07-settings
scroll; shot 07-settings-scroll
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity --es demo_mode SHELTER > /dev/null 2>&1
sleep 6
shot 08-shelter-animals
tap_text "Cases" exact
shot 09-cases
tap_text "Injured leg"
sleep 2
shot 10-case
scroll; shot 10-case-scroll
adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null
