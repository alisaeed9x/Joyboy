#!/bin/bash
# (v1871) ثابت: تعريف أوامر الريموت في مكان واحد — IrCore.kt (object Cmds).
# المقياس: ممنوع تكرار تعريف الأمر "home_tv" بره IrCore.kt (المستهلكين بيستخدموا Cmds.X أو نصوص مقروءة من الشبكة).
# الوضع: تحذير.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
HITS=$(grep -rn '"home_tv"' "$SRC" --include=*.kt 2>/dev/null | grep -v "/IrCore.kt:")
N=$(echo "$HITS" | grep -c . || true)
if [ "$N" -gt 0 ]; then
  echo "::warning title=REMOTE_OWNER::$N تعريف أمر ريموت بره Cmds"
  echo "$HITS" | head -10 | sed 's/^/   /'
  exit 0
fi
echo "✓ أوامر الريموت معرّفة في Cmds بس"
exit 0
