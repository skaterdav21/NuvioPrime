# Fill Missing Guide from end to end: a playlist with Strong 8K's way of naming channels, EPGenius switched on for the US,
# and what the guide shows then. Sourced by crash_drive.sh (mode "guide").
mkdir -p www; { echo '#EXTM3U'; i=0; while IFS='|' read -r group name; do i=$((i+1)); echo "#EXTINF:-1 group-title=\"$group\",$name"; echo "http://10.0.2.2:8000/live/a/b/$i.ts"; done; } > www/s.m3u <<'EOF'
US ❖ SPORTS|US ★ ESPN FHD
US ❖ SPORTS|US ★ ESPN 2 FHD
US ❖ SPORTS|US ★ FS1 HD
US ❖ SPORTS|US ★ NFL NETWORK
US ❖ SPORTS|US ★ ACC NETWORK
US ❖ ENTERTAINMENT|US ★ USA NETWORK HD
US ❖ ENTERTAINMENT|US ★ COMEDY CENTRAL ᴿᴬᵂ
US ❖ ENTERTAINMENT|US ★ A&E HD
US ❖ ENTERTAINMENT|US ★ HGTV 4K
US ❖ ENTERTAINMENT|US ★ HBO EAST
US ❖ NEWS|US ★ CNN HD
US ❖ NEWS|US ★ FOX NEWS
US ❖ LOCALS|US ★ NBC 4 NEW YORK
US ❖ LOCALS|US ★ FOX 5 ATLANTA
US ❖ LOCALS|US ★ CBS 2 LOS ANGELES (KCBS)
UK ❖ GENERAL|UK ★ BBC ONE FHD
UK ❖ GENERAL|UK ★ DISCOVERY CHANNEL
EOF
python3 -m http.server 8000 -d www >/dev/null 2>&1 & server=$!; trap 'freezes; kill $server $LOGCAT; pkill -f "adb logcat"' EXIT # left running, it holds the job open

# The menu's Settings row, tried again from a fresh start when the emulator drops the presses.
for try in 1 2 3 4 5; do
  fresh 10; for i in $(seq 1 10); do key KEYCODE_DPAD_LEFT 0.4; done
  for i in $(seq 1 8); do key KEYCODE_DPAD_DOWN 0.8; done; f=$(focused); echo "  try $try, menu at: $f" >> steps.txt
  [[ $f == Settings* ]] && break
done
key KEYCODE_DPAD_CENTER 6
go_to '^Live TV' KEYCODE_DPAD_DOWN 22; key KEYCODE_DPAD_CENTER 3; key KEYCODE_DPAD_RIGHT 1; go_to '^Setup' KEYCODE_DPAD_LEFT 3; key KEYCODE_DPAD_CENTER 2; dump 50-live-settings
go_to 'Playlists & Guides' KEYCODE_DPAD_DOWN 6; key KEYCODE_DPAD_CENTER 2
go_to 'Add M3U Playlist' KEYCODE_DPAD_DOWN 10; key KEYCODE_DPAD_CENTER 3; dump 51-form
key KEYCODE_DPAD_CENTER 1; write Strong8K; key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_CENTER 1; write 10.0.2.2:8000/s.m3u; dump 52-form-filled
go_to '^(Cancel|Save)' KEYCODE_DPAD_DOWN 12; go_to '^Save' KEYCODE_DPAD_RIGHT 2; key KEYCODE_DPAD_CENTER 25; dump 53-added
go_to 'Fill Missing Guide' KEYCODE_DPAD_DOWN 16; key KEYCODE_DPAD_CENTER 4; dump 54-countries
key KEYCODE_DPAD_CENTER 1; key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_CENTER 1; dump 55-picked
go_to 'Update Guide' KEYCODE_DPAD_RIGHT 3; key KEYCODE_DPAD_CENTER 5; dump 56-updating
t0=$(date +%s); for i in $(seq 1 40); do sleep 15; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; [ $i -gt 8 ] && ! adb shell cat /sdcard/ui.xml | grep -qiE 'Downloading|Reading|Matching|Updating' && break; done
echo "guide update watched for $(( $(date +%s) - t0 )) s" >> steps.txt; dump 57-updated
key KEYCODE_DPAD_UP 1; go_to 'Fill Missing Guide' KEYCODE_DPAD_DOWN 8; key KEYCODE_DPAD_CENTER 4; dump 58-countries-after; key KEYCODE_BACK 2
fresh 6
for i in $(seq 1 10); do key KEYCODE_DPAD_LEFT 0.4; done; sleep 2
for i in 1 2 3 4; do key KEYCODE_DPAD_DOWN 0.6; done
key KEYCODE_DPAD_CENTER 20; dump 59-guide
for i in $(seq 1 9); do key KEYCODE_DPAD_DOWN 0.8; done; sleep 3; dump 60-guide-down
adb shell "cat \$(find /data/data/$PKG/files /data/data/$PKG/databases -iname '*report*' 2>/dev/null) /dev/null" | tail -80 | cut -c1-300 >> steps.txt
echo "== app process: $(adb shell pidof "$PKG")" >> steps.txt
