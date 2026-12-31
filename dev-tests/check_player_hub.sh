#!/bin/bash
# (v2125) بوابة «PlayerHub»: ممنوع أي ملف برّه ملفات المشغّل يذكر PlayerActivity في الكود (التعليقات والنصوص مسموحة). الكلام مع المشغّل عن طريق PlayerHub.
SRC="app/src/main/java/com/tttt/subtitler"
RED=""
BAD=$(for f in $(find $SRC -name '*.kt' | grep -vE "/(Player|PlayerQuiz|PlyClassicPlug)\.kt$"); do
  sed -E 's/"([^"\\]|\\.)*"//g' "$f" | grep -nE 'PlayerActivity' | grep -vE '^[0-9]+:[[:space:]]*(//|/\*|\*)' | sed -E 's#//.*$##' | grep -E 'PlayerActivity' | sed "s#^#$f:#"
done | head -8)
[ -z "$BAD" ] || RED=$(printf '%s\n%s\n' "$RED" "ذكر PlayerActivity برّه ملفات المشغّل (كلّم PlayerHub): $BAD")
BADH=$(grep -nE 'PlayerActivity|ClassicPlayer|PlyClassic' $SRC/PlayerHub.kt 2>/dev/null | grep -vE '^[0-9]+:[[:space:]]*(//|/\*|\*)' | head -3)
[ -z "$BADH" ] || RED=$(printf '%s\n%s\n' "$RED" "PlayerHub بيذكر اسم مشغّل: $BADH")
if [ -n "$RED" ]; then echo "❌ بوابة PlayerHub:"; printf '%s\n' "$RED" | sed '/^$/d;s/^/   - /'; exit 1; fi
echo "✅ بوابة PlayerHub: صفر كسور"
