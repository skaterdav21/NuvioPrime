# Fill Missing Guide from end to end: a playlist with Strong 8K's way of naming channels, EPGenius switched on for the US,
# and what the guide shows then. Sourced by crash_drive.sh (mode "guide").
focused() { # the text of whatever has the highlight
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ui-now.xml >/dev/null 2>&1
  python3 - <<'EOF'
import xml.etree.ElementTree as ET
try: r = ET.parse("ui-now.xml").getroot()
except Exception: r = None
f = [n for n in r.iter("node") if n.get("focused") == "true"] if r is not None else []
print(" / ".join(t for n in (f[-1].iter("node") if f else []) for t in (n.get("content-desc"), n.get("text")) if t))
EOF
}
go_to() { # $1 = text (regex), $2 = key, $3 = presses at most
  local f; for i in $(seq 0 "$3"); do
    f=$(focused); echo "  at: $f" >> steps.txt
    grep -qE "$1" <<< "$f" && return 0
    key "$2" 0.7
  done; echo "NEVER REACHED: $1" >> steps.txt; return 1
}
write() { adb shell input text "$1"; sleep 1; key KEYCODE_BACK 1; }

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
(cd www && python3 -m http.server 8000 >/dev/null 2>&1 &)

fresh
for i in $(seq 1 10); do key KEYCODE_DPAD_LEFT 0.4; done
for i in $(seq 1 8); do key KEYCODE_DPAD_DOWN 0.6; done
key KEYCODE_DPAD_CENTER 6
go_to '^Live TV' KEYCODE_DPAD_DOWN 22; key KEYCODE_DPAD_CENTER 3; key KEYCODE_DPAD_RIGHT 1; dump 50-live-settings
go_to 'Playlists & Guides' KEYCODE_DPAD_DOWN 6; key KEYCODE_DPAD_CENTER 2
go_to 'Add M3U Playlist' KEYCODE_DPAD_DOWN 10; key KEYCODE_DPAD_CENTER 3; dump 51-form
key KEYCODE_DPAD_CENTER 1; write Strong8K; key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_CENTER 1; write 10.0.2.2:8000/s.m3u; dump 52-form-filled
go_to '^(Cancel|Save)' KEYCODE_DPAD_DOWN 12; go_to '^Save' KEYCODE_DPAD_RIGHT 2; key KEYCODE_DPAD_CENTER 25; dump 53-added
go_to 'Fill Missing Guide' KEYCODE_DPAD_DOWN 16; key KEYCODE_DPAD_CENTER 4; dump 54-countries
key KEYCODE_DPAD_CENTER 1; key KEYCODE_DPAD_DOWN 1; key KEYCODE_DPAD_CENTER 1; dump 55-picked
go_to 'Update Guide' KEYCODE_DPAD_RIGHT 3; key KEYCODE_DPAD_CENTER 5; dump 56-updating
t0=$(date +%s); for i in $(seq 1 40); do sleep 15; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; [ $i -gt 8 ] && ! adb shell cat /sdcard/ui.xml | grep -qiE 'Downloading|Reading|Matching|Updating' && break; done
echo "guide update watched for $(( $(date +%s) - t0 )) s" >> steps.txt; dump 57-updated
go_to 'Fill Missing Guide' KEYCODE_DPAD_UP 6; key KEYCODE_DPAD_CENTER 4; dump 58-countries-after; key KEYCODE_BACK 2
fresh
for i in $(seq 1 10); do key KEYCODE_DPAD_LEFT 0.4; done
for i in 1 2 3 4; do key KEYCODE_DPAD_DOWN 0.6; done
key KEYCODE_DPAD_CENTER 20; dump 59-guide
for i in $(seq 1 9); do key KEYCODE_DPAD_DOWN 0.8; done; sleep 3; dump 60-guide-down
adb shell "cat \$(find /data/data/$PKG/files /data/data/$PKG/databases -iname '*report*' 2>/dev/null) /dev/null" | tail -80 | cut -c1-300 >> steps.txt
echo "== app process: $(adb shell pidof "$PKG")" >> steps.txt
