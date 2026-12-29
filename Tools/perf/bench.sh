#!/usr/bin/env bash
# Frame, memory and GPU benchmark for a logged-in Brinagram on a rooted phone over adb.
#   bash Tools/perf/bench.sh <label> <scenario>...      results go to $OUT/<label>/<scenario>.txt
# Scenarios: launch chatlist chat interrupt tabs settings profile memory gpu
# Coordinates are fractions of the screen, so the same gestures run on every build. The only chat opened is Saved
# Messages, by intent, so nobody's messages are marked as read. It needs the account's own id in $OUT/self_id.
set -euo pipefail

ADB="${ADB:-$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe}"
PKG="${PKG:-com.ozyern.brinagram}"
ACTIVITY="$PKG/org.telegram.messenger.DefaultIcon"
OUT="${OUT:-$HOME/bgb/perf}"
LABEL="${1:?label}"; shift
[ $# -gt 0 ] || { echo "name at least one scenario"; exit 1; }
mkdir -p "$OUT/$LABEL"

sh_() { timeout 55 "$ADB" shell "$@" | tr -d '\r'; }
read -r W H < <(sh_ wm size | sed -n 's/.*: \([0-9]*\)x\([0-9]*\)/\1 \2/p' | tail -1)
x() { awk -v a="$W" -v b="$1" 'BEGIN{printf "%d", a*b}'; }
y() { awk -v a="$H" -v b="$1" 'BEGIN{printf "%d", a*b}'; }

# The screen must already be on and unlocked: locking and unlocking crashes the fingerprint service on some ROMs.
[[ "$(sh_ dumpsys window)" != *mDreamingLockscreen=true* ]] || { echo "unlock the phone first"; exit 1; }
[[ "$(sh_ dumpsys power)" == *mWakefulness=Awake* ]] || { echo "turn the screen on first"; exit 1; }

home() { sh_ "am force-stop $PKG; am start -W -n $ACTIVITY >/dev/null; sleep 4"; }
reset() { sh_ dumpsys gfxinfo "$PKG" reset >/dev/null; }
frames() {
    sh_ dumpsys gfxinfo "$PKG" | grep -E 'Total frames|Janky frames|percentile|Missed Vsync|Slow UI|Slow bitmap|Slow issue|deadline missed'
}
fling_up="input swipe $(x 0.5) $(y 0.72) $(x 0.5) $(y 0.28) 90"
fling_down="input swipe $(x 0.5) $(y 0.28) $(x 0.5) $(y 0.72) 90"
flings="for i in 1 2 3 4 5 6; do $fling_up; sleep 0.45; done; for i in 1 2 3 4 5 6; do $fling_down; sleep 0.45; done"
[ -s "$OUT/self_id" ] || { echo "put the account's own id in $OUT/self_id"; exit 1; }
open="am start -n $ACTIVITY -a com.tmessages.openchat0 --el userId $(cat "$OUT/self_id") >/dev/null"
back="input swipe 2 $(y 0.5) $(x 0.75) $(y 0.5) 110"
tab() { echo "input tap $(x "$1") $(y 0.945)"; }

run() {
    case "$1" in
        launch)
            for i in 1 2 3 4 5; do
                sh_ "am force-stop $PKG; sleep 1; am start -W -n $ACTIVITY" | grep -E 'LaunchState|TotalTime|WaitTime' | tr '\n' ' '; echo
                sleep 1
            done
            for i in 1 2 3 4 5; do
                sh_ "input keyevent KEYCODE_HOME; sleep 1; am start -W -n $ACTIVITY" | grep -E 'LaunchState|TotalTime|WaitTime' | tr '\n' ' '; echo
            done ;;
        chatlist) home; reset; sh_ "$flings"; frames ;;
        chat) home; sh_ "$open; sleep 1.5"; reset; sh_ "$flings"; frames ;;
        interrupt) home; reset; sh_ "for i in 1 2 3 4 5 6 7 8 9 10; do $open; sleep 0.12; $back; sleep 0.5; done"; frames ;;
        tabs) home; reset; sh_ "for i in 1 2 3 4; do $(tab 0.38); sleep 0.35; $(tab 0.62); sleep 0.35; $(tab 0.85); sleep 0.35; $(tab 0.15); sleep 0.35; done"; frames ;;
        settings) home; sh_ "$(tab 0.62); sleep 1.2"; reset; sh_ "$flings"; frames ;;
        profile) home; sh_ "$(tab 0.85); sleep 1.2"; reset; sh_ "$flings"; frames ;;
        memory) home; sh_ "$flings"; sh_ dumpsys meminfo "$PKG" | grep -E 'Java Heap:|Native Heap:|Graphics:|TOTAL PSS:' ;;
        gpu)
            home
            sh_ "su -c 'cat /sys/class/kgsl/kgsl-3d0/gpubusy' >/dev/null; $flings; su -c 'cat /sys/class/kgsl/kgsl-3d0/gpubusy /sys/class/kgsl/kgsl-3d0/gpuclk'" ;;
        *) echo "unknown scenario: $1"; return 1 ;;
    esac
}

for s in "$@"; do
    echo "== $LABEL / $s"
    run "$s" | tee "$OUT/$LABEL/$s.txt"
done
