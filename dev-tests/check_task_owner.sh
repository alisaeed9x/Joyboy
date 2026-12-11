#!/bin/bash
# (v1871) ثابت مقترح: مفيش خيوط تحميل جديدة بره TaskCenter.
# ⚠️ تحذير دائم — لسه ماتقاسش. ممنوع blocking غير بقرار مكتوب. إمكانية الإلغاء موثقة في README-gates.md.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
BASELINE=4   # اتقاس على 7806330 (2026-12-11) في BrowserDl/Downloader/TvDl
N=$(grep -rn 'Thread {' "$SRC/BrowserDl.kt" "$SRC/Downloader.kt" "$SRC/TvDl.kt" 2>/dev/null | grep -c . || true)
if [ "$N" -gt "$BASELINE" ]; then
  echo "::warning title=TASK_OWNER::خيوط تحميل مباشرة زادت: $N > $BASELINE (استخدم TaskCenter.add)"
fi
echo "ℹ Thread{ في ملفات التحميل = $N (السقف $BASELINE) — بوابة تحذيرية، راجع README-gates.md"
exit 0
