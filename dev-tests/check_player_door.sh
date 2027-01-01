#!/bin/bash
# (v2124) بوابة «باب المشغّل الواحد»: فتح المشغّل بيعدّي على PlayerLauncher، والسجل مايذكرش اسم مشغّل.
SRC="app/src/main/java/com/tttt/subtitler"
RED=""
BAD=$(grep -rn 'PlayerActivity::class' $SRC --include=*.kt | grep -vE "/(PlyClassicPlug|Player)\.kt:" | head -5)
[ -z "$BAD" ] || RED=$(printf '%s\n%s\n' "$RED" "فتح مشغّل برّه الباب (استخدم PlayerLauncher.intent): $BAD")
BADR=$(grep -nE 'ClassicPlayerPlug|PlyClassic|PlayerActivity' $SRC/PlayerRegistry.kt $SRC/PlayerLauncher.kt 2>/dev/null | head -3)
[ -z "$BADR" ] || RED=$(printf '%s\n%s\n' "$RED" "السجل/الباب بيذكر اسم مشغّل: $BADR")
if [ -n "$RED" ]; then echo "❌ بوابة باب المشغّل:"; printf '%s\n' "$RED" | sed '/^$/d;s/^/   - /'; exit 1; fi
echo "✅ بوابة باب المشغّل: صفر كسور"
