#!/bin/bash
# (v1694 — بطلب علي 6.1) بوابة الشواهد (tombstones): أي اسم في deleted_features.txt ممنوع يظهر تاني في الكود.
# الاستثناءات: CHANGES_* وSTATUS.txt وdev-tests نفسها (سجل التاريخ مش كود). بتفشل بـ exit 1.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
TOMB=dev-tests/deleted_features.txt
[ -f "$TOMB" ] || { echo "✅ مفيش deleted_features.txt — مفيش شواهد"; exit 0; }
RED=""
while IFS= read -r line; do
  name=$(printf '%s' "$line" | sed 's/#.*//' | xargs 2>/dev/null)
  [ -n "$name" ] || continue
  HITS=$(grep -rn "$name" "$SRC" 2>/dev/null)
  [ -n "$HITS" ] && RED=$(printf '%s\n%s\n%s\n' "$RED" "شاهد رجع يظهر في الكود: $name" "$HITS")
done < "$TOMB"
if [ -n "$RED" ]; then
  printf '%s\n' "❌ بوابة الشواهد:"
  printf '%s\n' "$RED" | grep -v '^$' | sed 's|^|   - |'
  exit 1
fi
printf '%s\n' "✅ بوابة الشواهد: صفر رجوع"
exit 0
