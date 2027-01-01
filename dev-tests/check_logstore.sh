#!/bin/bash
# (v1871) ثابت: كل تسجيل أخطاء في التطبيق بيمرّ من LogStore.
# ممنوع: printStackTrace() · System.err · android.util.Log.d/i/w/e/v  (getStackTraceString مسموح — بيقرا مش بيسجّل)
# الوضع: تحذير (warning) لحد ما يثبت صفر إيجاب كاذب في 3 تشغيلات. الخروج 0 دايمًا في المرحلة دي.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
HITS=$(grep -rnE 'printStackTrace\(|System\.err|android\.util\.Log\.[diwev]\(' "$SRC" --include=*.kt 2>/dev/null)
N=$(echo "$HITS" | grep -c . || true)
if [ "$N" -gt 0 ]; then
  echo "::warning title=LOGSTORE_OWNER::$N تسجيل خطأ بره LogStore (المفروض LogStore.err/add)"
  echo "$HITS" | head -10 | sed 's/^/   /'
  exit 0
fi
echo "✓ صفر تسجيل أخطاء بره LogStore"
exit 0
