#!/bin/bash
# Drives Nuvio Prime in an emulator: install, open, skip sign-in, pick a profile, open Home.
# Leaves logcat.txt, ui*.xml and steps.txt in the current folder.
set +e
# A dead emulator makes adb wait forever: give each call three minutes, and stop once the device is gone.
adb() { timeout 180 adb "$@"; }
alive() { [ "$(timeout 20 adb get-state 2>/dev/null)" = device ] || { echo "== emulator died before: $1" >> steps.txt; exit 1; }; }
APK=${1:-NuvioPrime-universal.apk}
MODE=${2:-phone}   # phone, or tv: a landscape 1920x1080 screen at TV density, driven with the D-pad

key() { adb shell input keyevent "$1"; sleep "${2:-0.9}"; }
open_app() { adb shell am start -n "$PKG/com.nuvio.tv.MainActivity" >/dev/null 2>&1; }
in_front() { adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' | grep -q "$PKG"; }
gfx() { # $1 = label: frame-time stats since the last reset
  echo "== frames $1:" >> steps.txt
  adb shell dumpsys gfxinfo "$PKG" | grep -E "Total frames rendered|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile|Slow UI thread|Slow bitmap|Slow issue draw|Frame deadline missed" >> steps.txt
  adb shell dumpsys gfxinfo "$PKG" reset >/dev/null
}

dump() { # $1 = name
  alive "$1"
  echo "$(date +%T) $1, host free: $(free -m | awk '/Mem/{print $7}') MB"
  adb exec-out screencap -p > "shot-$1.png" 2>/dev/null
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "ui-$1.xml" >/dev/null 2>&1
  echo "== screen $1:" >> steps.txt
  grep -q splashscreen_icon_view "ui-$1.xml" 2>/dev/null && echo "SPLASH STUCK over the app" >> steps.txt
  grep -o 'text="[^"]*"\|content-desc="[^"]*"' "ui-$1.xml" 2>/dev/null | grep -v '=""' | head -40 >> steps.txt
}

tap_text() { # $1 = text (regex), $2 = screen file; taps the centre of the first match
  local b
  b=$(python3 - "$1" "$2" <<'EOF'
import re,sys
pat=re.compile(sys.argv[1]); s=open(sys.argv[2]).read() if __import__('os').path.exists(sys.argv[2]) else ''
for m in re.finditer(r'<node [^>]*>', s):
    n=m.group(0)
    t=re.search(r'text="([^"]*)"',n); d=re.search(r'content-desc="([^"]*)"',n)
    if (t and pat.search(t.group(1))) or (d and pat.search(d.group(1))):
        x1,y1,x2,y2=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())
        print((x1+x2)//2,(y1+y2)//2); break
EOF
)
  if [ -n "$b" ]; then echo "tap '$1' at $b" >> steps.txt; adb shell input tap $b; return 0; fi
  echo "no '$1' on screen" >> steps.txt; return 1
}

: > steps.txt
# A test build is older than the latest release, and the update offer would cover what this looks at.
[ "$MODE" = player ] && { adb root; sleep 3; adb wait-for-device; adb shell 'setenforce 0; h=/data/local/tmp/hosts; printf "127.0.0.1 localhost\n127.0.0.1 api.github.com\n" > $h; chmod 644 $h; mount -o bind $h /system/etc/hosts && echo "no update offers"; grep github /system/etc/hosts'; } >> steps.txt 2>&1
adb install -r -g "$APK" >> steps.txt 2>&1 || adb install -r "$APK" >> steps.txt 2>&1
adb shell getprop ro.product.cpu.abilist >> steps.txt
PKG=$(adb shell pm list packages | grep -o 'com.nuvio.tv.prime[a-z.]*' | head -1)
echo "package $PKG" >> steps.txt
adb logcat -c
# Streamed, so the log survives when the emulator itself dies.
# Opened again whenever the link drops: `adb root` below ends it, and the crashes after that went unseen.
{ while :; do command adb logcat -v threadtime; sleep 1; done; } >> logcat.txt 2>/dev/null &
LOGCAT=$!
freezes() { command adb shell 'for f in /data/anr/*; do echo "== $f"; sed -n "/^\"main\"/,/^\$/p;/^Subject/p;/^Cmd line/p" $f | head -90; done' > anr.txt 2>/dev/null; }
trap 'freezes; kill $LOGCAT; pkill -f "adb logcat"' EXIT
adb shell am start -W -n "$PKG/com.nuvio.tv.MainActivity" >> steps.txt 2>&1 \
  || adb shell monkey -p "$PKG" -c android.intent.category.LEANBACK_LAUNCHER 1
sleep 30
dump 1-start
tap_text 'Not Now, Just Use the App|Continue without account' ui-1-start.xml
sleep 12
dump 2-after-signin
# First start asks Essential or Advanced: Advanced has every page and setting.
tap_text '^Advanced$' ui-2-after-signin.xml && { sleep 15; dump 2-after-signin; }
# Then the Home layout: keep the one it picked.
tap_text '^Continue$' ui-2-after-signin.xml && { sleep 15; dump 2-after-signin; }
# Profile picker: try the usual labels, else press OK on whatever has focus.
tap_text 'Profile|Who.s watching|Main|Default|Guest|Kids' ui-2-after-signin.xml || adb shell input keyevent KEYCODE_DPAD_CENTER
sleep 25
dump 3-after-profile
if [ "$MODE" != phone ]; then
  # Compile with the app's baseline profile, as a box does after its first idle maintenance,
  # so frame and launch numbers reflect what people get rather than a cold JIT.
  adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE -n "$PKG/androidx.profileinstaller.ProfileInstallReceiver" >/dev/null 2>&1
  sleep 2
  echo "profile compile: $(adb shell cmd package compile -f -m speed-profile "$PKG" | tr '\n' ' ')" >> steps.txt
  adb shell am force-stop "$PKG"; sleep 2
  adb shell am start -n "$PKG/com.nuvio.tv.MainActivity" >/dev/null 2>&1; sleep 12
  # Signed in on the portrait screen (taps map wrongly on an overridden size); now switch to a TV-shaped screen.
  adb shell settings put system accelerometer_rotation 0
  # Until the device says it is a television, the app takes it for a phone held sideways (MobileMode.isPhoneDevice).
  adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
  # The TV features go into a list the system reads as it starts (put over the real file: nothing on the image changes).
  adb shell 'setenforce 0; f=/system/etc/permissions/platform.xml; t=/data/local/tmp/platform.xml
    sed "s|</permissions>|<feature name=\"android.hardware.type.television\"/><feature name=\"android.software.leanback\"/></permissions>|" $f > $t
    chmod 644 $t; mount -o bind $t $f && echo mounted' >> steps.txt 2>&1
  adb shell locksettings set-disabled true >> steps.txt 2>&1
  adb shell setprop persist.sys.timezone America/Los_Angeles
  adb shell stop; sleep 3; adb shell setprop sys.boot_completed 0; adb shell start
  for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done
  sleep 20; 
  # Asleep, the screen takes no presses, and Android calls that the app's freeze.
  adb shell svc power stayon true; adb shell settings put system screen_off_timeout 2147483647
  adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
  echo "tv features: $(adb shell pm list features | grep -cE 'leanback$|type.television$')" >> steps.txt
  echo "television: $(adb shell dumpsys uimode | grep -oE 'mDefaultUiModeType=[0-9]+|mCurUiMode=0x[0-9a-f]+' | tr '\n' ' ')" >> steps.txt
  adb shell cmd package set-home-activity "$PKG/com.nuvio.tv.MainActivity" >> steps.txt 2>&1
  # The phone's own launcher comes forward each time the phone's status bar restarts, so it goes.
  adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >> steps.txt 2>&1
  adb shell wm size 1920x1080   # wider than tall, so the app picks the TV layout
  adb shell wm density 320
  sleep 3
  adb shell am force-stop "$PKG"; adb shell rm -f "/data/data/$PKG/shared_prefs/launcher_safe_mode.xml"
  adb shell am start -n "$PKG/com.nuvio.tv.MainActivity" >/dev/null 2>&1
  sleep 25
  echo "tv mode: $(adb shell wm size | tr '\n' ' ') $(adb shell wm density | tr '\n' ' ')" >> steps.txt
  sleep 10
  # The screen can stay black after that restart until a press is refused and the app is opened again. One press here, so no page is blamed.
  key KEYCODE_DPAD_UP 14; echo "focus after the restart: $(adb shell dumpsys window | grep -m1 mCurrentFocus)" >> steps.txt
  in_front || { open_app; sleep 14; }
  dump 3b-tv
  # The launcher setup wizard may show in the TV layout: focus starts on the main button, Skip sits below it.
  for i in 1 2 3 4; do
    grep -qE 'text="(Skip this step|Skip)"' ui-3b-tv.xml || break
    key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_CENTER 4
    dump 3b-tv
  done
  adb shell dumpsys gfxinfo "$PKG" reset >/dev/null
  dump 4-home
  # Safe Mode counts a kill in the first 90 seconds as a crash, so its count goes with each one.
  fresh() { adb shell am force-stop "$PKG"; adb shell rm -f "/data/data/$PKG/shared_prefs/launcher_safe_mode.xml"; sleep 1; open_app; sleep 14; for n in 1 2 3; do in_front && sleep "${1:-0}" && in_front && break; echo "fresh: not in front, opening again" >> steps.txt; open_app; sleep 14; done; }
  case "$MODE" in guide|detail|player) source "$(dirname "$0")/ui_steps.sh"; source "$(dirname "$0")/${MODE}_drive.sh"; exit 0;; esac
  for i in 1 2 3; do key KEYCODE_DPAD_DOWN 1.2; done
  for i in 1 2 3 4 5 6; do key KEYCODE_DPAD_RIGHT 0.8; done
  dump 5-browse
  gfx browse-single-presses
  # Rest on the card: it opens to 16:9 after 7 seconds, then its trailer plays.
  sleep 8
  dump 5b-card-open
  sleep 10
  dump 5c-card-trailer
  for i in $(seq 1 14); do key KEYCODE_DPAD_RIGHT 0.08; done
  sleep 2
  dump 6-held-right
  gfx held-key
  for i in $(seq 1 12); do key KEYCODE_DPAD_DOWN 0.1; done
  for i in $(seq 1 12); do key KEYCODE_DPAD_UP 0.1; done
  sleep 2
  dump 6b-held-down-up
  gfx held-down-up
  fresh
  key KEYCODE_DPAD_DOWN 1.5; key KEYCODE_DPAD_CENTER 8
  dump 7-detail
  gfx detail
  key KEYCODE_BACK 3
  dump 8-back-home
  # Side menu pages, each from a fresh start: the menu opens on Home, so count down from there.
  open_menu_item() { # $1 = steps down from Home, $2 = name
    fresh
    for i in $(seq 1 10); do key KEYCODE_DPAD_LEFT 0.4; done
    dump "$2-menu"
    for i in $(seq 1 "$1"); do key KEYCODE_DPAD_DOWN 0.6; done
    key KEYCODE_DPAD_CENTER 7
    dump "$2"
    key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_RIGHT 1; key KEYCODE_DPAD_DOWN 1
    dump "$2-moved"
    echo "front: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity')" >> steps.txt
  }
  open_menu_item 1 11-search
  open_menu_item 2 12-library
  open_menu_item 3 13-apps
  open_menu_item 4 14-livetv
  open_menu_item 5 15-sports
  open_menu_item 6 16-onetube
  open_menu_item 7 17-music
  open_menu_item 8 18-settings
  # Every look: Home as it opens, a row down, and Settings.
  for look in NOTFLIX ECLIPSE CINEMA NUVIO_ONE LEGACY PRIME; do
    echo "== look: $(adb shell content call --uri "content://$PKG.phonesettings" --method look --arg $look)" >> steps.txt
    fresh; dump "30-$look-home"
    key KEYCODE_DPAD_DOWN 1.5; key KEYCODE_DPAD_DOWN 1.5; key KEYCODE_DPAD_RIGHT 4; dump "30-$look-row"
    # The menu: opened with Back, two entries along (across the top or down the side), then its page.
    fresh; key KEYCODE_BACK 2; key KEYCODE_DPAD_DOWN 0.8; [ "$look" = NOTFLIX ] || [ "$look" = ECLIPSE ] && { key KEYCODE_BACK 2; key KEYCODE_DPAD_RIGHT 0.8; key KEYCODE_DPAD_RIGHT 0.8; }
    dump "30-$look-menu"; key KEYCODE_DPAD_CENTER 6; dump "30-$look-page"
  done
  # A full backup made and put back with its PIN, through the pages a person uses.
  open_menu_item 8 40-settings
  fresh
  for i in $(seq 1 10); do key KEYCODE_DPAD_LEFT 0.4; done
  for i in $(seq 1 8); do key KEYCODE_DPAD_DOWN 0.6; done
  key KEYCODE_DPAD_CENTER 6; key KEYCODE_DPAD_RIGHT 1
  key KEYCODE_DPAD_DOWN 0.8; key KEYCODE_DPAD_DOWN 0.8; key KEYCODE_DPAD_CENTER 2; dump 41-backups
  key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_CENTER 2; adb shell input text 482913; sleep 1; dump 42-pin
  key KEYCODE_ENTER 25; dump 43-saved
  # On a TV: past Full Backup to Your Phone and Save a Backup.
  key KEYCODE_DPAD_DOWN 0.8; key KEYCODE_DPAD_DOWN 0.8; key KEYCODE_DPAD_DOWN 0.8; key KEYCODE_DPAD_CENTER 3; dump 44-pick
  key KEYCODE_DPAD_CENTER 3; adb shell input text 482913; sleep 1; dump 45-restore-pin
  before=$(adb shell pidof "$PKG"); key KEYCODE_ENTER 6; dump 46-restoring; sleep 35
  echo "restore: process $before became $(adb shell pidof "$PKG")" >> steps.txt
  dump 47-restored
  # Warm start back from Home, then a cold start after a force stop: launch times in ms.
  echo "== launch times" >> steps.txt
  adb shell input keyevent KEYCODE_HOME; sleep 3
  adb shell am start -W -n "$PKG/com.nuvio.tv.MainActivity" | grep -E "LaunchState|TotalTime|WaitTime" | sed 's/^/warm: /' >> steps.txt
  sleep 5; adb shell am force-stop "$PKG"; adb shell rm -f "/data/data/$PKG/shared_prefs/launcher_safe_mode.xml"; sleep 3
  adb shell am start -W -n "$PKG/com.nuvio.tv.MainActivity" | grep -E "LaunchState|TotalTime|WaitTime" | sed 's/^/cold: /' >> steps.txt
  sleep 15
  dump 13-cold-start
else
  adb shell input keyevent KEYCODE_DPAD_CENTER
  sleep 10
  dump 4-after-ok
fi
echo "== phone settings: $(adb shell content call --uri "content://$PKG.phonesettings" --method export | cut -c1-60)" >> steps.txt
adb shell am start -n "$PKG/com.nuvio.tv.MainActivity" -f 0x14000000 -a android.intent.action.SEARCH --es query dune >/dev/null 2>&1; sleep 10
dump 20-remote-search
echo "== app process: $(adb shell pidof "$PKG")" >> steps.txt
sleep 2
