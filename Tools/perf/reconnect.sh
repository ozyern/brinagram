#!/usr/bin/env bash
# How long Brinagram takes to get a working socket back after Wi-Fi drops, on a rooted phone over USB adb.
#   bash Tools/perf/reconnect.sh <label> [rounds]      results go to $OUT/<label>/reconnect.txt
# Times are taken on the phone: "ip" is when the network has an address again, "socket" is when the app has an
# established connection to Telegram's port 443, 80 or 5222. Wi-Fi is always turned back on at the end.
set -euo pipefail
ADB="${ADB:-$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe}"
PKG="${PKG:-com.ozyern.brinagram}"
OUT="${OUT:-$HOME/bgb/perf}"
LABEL="${1:?label}"; ROUNDS="${2:-3}"
mkdir -p "$OUT/$LABEL"
[ "$(timeout 10 "$ADB" shell settings get global wifi_on | tr -d '\r')" != 0 ] || { echo "turn Wi-Fi on first"; exit 1; }
trap 'timeout 10 "$ADB" shell "svc wifi enable; svc power stayon false"' EXIT
timeout 15 "$ADB" shell "svc power stayon usb; input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; am start -n $PKG/org.telegram.messenger.DefaultIcon >/dev/null; sleep 5"
for i in $(seq "$ROUNDS"); do
    timeout 60 "$ADB" shell "su -c '
        u=\$(stat -c %u /data/data/$PKG)
        up() { ss -Htne state established 2>/dev/null | grep -E \"uid:\$u( |\$)\" | grep -cE \":(443|80|5222) \"; }
        before=\$(up); svc wifi disable; sleep 6; down=\$(up)
        t0=\$(date +%s%3N); svc wifi enable; ip=; s=
        while :; do
            n=\$(date +%s%3N); [ \$((n - t0)) -gt 45000 ] && break
            [ -z \"\$ip\" ] && ip -4 addr show wlan0 | grep -q inet && ip=\$((n - t0))
            [ -n \"\$ip\" ] && [ \$(up) -gt 0 ] && { s=\$((n - t0)); break; }
            sleep 0.05
        done
        echo \"round $i: sockets before=\$before while_off=\$down ip_ms=\${ip:-none} socket_ms=\${s:-none} after_ip_ms=\$((\${s:-0} - \${ip:-0}))\"
    '" | tr -d '\r'
    sleep 4
done | tee "$OUT/$LABEL/reconnect.txt"
