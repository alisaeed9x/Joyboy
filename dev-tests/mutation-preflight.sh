#!/bin/bash
# (v1871) بوابة بيئة قبل أي طفرة: لازم Gradle حقيقي + JDK 17+ (الستاك بيستخدم 21).
# لو الشرط مش متحقق: خروج 2 + رسالة — وممنوع أي التفاف (kotlinc يدوي / stubs).
set -u
cd "$(dirname "$0")/.."
GV=$(command -v gradle || true)
JV=$(java -version 2>&1 | head -1)
JMAJ=$(echo "$JV" | grep -oE '[0-9]+' | head -1)
[ -n "$GV" ] || { echo "✗ مفيش gradle في البيئة — الطفرات متوقفة (السبب موثّق في JOYBOY_TEST_MATRIX.md)"; exit 2; }
[ -n "$JMAJ" ] && [ "$JMAJ" -ge 17 ] || { echo "✗ JDK $JMAJ أقل من 17 (المشروع بيحتاج 21) — الطفرات متوقفة"; exit 2; }
echo "✓ بيئة الطفرات جاهزة: $(gradle --version 2>/dev/null | grep -m1 Gradle) · $JV"
exit 0
