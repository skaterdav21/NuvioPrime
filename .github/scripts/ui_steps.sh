# Steps the longer checks share: what has the highlight, and moving it to a named row. Sourced by crash_drive.sh.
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
  in_front || { echo "LEFT THE APP before: $1" >> steps.txt; exit 1; }
  local f; for i in $(seq 0 "$3"); do
    f=$(focused); echo "  at: $f" >> steps.txt
    grep -qE "$1" <<< "$f" && return 0
    key "$2" 0.7
  done; echo "NEVER REACHED: $1" >> steps.txt; dump 99-stopped; exit 1
}
write() { adb shell input text "$1"; sleep 1; key KEYCODE_BACK 1; }
