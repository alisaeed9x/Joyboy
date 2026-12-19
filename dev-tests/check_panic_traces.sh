#!/usr/bin/env bash
# حارس الطوارئ 🚨: أي اسم ملف بيانات جديد (json/bin/db/dat/txt) في الكود لازم يتسجّل في dev-tests/panic_registry.txt
# الاستخدام: bash dev-tests/check_panic_traces.sh   (بيفشل لو فيه اسم مش مسجّل)، وبيطبع عدد TODO المتبقي
cd "$(dirname "$0")/.." || exit 2
reg=dev-tests/panic_registry.txt
miss=0
for n in $(grep -rhoE '"[A-Za-z0-9_./-]*\.(json|bin|db|dat|txt)"' app/src/main/java clint/src/main/java --include=*.kt | tr -d '"' | sort -u); do
  if ! grep -qF -- "$n | " "$reg"; then echo "❌ غير مسجّل في panic_registry: $n"; miss=1; fi
done
echo "TODO متبقي: $(grep -c ' | TODO | ' "$reg")"
[ "$miss" = 0 ] && echo "✅ كل الملفات مسجّلة" || { echo "سجّل الملف الجديد (WIPED/NOT_VIDEO/TODO) وطبّق docs/PANIC_RULES.md"; exit 1; }
