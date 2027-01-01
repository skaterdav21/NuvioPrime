# The player: a made-up clip with chapters, two languages and subtitles, from a test addon (the test-addon branch: its file names have colons, which Windows refuses), then the
# controls, the pause screen and X-Ray. Sourced by crash_drive.sh (mode "player").
command -v ffmpeg >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null 2>&1
mkdir -p www
{ echo ';FFMETADATA1'; n=0; for t in Opening 'A Long Drive in the Desert' 'The Plan' 'Trouble at the Door' 'One Last Call' Ending; do
  echo "[CHAPTER]"; echo TIMEBASE=1/1; echo "START=$((n*100))"; echo "END=$((n*100+100))"; echo "title=$t"; n=$((n+1)); done; } > www/chapters.txt
for i in $(seq 0 59); do printf '%d\n00:0%d:%02d,000 --> 00:0%d:%02d,000\nA line of subtitles, number %d.\n\n' $((i+1)) $((i*10/60)) $((i*10%60)) $(((i*10+8)/60)) $(((i*10+8)%60)) $i; done > www/s.srt
ffmpeg -loglevel error -y -f lavfi -i "mandelbrot=s=1280x720:r=24" -f lavfi -i sine=300 -f lavfi -i sine=500 -i www/s.srt -i www/chapters.txt \
  -map 0:v -map 1:a -map 2:a -map 3:s -map_metadata 4 -map_chapters 4 -t 600 -c:v libx264 -preset ultrafast -profile:v baseline -pix_fmt yuv420p -g 48 -c:a aac -c:s srt \
  -metadata:s:a:0 language=eng -metadata:s:a:1 language=spa -metadata:s:s:0 language=eng www/clip.mkv 2>> steps.txt &
ffmpeg=$!
python3 -m http.server 8000 -d www >/dev/null 2>&1 & server=$!; trap 'freezes; kill $server $LOGCAT; pkill -f "adb logcat"' EXIT # left running, it holds the job open
link() { adb shell am start -n "$PKG/com.nuvio.tv.MainActivity" -a android.intent.action.VIEW -d "$1" >/dev/null 2>&1; sleep "$2"; }
fresh 15; link "stremio://raw.githubusercontent.com/$GITHUB_REPOSITORY/test-addon/manifest.json" 20; dump 80-addon
wait $ffmpeg; ls -la www >> steps.txt
play() { # $1 = link, $2 = name: opens the title, presses Play, and picks the clip when asked
  key KEYCODE_BACK 3; link "$1" 22; dump "$2-details"; key KEYCODE_DPAD_CENTER 15; dump "$2-play"
  if grep -q 'Test 720p\|Test clip\|Test Clips' "ui-$2-play.xml"; then go_to 'Test' KEYCODE_DPAD_DOWN 5; key KEYCODE_DPAD_CENTER 15; fi
  sleep 15; dump "$2-playing"
}
controls_and_xray() { # $1 = name
  key KEYCODE_DPAD_CENTER 1.5; dump "$1-controls"                     # OK pauses and shows the controls
  key KEYCODE_DPAD_DOWN 0.5; adb exec-out screencap -p > "shot-$1-seekbar.png"
  key KEYCODE_DPAD_DOWN 0.5; adb exec-out screencap -p > "shot-$1-row.png"
  for i in 1 2 3 4 5 6; do key KEYCODE_DPAD_RIGHT 0.3; done; adb exec-out screencap -p > "shot-$1-row-end.png"
  key KEYCODE_DPAD_CENTER 2; dump "$1-more"; key KEYCODE_BACK 2; adb exec-out screencap -p > "shot-$1-more-closed.png"
  sleep 14; dump "$1-pause"
  key KEYCODE_DPAD_UP 4; dump "$1-xray-cast"
  key KEYCODE_DPAD_RIGHT 1; key KEYCODE_DPAD_CENTER 8; dump "$1-xray-person"; key KEYCODE_BACK 2; dump "$1-xray-back"
  key KEYCODE_DPAD_UP 1; key KEYCODE_DPAD_RIGHT 2; dump "$1-xray-2"
  key KEYCODE_DPAD_RIGHT 2; dump "$1-xray-3"; key KEYCODE_DPAD_RIGHT 2; dump "$1-xray-4"
  for i in 1 2 3; do key KEYCODE_DPAD_LEFT 0.8; done; key KEYCODE_DPAD_RIGHT 1; key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_RIGHT 1
  key KEYCODE_DPAD_CENTER 3; dump "$1-scene-picked"                   # the next scene, playing again
}
play nuvio://detail/series/tt0903747 81-show; controls_and_xray 82-show
sleep 8; key KEYCODE_DPAD_UP 1; key KEYCODE_DPAD_DOWN 0.5; key KEYCODE_DPAD_DOWN 0.5; go_to 'X-Ray' KEYCODE_DPAD_RIGHT 7; key KEYCODE_DPAD_CENTER 4; dump 83-xray-button
key KEYCODE_BACK 2; dump 84-pause-again; key KEYCODE_DPAD_CENTER 3; dump 85-resumed
for i in 1 2 3; do key KEYCODE_BACK 2; done
play nuvio://detail/movie/tt0133093 86-film; controls_and_xray 87-film
echo "== app process: $(adb shell pidof "$PKG")" >> steps.txt
