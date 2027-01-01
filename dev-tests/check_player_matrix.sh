#!/bin/bash
# (v2128) بوابة مصفوفة الميزات: كل دالة member في PlayerActivity مسجّلة في docs/PLAYER_FEATURE_MATRIX.md، وكل مشغّل بيعلن caps/slots/control.
SRC="app/src/main/java/com/tttt/subtitler"
RED=""
MISSING=$(python3 - "$SRC/Player.kt" docs/PLAYER_FEATURE_MATRIX.md <<'PY'
import re, sys
src = open(sys.argv[1], encoding="utf-8").read().split("\n")
mx = open(sys.argv[2], encoding="utf-8").read()
have = set(re.findall(r"^\| `(\w+)` \|", mx, re.M))
rx = re.compile(r"^    (?:(?:private|internal|protected|override|open|inline|suspend)\s+|@\w+(?:\([^)]*\))?\s+)*fun\s+(?:<[^>]+>\s*)?(?:[\w.]+\.)?(\w+)\s*\(")
names = set()
for l in src:
    m = rx.match(l)
    if m: names.add(m.group(1))
print(" ".join(sorted(names - have)[:12]))
PY
)
[ -z "$MISSING" ] || RED=$(printf '%s\n%s\n' "$RED" "دوال جديدة في PlayerActivity مش مسجّلة في docs/PLAYER_FEATURE_MATRIX.md: $MISSING")
for f in $(grep -lE '(object|class)[[:space:]]+[A-Za-z0-9_]+[[:space:]]*:[[:space:]]*PlayerPlug\b' $SRC/*.kt 2>/dev/null); do
  for k in 'override val caps' 'override val slots' 'override val control'; do
    grep -q "$k" "$f" || RED=$(printf '%s\n%s\n' "$RED" "المشغّل في $(basename $f) مش معلن: $k")
  done
done
if [ -n "$RED" ]; then echo "❌ بوابة مصفوفة المشغّل:"; printf '%s\n' "$RED" | sed '/^$/d;s/^/   - /'; exit 1; fi
echo "✅ بوابة مصفوفة المشغّل: صفر كسور"
