#!/usr/bin/env bash
# Samples the phone's Wi-Fi byte counters once a second and reports transfer speed.
# Usage: transfer.sh <label> <tx|rx> <megabytes expected> [max seconds]
# Start the transfer in the app right before or after. The counters cover the whole phone, so keep it otherwise idle.
ADB=${ADB:-$HOME/AppData/Local/Android/Sdk/platform-tools/adb.exe}
OUT=${OUT:-$HOME/bgb/net}; export MSYS_NO_PATHCONV=1
label=$1 dir=$2 size=$3 max=${4:-240}
mkdir -p "$OUT"
"$ADB" shell "i=0; while [ \$i -le $max ]; do echo \$(cut -d' ' -f1 /proc/uptime) \$(cat /sys/class/net/wlan0/statistics/${dir}_bytes); i=\$((i+1)); sleep 1; done" | tr -d '\r' |
python -I -u -c '
import sys
size=float(sys.argv[1])*1048576; f=open(sys.argv[2],"w"); rows=[]; idle=0; begun=None
for line in sys.stdin:
    p=line.split()
    if len(p)!=2: continue
    t,b=float(p[0]),int(p[1]); f.write(line); rows.append((t,b))
    if len(rows)<2: continue
    v=(b-rows[-2][1])/(t-rows[-2][0])
    if begun is None:
        if v>100000: begun=len(rows)-2
        continue
    idle=idle+1 if v<30000 else 0
    if b-rows[begun][1]>=size*0.99 and v<100000 or idle>=25: break
if begun is None: print("no transfer seen"); sys.exit()
r=rows[begun:]
while len(r)>2 and r[-1][1]-r[-2][1]<100000*(r[-1][0]-r[-2][0]): r.pop()
s=[(b2-b1)/(t2-t1)/1048576 for (t1,b1),(t2,b2) in zip(r,r[1:])]
mb=(r[-1][1]-r[0][1])/1048576; sec=r[-1][0]-r[0][0]
print("%.1f MB in %.1f s = %.2f MB/s; peak %.2f, slowest second %.2f, seconds under 0.05 MB/s: %d"%(mb,sec,mb/sec,max(s),min(s),sum(x<0.05 for x in s)))
' "$size" "$(cygpath -m "$OUT/$label.txt")" | tee "$OUT/$label.summary"
