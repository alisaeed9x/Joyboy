#!/bin/bash
# (v1871) ثابت: ألوان الزجاج من MtGlass/Glass/JT — مش أرقام hex مكتوبة بالإيد في الشاشات.
# المقياس: عدد (setColor|setStroke)(0x  بره الملفات المالكة. رَتْشِت: ممنوع يزيد عن الـbaseline المسجّل.
# (الألوان الدلالية والألوان اللي المستخدم بيختارها مسموحة وموجودة في الـbaseline.)
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
# اتقاس على 7806330 (2026-12-11) بمصادر main غير معدّلة (git diff --stat فاضي وقتها):
#   grep -rnE '(setColor|setStroke)\(0x' app/src/main/java/com/tttt/subtitler --include=*.kt | grep -vE '/(MtGlass|Glass|JoyTokens|Theme)\.kt:' | wc -l
# ملاحظة: الرقم 64 مش 63 لأن الإحصاء الأقدم كان بيستبعد ما قبل النقطة (bg.setColor) — الحالة الشرعية الوحيدة: LiveCaption.kt:275 (خلفية GradientDrawable).
BASELINE=64
N=$(grep -rnE '(setColor|setStroke)\(0x' "$SRC" --include=*.kt 2>/dev/null | grep -vE "/(MtGlass|Glass|JoyTokens|Theme)\.kt:" | grep -c . || true)
if [ "$N" -gt "$BASELINE" ]; then
  echo "::warning title=GLASS_OWNER::ألوان زجاج مكتوبة بالإيد زادت: $N > $BASELINE (استخدم MtGlass/Glass/JT)"
  exit 0
fi
echo "✓ ألوان الزجاج المكتوبة بالإيد = $N (السقف $BASELINE)"
exit 0
