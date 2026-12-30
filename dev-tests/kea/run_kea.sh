#!/bin/bash
# بيتنادى من dev-tests/logic/run.sh بعد تجهيز المحاكي
mkdir -p out; W=$PWD
(while true; do sleep 240; tail -c 60000 out/kea.log > out/report.txt 2>/dev/null; bash dev-tests/logic/push.sh; done) & P=$!
cp dev-tests/kea/props.py /tmp/; mkdir -p /tmp/kea && cp /tmp/props.py /tmp/kea/ && cd /tmp/kea
kea2 init > $W/out/kea.log 2>&1
timeout 2700 kea2 run -p com.tttt.joyboy --running-minutes 35 propertytest discover -p props.py >> $W/out/kea.log 2>&1
cd $W; kill $P
tail -c 60000 out/kea.log > out/report.txt
find /tmp/kea/output -type f \( -name 'result*.json' -o -name '*crash*' -o -name '*property*.log' -o -name '*.json' \) -size -400k | head -12 | while read f; do cp "$f" "out/$(basename "$f").txt"; done
bash dev-tests/logic/push.sh
