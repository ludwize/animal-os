#!/usr/bin/env bash
# Installs the APK on the emulator, seeds demo data, walks every screen, records screenshots, notifications and crashes.
set -u
OUT=smoke
mkdir -p "$OUT"
APK=$(ls out/*.apk | head -1)
# Package ID differs per flavor (github: com.ludwize.animalcare, play: net.kravos.sharo).
PKG=${PKG:-com.ludwize.animalcare}

adb install -r "$APK" > "$OUT/install.txt" 2>&1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
# play flavor asks the user for exact alarms; grant it here like the user would in Alarms & reminders
adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb logcat -c
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity --ez demo true > "$OUT/start.txt" 2>&1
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
# back to the top of a scrolled page (Settings keeps its scroll position between tabs)
scroll_top() { for k in 1 2 3 4 5 6; do adb shell input swipe $((W / 2)) $((H / 4)) $((W / 2)) $((H * 3 / 4)) 200; done; sleep 2; }
back() { adb shell input keyevent KEYCODE_BACK; sleep 2; }
scroll_up() { adb shell input swipe $((W / 2)) $((H / 4)) $((W / 2)) $((H * 3 / 4)) 400; sleep 1; }
# scroll down (small steps) until a text is on screen, without tapping it
see_until() {
  for k in 1 2 3 4 5 6 7 8; do
    adb shell rm -f /sdcard/ui.xml
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    if adb shell cat /sdcard/ui.xml 2>/dev/null | grep -q "text=\"$1\""; then
      # the text may sit right above the bottom bar: two more small steps so the whole card shows
      for j in 1 2; do adb shell input swipe $((W / 2)) $((H * 3 / 5)) $((W / 2)) $((H * 2 / 5)) 400; sleep 1; done
      echo "seen $1" >> "$OUT/steps.txt"; return
    fi
    adb shell input swipe $((W / 2)) $((H * 3 / 5)) $((W / 2)) $((H * 2 / 5)) 400; sleep 2
  done
  echo "NOT SEEN: $1" >> "$OUT/steps.txt"
}
# scroll down until an exact text is visible, then tap it
tap_find() {
  for k in 1 2 3 4 5 6; do
    tap_text "$1" exact
    if ! tail -1 "$OUT/steps.txt" | grep -q "NOT FOUND"; then return; fi
    scroll
  done
}

shot 01-animals

# --- rotation: an open form and what was typed must survive the activity being recreated
ROT_FAIL=0
: > "$OUT/rotation.txt"
ui_has() {
  adb shell rm -f /sdcard/ui.xml
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb shell cat /sdcard/ui.xml 2>/dev/null | grep -qE "text=\"[^\"]*$1"
}
display_size() { adb shell dumpsys window displays | grep -m1 -oE 'cur=[0-9]+x[0-9]+' | tr -d '\r'; }
rotate() { adb shell settings put system user_rotation $1; sleep 4; }
fresh_app() {
  adb shell am force-stop $PKG
  adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity >/dev/null 2>&1
  sleep 4
}
# rot_check <name> <typed text>: turn the phone to landscape and back, the text must still be in the open form
rot_check() {
  if ! ui_has "$2"; then echo "FAIL $1: text was not typed, test could not run" >> "$OUT/rotation.txt"; ROT_FAIL=1; return; fi
  rotate 1
  local land=$(display_size)
  shot "r-$1-landscape"
  rotate 0
  shot "r-$1-portrait"
  if ui_has "$2"; then echo "OK $1 (landscape was $land)" >> "$OUT/rotation.txt"
  else echo "FAIL $1: text lost after rotation (landscape was $land)" >> "$OUT/rotation.txt"; ROT_FAIL=1; fi
}
type_in_first_field() { tap_text "@edit:0"; adb shell input text "$1"; sleep 2; }
adb shell settings put system accelerometer_rotation 0
rotate 0

fresh_app; tap_text "Dodaj životinju"; type_in_first_field RotA; rot_check animal-form RotA

# same form, now with the whole process killed in the background (Android does that when memory is low)
adb shell input keyevent KEYCODE_HOME; sleep 3
adb shell am kill $PKG; sleep 2
if [ -z "$(adb shell pidof $PKG | tr -d '\r')" ]; then
  adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $PKG/com.ludwize.animalcare.ui.MainActivity >/dev/null 2>&1
  sleep 5
  shot r-process-killed
  if ui_has RotA; then echo "OK animal-form after process was killed" >> "$OUT/rotation.txt"
  else echo "FAIL animal-form: text lost after process was killed" >> "$OUT/rotation.txt"; ROT_FAIL=1; fi
else
  echo "SKIPPED process kill: process still alive after am kill" >> "$OUT/rotation.txt"
fi

fresh_app; tap_text "Lola"; tap_find "Besnilo"; type_in_first_field RotB; rot_check health-form RotB
fresh_app; tap_text "Lola"; tap_find "Apoquel — 1/2 tablete"; type_in_first_field RotC; rot_check treatment-form RotC
fresh_app; tap_text "Podsetnici"; tap_text "Novi podsetnik"; type_in_first_field RotD; rot_check reminder-form RotD
fresh_app; tap_text "Slučajevi"; tap_text "Novi slučaj"; type_in_first_field RotE; rot_check case-form RotE
fresh_app; tap_text "Slučajevi"; tap_text "Povreda noge"; type_in_first_field RotF; rot_check case-note RotF
rotate 0

# --- landscape typing: with the keyboard open you must see what you type. A tall keyboard leaves only a
# strip at the top, so the app shows the typed line there. The screen is set up like a phone where only the
# top 174 of 1080 pixels stay free above the keyboard (the emulator's keyboard is lower than that, so the
# limit is checked on the positions of the texts).
LAND_FAIL=0
: > "$OUT/landscape.txt"
START_W=$W; START_H=$H
CURSOR='|'
# the texts on screen, one per line (ui_has takes a regular expression, where the cursor means "or")
texts() { adb shell rm -f /sdcard/ui.xml; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml 2>/dev/null | tr '>' '\n' | grep -E 'text="[^"]+"'; }
on_screen() { texts | grep -oE 'text="[^"]+"' | grep -qF -- "$1"; }
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell wm size 1080x2400
adb shell wm density 450
adb shell settings put system font_scale 1.3
sleep 3
STRIP=174
# bottom edge of the first text on screen that contains $1
bottom() { texts | grep -F -- "$1" | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+\]"' | grep -oE '[0-9]+'; }
in_strip() {
  local y=$(bottom "$2")
  if [ -n "$y" ] && [ "$y" -le $STRIP ]; then say "OK $1: '$2' ends at y=$y, inside the top $STRIP"
  else fail "$1: '$2' ends at y=${y:-not found}, not inside the top $STRIP"; fi
}
# visible height of the Save button's text: less than in the normal top bar means its letters are cut off
save_height() { texts | grep -F 'text="Sačuvaj"' | head -1 | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | tr '\n' ' ' | awk '{print $4-$2}'; }
# W and H drive the taps and swipes of the helpers: follow the current screen
resize() { local s=$(display_size); s=${s#cur=}; W=${s%x*}; H=${s#*x}; }
turn() { rotate $1; resize; }
keyboard_open() { adb shell dumpsys input_method | grep -q "mInputShown=true"; }
say() { echo "$*" >> "$OUT/landscape.txt"; }
fail() { say "FAIL $*"; LAND_FAIL=1; }
# line_check <name> <expected text before and after the cursor>: the typing line is on screen
line_check() {
  if on_screen "$2"; then say "OK $1: typing line shows $2 at $(texts | grep -F -- "$2" | grep -oE 'bounds="[^"]*"' | head -1)"
  else fail "$1: no typing line with $2"; fi
}
# land_check <name> <typed text>: a field was just tapped in landscape
land_check() {
  sleep 4
  say "== $1 (screen ${W}x${H})"
  shot "l-$1-empty"
  adb shell input text "$2"; sleep 2
  shot "l-$1-typed"
  keyboard_open || fail "$1: keyboard did not open"
  line_check "$1" "$2$CURSOR"
  in_strip "$1" "$2$CURSOR"
  local in_bar=""
  if [ "$1" != case-note ]; then in_strip "$1" "Sačuvaj"; in_bar=$(save_height); fi
  if [ "$1" = animal-name ]; then
    # move the cursor a letter back and type: the line follows the cursor
    adb shell input keyevent KEYCODE_DPAD_LEFT; sleep 2; adb shell input text X; sleep 2
    shot "l-$1-middle"
    line_check "$1-middle" "${2:0:-1}X$CURSOR${2: -1}"
  fi
  back   # closes the keyboard
  shot "l-$1-closed"
  if on_screen "$CURSOR"; then fail "$1: typing line still there with the keyboard closed"; fi
  if [ -n "$in_bar" ]; then
    local normal=$(save_height)
    if [ "$in_bar" -ge "$normal" ]; then say "OK $1: Sačuvaj is whole (${in_bar} px in the typing bar, ${normal} px normally)"
    else fail "$1: Sačuvaj is cut off (${in_bar} px in the typing bar, ${normal} px normally)"; fi
  fi
  if ui_has "${2:0:3}"; then say "OK $1: text is in the form"; else fail "$1: typed text did not reach the form"; fi
  turn 0
}
# Each form is opened upright and then the phone is turned; the open form stays.
resize
fresh_app; tap_text "Dodaj životinju"; sleep 2; turn 1; tap_text "@edit:0"; land_check animal-name LandA
fresh_app; tap_text "Podsetnici"; tap_text "Novi podsetnik"; sleep 2; turn 1; tap_text "@edit:0"; land_check reminder-title LandB
fresh_app; tap_text "Slučajevi"; tap_text "Povreda noge"; turn 1; tap_find "@edit:0"; land_check case-note LandC
# a much bigger keyboard compared to the screen (higher density): only a strip is left above it
fresh_app; tap_text "Dodaj životinju"; sleep 2; turn 1; adb shell wm density 600; sleep 5; tap_text "@edit:0"; land_check tall-animal LandD
adb shell wm density 450; sleep 3; resize
# portrait keeps the normal top bar
fresh_app; tap_text "Dodaj životinju"; sleep 2; tap_text "@edit:0"; sleep 4
adb shell input text LandP; sleep 2
shot l-portrait
say "== portrait (screen ${W}x${H})"
keyboard_open || fail "portrait: keyboard did not open"
if on_screen "$CURSOR"; then fail "portrait: typing line shown"; else say "OK portrait: normal top bar"; fi
adb shell settings put secure show_ime_with_hard_keyboard 0
adb shell wm size reset
adb shell wm density reset
adb shell settings put system font_scale 1.0
W=$START_W; H=$START_H
sleep 3
fresh_app

# --- animal detail
tap_text "Lola"
sleep 2
shot 10-lola
# vet PDF: build it and open the share sheet
tap_text "Podeli karton"
shot 18-share-dialog
tap_text "PDF dokument"
sleep 5
shot 19-pdf-share
# release builds can't be read with run-as, so the app logs the file it made
adb logcat -d | grep -E "pdf ok|pdf failed" -A3 > "$OUT/pdf.txt" 2>&1 || true
back
sleep 1
tap_find "Besnilo"
shot 20-health-edit
scroll; shot 21-health-edit-scroll
back
tap_find "Apoquel — 1/2 tablete"
shot 22-treatment-edit
scroll; shot 23-treatment-edit-scroll
back
for i in 1 2 3 4 5; do scroll; shot 1${i}-lola-scroll; done
back

# --- new animal through the form
tap_text "Dodaj životinju"
shot 30-animal-new
tap_text "@edit:0"
adb shell input text "Rex"
sleep 1
shot 31-animal-new-filled
tap_text "Sačuvaj"
sleep 2
shot 32-rex-detail
tap_text "Dodaj"          # first "Dodaj" on the detail page = new reminder
shot 33-reminder-new
tap_text "@edit:0"
adb shell input text "Test"
tap_text "Sačuvaj"
sleep 2
shot 34-rex-with-reminder
back

# --- reminders
tap_text "Podsetnici"
sleep 2
shot 40-reminders
tap_text "Kupiti hranu (Lola)"
shot 42-reminder-edit
tap_text "Urađeno"
sleep 2
shot 43-reminders-after-done
scroll; shot 41-reminders-scroll

# --- cases
tap_text "Slučajevi"
sleep 2
shot 50-cases
tap_text "Povreda noge"
shot 51-case-detail
scroll; shot 52-case-detail-scroll
back
tap_text "Zatvoreni"
shot 53-cases-closed
tap_text "Novi slučaj"
shot 54-case-new
scroll; shot 55-case-new-scroll
back

# --- settings
tap_text "Podešavanja"
sleep 3
shot 60-settings
tap_text "Svetla"
sleep 2
scroll; shot 61-settings-scroll-light
sleep 2
tap_text "Životinje"
sleep 2
shot 62-animals-light
tap_text "Lola"
sleep 2
shot 63-lola-light
back
# shelters link under the animal list
for i in 1 2 3; do scroll; done
shot 64-animals-bottom-shelters
tap_text "Podešavanja"
tap_text "Tamna"
# shelters card near the bottom of Settings; tapping it opens the browser (or a toast if none)
see_until "Azili i udomljavanje"
shot 65-settings-shelters
tap_text "Azili i udomljavanje" exact
sleep 5
shot 66-shelters-opened
adb shell dumpsys activity activities | grep -m3 -E "topResumedActivity|mResumedActivity" > "$OUT/shelters-open.txt" 2>&1 || true
adb logcat -d | grep -E "shelters open:|act=android.intent.action.VIEW" | tail -5 >> "$OUT/shelters-open.txt" 2>&1 || true
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity >/dev/null 2>&1
sleep 2
# back to the top of Settings, where the language chips are
for i in 1 2 3 4 5 6; do scroll_up; done

# --- English: switch the app language, check the main screens
scroll_top
tap_text "English"
sleep 4
shot 70-settings-en
tap_text "Animals"
sleep 2
shot 71-animals-en
tap_text "Lola"
sleep 2
shot 72-lola-en
scroll; shot 73-lola-en-scroll
back
tap_text "Reminders"
sleep 2
shot 74-reminders-en
tap_text "Cases"
sleep 2
shot 75-cases-en
tap_text "Settings"
sleep 2
scroll; shot 76-settings-en-scroll
see_until "Shelters and adoption"
shot 76b-settings-en-shelters
for i in 1 2 3 4 5 6; do scroll_up; done
# owner mode hides the Cases tab (reopen Settings so the Mode chips are on screen)
tap_text "Animals"
tap_text "Settings"
sleep 2
tap_text "Owner (my pets)"
sleep 2
shot 77-owner-mode
tap_text "Animals"
sleep 2
shot 78-animals-owner
tap_text "Settings"
tap_text "Shelter or rescue centre"
sleep 1

# --- Spanish, Italian, French on a small phone screen (about 360 dp wide), so long words that break buttons show up
adb shell wm size 720x1280
adb shell wm density 320
sleep 4
PREV_ANIMALS="Animals"; PREV_SETTINGS="Settings"
found_last() { ! tail -1 "$OUT/steps.txt" | grep -q "NOT FOUND"; }
lang_pass() {
  local code=$1 chip=$2 animals=$3 reminders=$4 cases=$5 settings=$6 share=$7 pdf=$8 shelters=$9
  # reopen Settings from the top so the language chips can be found
  tap_text "$PREV_ANIMALS"
  tap_text "$PREV_SETTINGS"
  sleep 2
  scroll_top
  tap_find "$chip"
  sleep 4
  shot "a0-$code-settings"
  scroll; shot "a1-$code-settings-scroll"
  scroll; shot "a2-$code-settings-scroll"
  tap_text "$animals"
  sleep 2
  shot "b0-$code-animals"
  tap_text "Lola"
  sleep 2
  shot "b1-$code-lola"
  tap_text "$share"
  if found_last; then
    shot "b4-$code-share-dialog"
    tap_text "$pdf"
    if found_last; then sleep 5; shot "b5-$code-pdf-share"; back; else back; fi
  fi
  scroll; shot "b2-$code-lola-scroll"
  scroll; shot "b3-$code-lola-scroll"
  back
  tap_text "$reminders"
  sleep 2
  shot "c0-$code-reminders"
  scroll; shot "c1-$code-reminders-scroll"
  tap_text "$cases"
  sleep 2
  shot "d0-$code-cases"
  tap_text "Povreda noge"
  if found_last; then shot "d1-$code-case-detail"; back; fi
  # shelters link under the animal list opens the page in this language
  tap_text "$animals"
  sleep 2
  tap_find "$shelters"
  sleep 4
  adb logcat -d | grep "shelters open:" | tail -1 | sed "s/^/$code: /" >> "$OUT/shelters-lang.txt"
  adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity >/dev/null 2>&1
  sleep 2
  tap_text "$settings"
  sleep 2
  PREV_ANIMALS=$animals; PREV_SETTINGS=$settings
  echo "language pass $code done" >> "$OUT/steps.txt"
}
lang_pass es "Español" "Animales" "Recordatorios" "Casos" "Ajustes" "Compartir historial" "Documento PDF" "Refugios y adopción"
lang_pass it "Italiano" "Animali" "Promemoria" "Casi" "Impostazioni" "Condividi libretto" "Documento PDF" "Rifugi e adozioni"
lang_pass fr "Français" "Animaux" "Rappels" "Dossiers" "Paramètres" "Partager le carnet" "Document PDF" "Refuges et adoption"
adb shell wm size reset
adb shell wm density reset
sleep 3

# --- notifications: the demo has an overdue reminder; run the WorkManager safety net once
adb shell cmd jobscheduler run -f $PKG 0 >/dev/null 2>&1 || true
for j in 1 2 3 4 5 6; do adb shell cmd jobscheduler run -f $PKG $j >/dev/null 2>&1 || true; done
sleep 6
adb shell dumpsys notification --noredact > "$OUT/notifications-full.txt" 2>&1
grep -n -A 12 "pkg=$PKG" "$OUT/notifications-full.txt" | head -120 > "$OUT/notifications.txt" || true
rm -f "$OUT/notifications-full.txt"
adb exec-out run-as $PKG cat files/data.json > "$OUT/data.json" 2>/dev/null || true

# --- first-run intro: fresh data, no demo (emulator is English)
adb shell pm clear $PKG >/dev/null 2>&1
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb shell am start -W -n $PKG/com.ludwize.animalcare.ui.MainActivity >> "$OUT/start.txt" 2>&1
sleep 6
shot 80-intro
scroll; shot 81-intro-scroll
tap_text "Get started"
sleep 2
shot 82-after-intro

PID=$(adb shell pidof $PKG | tr -d '\r')
echo "pid=$PID" > "$OUT/status.txt"
adb logcat -d > "$OUT/logcat.txt"
grep -n -A 40 "FATAL EXCEPTION" "$OUT/logcat.txt" > "$OUT/crash.txt" || true
grep -E "pdf ok|pdf failed" "$OUT/logcat.txt" > "$OUT/pdf-all.txt" || true
grep -n -E "AnimalOS|AndroidRuntime|com.ludwize|net.kravos.sharo" "$OUT/logcat.txt" | tail -400 > "$OUT/app-log.txt" || true
if [ -s "$OUT/crash.txt" ]; then echo "CRASH" >> "$OUT/status.txt"; fi
rm -f "$OUT/logcat.txt" "$OUT/ui.xml" "$OUT/tap.txt"
cat "$OUT/status.txt" "$OUT/steps.txt"
echo "--- vet pdf:"; cat "$OUT/pdf.txt" 2>/dev/null
echo "--- shelters link:"; cat "$OUT/shelters-open.txt" "$OUT/shelters-lang.txt" 2>/dev/null
echo "--- vet pdf, all languages:"; cat "$OUT/pdf-all.txt" 2>/dev/null
echo "--- rotation:"; cat "$OUT/rotation.txt"
echo "--- landscape typing:"; cat "$OUT/landscape.txt"
if [ "$LAND_FAIL" != 0 ]; then echo "::error::typed text is not visible / not saved while typing in landscape"; exit 1; fi
if [ "$ROT_FAIL" != 0 ]; then echo "::error::typed input was lost when the screen rotated"; exit 1; fi
exit 0
