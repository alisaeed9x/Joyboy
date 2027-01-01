#!/bin/bash
# (v1871) ثابت: الثيم الوحيد بيتولد في Theme.kt — ممنوع بناء Theme(...) في أي مكان تاني.
# (القراءة من Themes.current() مسموحة في أي مكان.)
# الوضع: تحذير لحد إثبات الاستقرار.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
HITS=$(grep -rnE '(^|[^A-Za-z_.])Theme\(' "$SRC" --include=*.kt 2>/dev/null | grep -v "/Theme.kt:")
N=$(echo "$HITS" | grep -c . || true)
if [ "$N" -gt 0 ]; then
  echo "::warning title=THEME_OWNER::$N بناء Theme بره Theme.kt"
  echo "$HITS" | head -10 | sed 's/^/   /'
  exit 0
fi
echo "✓ الثيم بيتولد في Theme.kt بس"
exit 0
