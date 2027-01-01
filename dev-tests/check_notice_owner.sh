#!/bin/bash
# (v1871) ثابت مقترح: رسائل المستخدم القصيرة من Notice.show مش من Toast مباشر.
# ⚠️ تحذير دائم — لسه ماتقاسش شرعية كل الاستخدامات. ممنوع تحويلها blocking غير بقرار مكتوب.
# لو الإحصاء أثبت إن النمط مش ثابت معماري (استخدامات شرعية كتير)، البوابة بتتلغي والسبب يتكتب في README-gates.md.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
BASELINE=14   # اتقاس على 7806330 (2026-12-11)
N=$(grep -rn 'Toast.makeText' "$SRC" --include=*.kt 2>/dev/null | grep -c . || true)
if [ "$N" -gt "$BASELINE" ]; then
  echo "::warning title=NOTICE_OWNER::استخدام Toast مباشر زاد: $N > $BASELINE"
fi
echo "ℹ Toast.makeText = $N (السقف $BASELINE) — بوابة تحذيرية، راجع README-gates.md"
exit 0
