# A show's page and a film's page from top to bottom, a picture every two presses. Sourced by crash_drive.sh (mode "detail").
open_title() { adb shell am start -n "$PKG/com.nuvio.tv.MainActivity" -a android.intent.action.VIEW -d "$1" >/dev/null 2>&1; sleep 20; }
walk() { # $1 = name, $2 = pictures
  dump "$1-0"; for n in $(seq 1 "$2"); do key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_DOWN 2; dump "$1-$n"; done
}
fresh 20; open_title nuvio://detail/series/tt0903747; walk 70-show 13
for i in $(seq 1 34); do key KEYCODE_DPAD_UP 0.5; done; dump 71-show-back-up
# Two episodes marked as watched, for Your Progress.
go_to 'Season' KEYCODE_DPAD_DOWN 6; key KEYCODE_DPAD_DOWN 1
adb shell input keyevent --longpress KEYCODE_DPAD_CENTER; sleep 3; dump 72-episode-menu
go_to 'Watched' KEYCODE_DPAD_DOWN 6 && key KEYCODE_DPAD_CENTER 4; dump 73-episode-watched
key KEYCODE_DPAD_DOWN 2; dump 74-progress
fresh; open_title nuvio://detail/movie/tt0133093; walk 75-film 11
echo "== app process: $(adb shell pidof "$PKG")" >> steps.txt
