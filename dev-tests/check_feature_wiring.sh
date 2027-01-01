#!/bin/bash
# (v1694 — بطلب علي) بوابة توصيل الميزات: بتفشل (exit 1) لو اتكسر أي عقد من dev-tests/feature_contracts.md أو كارت من recurring_bugs.md.
# الشغل من جذر الريبو. بيتشغّل قبل أي push جنب check_engine_boundaries.sh.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
RED=""

# 1) ممنوع أسماء/معرّفات محركات بالحرف في Player/ToolBox/SimpleEngine (الانطباق بالـ caps بس) — عيب نوع 20
HITS=$(grep -nE '"(moon|sense|groq|gemini|echo)"' "$SRC/Player.kt" "$SRC/ToolBox.kt" "$SRC/SimpleEngine.kt" 2>/dev/null)
[ -n "$HITS" ] && RED=$(printf '%s\n%s\n' "$RED" "اسم محرك صريح في ملف ممنوع:" "$HITS")

# 2) مصدر واحد لنص عمر الفيديو: جسم ageOf (بصمة «دقيقتين») يبقى في YtModels.kt بس — بطاقة A / عيب 27
DUP=$(grep -rln '"منذ " + when' "$SRC" 2>/dev/null | grep -v 'YtModels.kt')
[ -n "$DUP" ] && RED=$(printf '%s\n%s\n' "$RED" "نسخة مكررة من منطق عمر الفيديو في:" "$DUP")

# 3) كل بنّاء كروت فيديو لازم يعدّي على YtAge.label (مباشرة أو عبر ageTxt) — بطاقة A
for f in YtProUi.kt YtWatch.kt YtChannel.kt; do
  grep -q 'YtAge.label' "$SRC/$f" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "$f بيبني كروت من غير YtAge.label")
done

# 4) عقد Groq: ترجمة Groq (GroqApi.translate) ما بتتناداش من برّه ملفات المحرك — بطاقة C
GOUT=$(grep -rln 'GroqApi\.translate' "$SRC" 2>/dev/null | grep -vE 'EngGroq[^/]*\.kt')
[ -n "$GOUT" ] && RED=$(printf '%s\n%s\n' "$RED" "GroqApi.translate بتتنادى من برّه EngGroq*:" "$GOUT")

# 5) أدوات المركز: الشيت بيعرض المنطبق بس + سطر CheckLog لكل أداة + تحكم On/Off من الشيت — عيوب 8/10/11
grep -q 'filter { it.applies }' "$SRC/Player.kt" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "شيت الأدوات مش بيفلتر بالانطباق (applies)")
grep -q 'ToolBox.logAll' "$SRC/Player.kt" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "مفيش ToolBox.logAll في المشغّل (الأدوات مش مرئية في CheckLog)")
grep -q 'ToolBox.toolSet' "$SRC/Player.kt" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "مفيش تحكم On/Off للأدوات من شيت المشغّل")

# 6) نقطة البدء المركزية: كل مدخل بدء ترجمة بيعدّي على startGateAsk — بطاقة B
N=$(grep -c 'startGateAsk' "$SRC/Player.kt" 2>/dev/null || echo 0)
[ "$N" -ge 4 ] || RED=$(printf '%s\n%s\n' "$RED" "startGateAsk مش مستخدمة في كل مداخل البدء (اتلاقت $N مرة، المطلوب 4+)")
# (v1735) من v1734 باب البدء الوحيد هو startTranslation: كل أغلفة البدء بتنادي عليه، فالعدّاد القديم (5+) بقى 4+ وبنفحص الباب نفسه
NS=$(grep -c 'startTranslation(' "$SRC/Player.kt" 2>/dev/null || echo 0)
[ "$NS" -ge 5 ] || RED=$(printf '%s\n%s\n' "$RED" "باب البدء الوحيد startTranslation مش مستخدم في أغلفة البدء (اتلاقت $NS مرة، المطلوب 5+)")
# (v1735 — المرحلة 4أ) لقطة الإعدادات من مكان واحد: Cfg.snapshot ممنوع في Player.kt بره refreshConf
NC=$(grep -c 'Cfg\.snapshot()' "$SRC/Player.kt" 2>/dev/null); NC=${NC:-0}
[ "$NC" -eq 0 ] || RED=$(printf '%s\n%s\n' "$RED" "Cfg.snapshot() في Player.kt ($NC مرة) — لازم من PlaySession.refresh (عن طريق refreshConf) بس")   # (v2126)


# (v1738 — المرحلة 5ب) حرّاس المالك الواحد (مفاتيح لها مالك، دوال متكررة، تدقيق مفاتيح Cfg)
OWN=$(bash dev-tests/check_decision_owners.sh 2>&1) || RED=$(printf '%s\n%s\n' "$RED" "$OWN")

# 7) المترجم الخارجي موحّد: محرّكات التفريغ بتعدّي على TrRouter وممنوع النداء المباشر لـ GFreeTr — عيب 1 (Fallback-Hijack)
for f in EngFrameText.kt EngSenseVoice.kt; do
  grep -q 'TrRouter.translate' "$SRC/$f" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "$f بتترجم من غير TrRouter")
  grep -q 'GFreeTr\.translate' "$SRC/$f" 2>/dev/null && RED=$(printf '%s\n%s\n' "$RED" "$f لسه بينادى GFreeTr.translate مباشرة")
done

# 8) (v1696) القسم/المحرك/المصدر: كل بدء من شيت المشغّل يعدّي على trSectionEnforce · رف «الكل» بالميديا ماركّه NO_SWIPE (السويب بين التابات) ومفيش كارت المصطادة القديم
grep -q 'trSectionEnforce()' "$SRC/Player.kt" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "Player.kt: مفيش trSectionEnforce (زرار ابدأ ممكن يعلّق بمحرك/مصدر مش متّسقين)")
grep -q 'SwipeFrame.NO_SWIPE' "$SRC/AllRail.kt" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "AllRail.kt: الرف الأفقي مش ماركّه NO_SWIPE (السحب عليه هيبدّل لتاب الموسيقى)")
grep -q 'hitsNoSwipe' "$SRC/MediaSwitch.kt" 2>/dev/null || RED=$(printf '%s\n%s\n' "$RED" "SwipeFrame مابيحترمش NO_SWIPE")
grep -q 'listOf<Any>(webFolder)' "$SRC/LibraryUi.kt" 2>/dev/null && RED=$(printf '%s\n%s\n' "$RED" "كارت «الفيديوهات المصطادة» رجع في صف الميديا (اتشال بطلب علي)")

bash dev-tests/check_player_door.sh || RED=$(printf '%s\n%s\n' "$RED" "بوابة باب المشغّل فشلت (شوف اللي فوق)")   # (v2124)
bash dev-tests/check_player_hub.sh || RED=$(printf '%s\n%s\n' "$RED" "بوابة PlayerHub فشلت (شوف اللي فوق)")   # (v2125)
bash dev-tests/check_player_matrix.sh || RED=$(printf '%s\n%s\n' "$RED" "بوابة مصفوفة المشغّل فشلت (شوف اللي فوق)")   # (v2128)

if [ -n "$RED" ]; then
  printf '%s\n' "❌ بوابة التوصيل:"
  printf '%s\n' "$RED" | grep -v '^$' | sed 's|^|   - |'
  exit 1
fi
printf '%s\n' "✅ بوابة التوصيل: صفر كسور (1-8)"
exit 0
