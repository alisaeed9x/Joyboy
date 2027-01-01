#!/bin/bash
# (v1871) بوابة تسجيل الاختبارات — ثنائية الاتجاه.
# A) كل ملف *Test.kt/*JUnit.kt على القرص لازم يكون مسجّل في --tests داخل build.yml أو موجود في ci-test-baseline.txt
# A') الملفات اللي في الـbaseline بتطلع تحذير كل تشغيل (استثناء مؤقت، مش دائم)
# B) كل مدخل --tests لازم يكون له ملف فعلًا — إلا لو مسجّل في ci-dead-entries.txt
# C) المدخلات الميتة بتطلع تحذير بالتاريخ
# الخروج بـ1 = مخالفة اتجاه A أو B (blocking). التحذيرات لوحدها مش بتفشل.
set -u
cd "$(dirname "$0")/.."
WF=.github/workflows/build.yml
BASE=dev-tests/ci-test-baseline.txt
DEAD=dev-tests/ci-dead-entries.txt
FAIL=0

LISTED=$(grep -oE -- "--tests '[^']+'" "$WF" 2>/dev/null | sed "s/--tests '//;s/'//" | sed 's/.*\.//' | sort -u)
LISTED_FULL=$(grep -oE -- "--tests '[^']+'" "$WF" 2>/dev/null | sed "s/--tests '//;s/'//" | sort -u)
DISK=$(find app/src/test -name '*Test.kt' -o -name '*JUnit.kt' 2>/dev/null | sed 's|.*/||;s|\.kt$||' | sort -u)
BASENAMES=$(cut -f1 "$BASE" 2>/dev/null | grep -v '^#' | sort -u)
DEADNAMES=$(cut -f1 "$DEAD" 2>/dev/null | grep -v '^#' | sort -u)

# A) ملفات على القرص مش مسجّلة ومش في الـbaseline
NEW=$(comm -23 <(echo "$DISK") <(echo "$LISTED") | comm -23 - <(echo "$BASENAMES"))
if [ -n "$NEW" ]; then
  echo "✗ اختبار موجود على القرص ومش مسجّل في CI ولا في الـbaseline:"
  echo "$NEW" | sed 's/^/   - /'
  FAIL=1
fi

# A') تحذير للـbaseline
NB=$(echo "$BASENAMES" | grep -c . || true)
if [ "$NB" -gt 0 ]; then
  echo "::warning title=TEST_BASELINE::$NB اختبار في ci-test-baseline.txt مش بيتشغّل في CI (خطة الخروج في dev-tests/ci-baseline-plan.md)"
fi

# B) مدخلات --tests مالهاش ملف
DEADHIT=$(comm -23 <(echo "$LISTED") <(echo "$DISK") | comm -23 - <(echo "$DEADNAMES"))
if [ -n "$DEADHIT" ]; then
  echo "✗ مدخل --tests مالوش ملف اختبار فعلًا (ومش مسجّل في ci-dead-entries.txt):"
  echo "$DEADHIT" | sed 's/^/   - /'
  FAIL=1
fi

# C) تحذير للمدخلات الميتة المعروفة
while IFS=$'\t' read -r name reason date; do
  case "$name" in ''|'#'*) continue;; esac
  echo "::warning title=DEAD_TEST_ENTRY::$name — مدخل --tests بلا ملف (مسجّل $date): $reason"
done < "$DEAD" 2>/dev/null

# D) حماية الـbaseline: البصمة لازم تطابق
if [ -f dev-tests/ci-baseline.sha256 ]; then
  EXP=$(grep 'dev-tests/ci-test-baseline.txt$' dev-tests/ci-baseline.sha256 | awk '{print $1}')
  EXP2=$(grep 'dev-tests/ci-dead-entries.txt$' dev-tests/ci-baseline.sha256 | awk '{print $1}')
  CUR=$(sha256sum "$BASE" | awk '{print $1}')
  CUR2=$(sha256sum "$DEAD" | awk '{print $1}')
  [ "$EXP" = "$CUR" ] || { echo "✗ ci-test-baseline.txt اتغيّر من غير تحديث البصمة (مراجعة مطلوبة)"; FAIL=1; }
  [ "$EXP2" = "$CUR2" ] || { echo "✗ ci-dead-entries.txt اتغيّر من غير تحديث البصمة (مراجعة مطلوبة)"; FAIL=1; }
else
  echo "::warning title=TEST_BASELINE::مفيش dev-tests/ci-baseline.sha256 — حماية الـbaseline مش مفعّلة"
fi

# E) ممنوع أي سكربت في dev-tests يكتب في الملفين المحميين
if grep -lE '(>|>>)[[:space:]]*dev-tests/(ci-test-baseline|ci-dead-entries)\.txt|sed -i.*(ci-test-baseline|ci-dead-entries)' dev-tests/*.sh 2>/dev/null | grep -v 'check_test_registration.sh' | grep -q .; then
  echo "✗ فيه سكربت بيحاول يكتب في ملفات الـbaseline (ممنوع — التعديل بمراجعة بشرية بس)"
  FAIL=1
fi

if [ "$FAIL" = "0" ]; then
  echo "✓ تسجيل الاختبارات سليم: $(echo "$DISK" | grep -c .) ملف على القرص · $(echo "$LISTED_FULL" | grep -c .) مدخل في CI · $NB في الـbaseline"
fi
exit "$FAIL"
