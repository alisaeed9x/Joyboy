#!/bin/bash
# (v1871) مشغّل الطفرات — قابل لإعادة التشغيل. الاستخدام: bash dev-tests/mutation_check.sh M1 [M2 ...]
# شروط إلزامية: مستودع نظيف · backup بالبايت · إثبات تطبيق طفرة واحدة · --rerun-tasks --no-build-cache ·
#                فشل الاختبار المتوقع تحديدًا (مش compile) · استعادة ومطابقة البصمة · تسجيل النتيجة.
set -u
cd "$(dirname "$0")/.."
REPO=$(pwd)
bash dev-tests/mutation-preflight.sh || exit 2
[ "$(git status --porcelain | wc -l)" -eq 0 ] || { echo "✗ المستودع فيه تعديلات غير محفوظة — الطفرات ممنوعة فوق شغل مش متحفظ"; exit 2; }
BRANCH0=$(git branch --show-current); HEAD0=$(git rev-parse HEAD)
PLAN=dev-tests/mutation-plan.tsv; LOG=dev-tests/mutation-log.tsv
BK=/tmp/mutation-backup; mkdir -p "$BK"
IDS=${*:-$(grep -E '^M[0-9]' "$PLAN" | cut -f1)}
RC=0
for ID in $IDS; do
  LINE=$(grep -E "^$ID	" "$PLAN")
  [ -n "$LINE" ] || { echo "✗ طفرة $ID مش في الخطة"; RC=1; continue; }
  FILE=$(echo "$LINE" | cut -f2); SEARCH=$(echo "$LINE" | cut -f3); REPLACE=$(echo "$LINE" | cut -f4)
  CLS=$(echo "$LINE" | cut -f5); WANT=$(echo "$LINE" | cut -f6)
  SHA0=$(sha256sum "$FILE" | awk '{print $1}')
  cp "$FILE" "$BK/$ID-$(basename "$FILE")"
  CNT=$(python3 -c "import sys;print(open(sys.argv[1],encoding='utf-8').read().count(sys.argv[2]))" "$FILE" "$SEARCH")
  [ "$CNT" = "1" ] || { echo "✗ $ID: نمط الطفرة ظهر $CNT مرة (لازم مرة واحدة) — الطفرة غير صالحة"; RC=1; continue; }
  python3 - "$FILE" "$SEARCH" "$REPLACE" <<'PY'
import sys
p,a,b=sys.argv[1],sys.argv[2],sys.argv[3]
s=open(p,encoding='utf-8').read()
open(p,'w',encoding='utf-8').write(s.replace(a,b,1))
PY
  SHA1=$(sha256sum "$FILE" | awk '{print $1}')
  [ "$SHA0" != "$SHA1" ] || { echo "✗ $ID: الطفرة ماتطبقتش (نفس البصمة)"; cp "$BK/$ID-$(basename "$FILE")" "$FILE"; RC=1; continue; }
  echo "▶ $ID: طفرة اتطبقت على $FILE — بشغّل $CLS"
  OUT=$(gradle :app:testDebugUnitTest --tests "$CLS" --rerun-tasks --no-build-cache --console=plain 2>&1); EX=$?
  echo "$OUT" > "/tmp/mutation-$ID.log"
  VERDICT=REJECT; NOTE=""
  if echo "$OUT" | grep -qE '^e: |Compilation error|Could not resolve'; then
    VERDICT=INVALID; NOTE="الطفرة كسرت الترجمة — مفيش اختبار اتعمل"
  elif [ "$EX" -eq 0 ]; then
    VERDICT=REJECT; NOTE="الاختبار عدّى رغم الطفرة — الاختبار مش بيختبر السلوك"
  else
    XML=$(ls app/build/test-results/testDebugUnitTest/TEST-$CLS.xml 2>/dev/null | head -1)
    if [ -n "$XML" ] && grep -q "testcase name=\"$WANT\"" "$XML" && python3 - "$XML" "$WANT" <<'PY'
import sys,xml.etree.ElementTree as ET
t=ET.parse(sys.argv[1]).getroot(); want=sys.argv[2]
bad=[tc.get('name') for tc in t.iter('testcase') if tc.find('failure') is not None or tc.find('error') is not None]
print('OK' if bad==[want] else 'NO')
PY
    then VERDICT=PASS; NOTE="فشل الاختبار المتوقع بالظبط"; else VERDICT=REJECT; NOTE="الفشل مش من الاختبار المتوقع (أو مش فشل اختبار)"; fi
  fi
  cp "$BK/$ID-$(basename "$FILE")" "$FILE"
  SHA2=$(sha256sum "$FILE" | awk '{print $1}')
  [ "$SHA2" = "$SHA0" ] || { echo "✗ $ID: الاستعادة مش مطابقة بالبايت"; RC=1; }
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$ID" "$FILE" "$SHA0" "$SHA1" "$(echo "$CLS")" "$EX" "$WANT" "$VERDICT" "$(date -Iseconds)" "$NOTE" >> "$LOG"
  echo "   → $VERDICT ($NOTE)"
  [ "$VERDICT" = "PASS" ] || RC=1
done
# فحوص سلامة المستودع الأصلي
[ "$(git branch --show-current)" = "$BRANCH0" ] || { echo "✗ الفرع اتغير"; RC=1; }
[ "$(git rev-parse HEAD)" = "$HEAD0" ] || { echo "✗ HEAD اتغير"; RC=1; }
[ "$(git status --porcelain | wc -l)" -eq 0 ] || { echo "✗ git status مش نضيف بعد الطفرات"; RC=1; }
[ "$(git worktree list | wc -l)" -eq 1 ] || { echo "✗ فيه worktree متسيّب"; RC=1; }
exit "$RC"
