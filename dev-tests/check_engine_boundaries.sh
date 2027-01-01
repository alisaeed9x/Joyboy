#!/bin/bash
# (v1519) بوابة فصل المحركات الآلية — خطة الفصل النهائي قسم ٦.
# بتفشل (exit 1) وتطبع القايمة الحمرا الكاملة لو أي حد اتكسر:
#   أ) رموز محرك/حالة مشتركة برّه ملفات Eng*.kt وEngineList.kt
#   ب) ملف Eng<X> بيذكر نوع/ثابت/مفتاح e.<Y> لمحرك تاني
#   ج) المشغّل/الخدمات بيذكروا اسم محرك مسجّل
#   د) (v1555) ممنوع override مكرر لنفس العضو في نفس الملف — غلطة من النوع ده كسرت بناء سابق (override val مكرر دايمًا غلط؛ override fun مكرر غلط إلا دوال مراقبي النصوص)
# الشغل من جذر الريبو. في CI: job «tests» (بعد موافقة صاحب المشروع على تعديل build.yml).
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
fails=0
say() { printf '%s\n' "$1"; }

# ══ الاستثناءات الموثقة (بالاسم والسبب) — الهدف صفر استثناء مع إقفال الحزم ══
# E1 EngineRegistry.kt: تسجيل المحركات (BASE/ALL) + أسماء بروتوكول الريموت القديمة (R8).
#    تسجيل GemPlug ينتقل لـ EngineList.kt في حزمة W5؛ أسماء السلك القديمة تفضل هنا بس.
# E2 EngineCfg.kt: LEGACY_OWNER="gemini" — مالك هجرة الإعدادات العامة القديمة (توافق النسخ القديمة)، مش مرجع كود.
# E3 app/src/test/**: اختبارات العزل بتذكر المحركين عمدًا عشان تثبت الفصل (الخطة فقرة د).

is_eng_file() { case "$(basename "$1")" in Eng[A-Z]*.kt|EngineList.kt) return 0;; *) return 1;; esac; }

# ── أ) ──
say "── (أ) رموز محرك/حالة مشتركة برّه Eng*.kt + EngineList.kt ──"
PAT='GemPlug|\bGem[A-Z][A-Za-z0-9_]*|"gemini"|e\.gemini\.|ModePrompts|PromptBuilder|\bApi\.|\bPool\b|\bQuota\b|KeyModes|Overload|\bModels\.|Cfg\.keys\("(keys|backup|extra|viskeys)"\)|"g_wav"|"g_aac"'
find "$SRC" -name '*.kt' | sort | while read -r f; do
  is_eng_file "$f" && continue
  case "$f" in
    */EngineRegistry.kt) grep -nE "$PAT" "$f" | grep -vE 'listOf\(|BASE|\+ EchoPlug' | sed "s|^|A $f:|";;   # E1: التسجيل + R8 بس
    */EngineCfg.kt)      grep -nE "$PAT" "$f" | grep -v 'LEGACY_OWNER' | grep -v 'e\.gemini\.' | sed "s|^|A $f:|";;   # E2: مالك الهجرة بس (مساحة جيميناي هنا = ترحيلات التوافق بس)
    *)                   grep -nE "$PAT" "$f" | sed "s|^|A $f:|";;
  esac
done
find app/src/test -name '*.kt' 2>/dev/null | sort | while read -r f; do :; done   # E3: الاختبارات مستثناة من (أ)

# ── ب) ──
say "── (ب) ملف محرك بيذكر محرك تاني ──"
# بادئات المحركات من أسماء الملفات (EngGem* ← Gem، EngEcho* ← Echo)
prefixes=$(ls "$SRC"/Eng[A-Z]*.kt 2>/dev/null | xargs -n1 basename | sed -E 's/^Eng([A-Z][a-z]+).*/\1/' | sort -u)
for f in "$SRC"/Eng[A-Z]*.kt; do
  [ -e "$f" ] || continue
  base=$(basename "$f")
  own=$(printf '%s' "$base" | sed -E 's/^Eng([A-Z][a-z]+).*/\1/')
  for p in $prefixes; do
    [ "$p" = "$own" ] && continue
    lp=$(printf '%s' "$p" | tr 'A-Z' 'a-z')
    ns=$(grep -hoE 'override val id = "[a-z0-9_]+"' "$SRC"/Eng${p}*.kt 2>/dev/null | head -1 | cut -d'"' -f2); [ -n "$ns" ] || ns="$lp"
    grep -nE "\b${p}[A-Z][A-Za-z0-9_]*|\b${p}Plug\b|e\.${ns}\.|\"${ns}\"" "$f" | sed "s|^|B $f:|"
  done
done

# ── ج) ──
say "── (ج) المشغّل/الخدمات بيذكروا محرك مسجّل ──"
# أسماء المحركات المسجلة: من EngineList.kt (بعد W5)، وإلا من EngineRegistry.BASE
if [ -f "$SRC/EngineList.kt" ]; then
  names=$(grep -oE '\b[A-Z][A-Za-z0-9_]*Plug\b' "$SRC/EngineList.kt" | grep -vx EnginePlug | sort -u)
else
  names=$(grep -oE '\b[A-Z][A-Za-z0-9_]*Plug\b' "$SRC/EngineRegistry.kt" | grep -vx EnginePlug | sort -u)
fi
ids=""
for n in $names; do
  pf=$(ls "$SRC"/Eng[A-Z]*.kt 2>/dev/null | xargs grep -l "object $n" 2>/dev/null | head -1)
  [ -n "$pf" ] && ids="$ids $(grep -oE 'override val id = "[a-z0-9_]+"' "$pf" | head -1 | cut -d'"' -f2)"
done
for f in Player.kt PlayerPad.kt TrWizard.kt Main.kt RemoteClient.kt Backup.kt KeyVault.kt; do
  [ -f "$SRC/$f" ] || continue
  for n in $names; do grep -nE "\b$n\b" "$SRC/$f" | sed "s|^|C $SRC/$f:|"; done
  for i in $ids; do [ -n "$i" ] && grep -nE "\"$i\"" "$SRC/$f" | sed "s|^|C $SRC/$f:|"; done
done

# ── النتيجة ──
# الـ while loops فوق بتشتغل في subshells، فبنعيد الحساب هنا بشكل صريح:
RED=$( { find "$SRC" -name '*.kt' | sort | while read -r f; do
    is_eng_file "$f" && continue
    case "$f" in
      */EngineRegistry.kt) grep -nE "$PAT" "$f" 2>/dev/null | grep -vE 'listOf\(|BASE|\+ EchoPlug' | grep -q . && echo "$f";;
      */EngineCfg.kt)      grep -nE "$PAT" "$f" 2>/dev/null | grep -v 'LEGACY_OWNER' | grep -v 'e\.gemini\.' | grep -q . && echo "$f";;
      *)                   grep -qE "$PAT" "$f" 2>/dev/null && echo "$f";;
    esac
  done
  for f in "$SRC"/Eng[A-Z]*.kt; do
    [ -e "$f" ] || continue
    base=$(basename "$f"); own=$(printf '%s' "$base" | sed -E 's/^Eng([A-Z][a-z]+).*/\1/')
    for p in $prefixes; do
      [ "$p" = "$own" ] && continue
      lp=$(printf '%s' "$p" | tr 'A-Z' 'a-z')
      grep -qE "\b${p}[A-Z][A-Za-z0-9_]*|\b${p}Plug\b|e\.${lp}\.|\"${lp}\"" "$f" && echo "$f"
    done
  done
  for f in Player.kt PlayerPad.kt TrWizard.kt Main.kt RemoteClient.kt Backup.kt KeyVault.kt; do
    [ -f "$SRC/$f" ] || continue
    for n in $names; do grep -qE "\b$n\b" "$SRC/$f" && echo "$SRC/$f"; done
    for i in $ids; do [ -n "$i" ] && grep -qE "\"$i\"" "$SRC/$f" && echo "$SRC/$f"; done
  done
} | sort -u )

# (د) v1555: override مكرر لعضو من عقد المحرك في نفس الملف (زي hasModelChoice اللي كسرت بناء سابق) — مقصور على أعضاء العقد عشان الكلاسات الداخلية المتكررة الشرعية
CONTRACT_MEMBERS='hasModelChoice|needsKey|modelDefault|defaultKeyMode|netHost|keyHint|keysTitle|keysHintTr|keys|id|nameAr|icon|color|modeWav|modeAac|modeTxOnly|caps|speedPresets|toggles|textSettings|choices|syncKeyFields|llm|needKey|needModel|modelMissing|keysReady|modelName|modelNote|currentModel|setModel|modelIds|listModels|createSession|settingsSection|engineLabel|applyKeyMode|keyModeIndex|toggleOn|setToggle|textVal|setText|quotaText|quotaRows|attach|overloaded|keyGuide|ensureKeys|ensureKeysSoft|promptLangs|promptStyles|promptTemplates|promptGroups|balancedRun|label'
DUPD=$( for f in "$SRC"/*.kt; do
  [ -e "$f" ] || continue
  grep -oE "override (val|fun) ($CONTRACT_MEMBERS)\$?" "$f" 2>/dev/null | sed 's/[$]$//' | sort | uniq -d | sed "s|^|$f: |"
done )
RED=$(printf '%s\n' "$RED" "$DUPD" | grep -v '^$' | sort -u)

# (v1556) getter الموديل الموحّد: currentModel اتلغى من العقد — ممنوع ترجع برّه ملفات المحركات
CURM=$(grep -rn 'currentModel' "$SRC" 2>/dev/null | grep -v '/Eng' || true)
RED=$(printf '%s\n' "$RED" "$CURM" | grep -v '^$' | sort -u)

# (v1562) (هـ) أي ملف برّه ملفات المحركات بيبدأ جلسة محرك (EngineRegistry.session) لازم يعدّي على البوابة الموحدة startBlockReason — كان BgTranslate بيفحص المفاتيح بطريقته ويرفض محرك من غير مفاتيح
SESSD=$( for f in "$SRC"/*.kt; do
  [ -e "$f" ] || continue
  b=$(basename "$f")
  case "$b" in Eng*|EngineRegistry.kt) continue ;; esac
  if grep -q 'EngineRegistry\.session(' "$f" 2>/dev/null && ! grep -q 'startBlockReason' "$f" 2>/dev/null; then
    echo "$f: بيبدأ جلسة محرك من غير startBlockReason"
  fi
done )
RED=$(printf '%s\n' "$RED" "$SESSD" | grep -v '^$' | sort -u)

if [ -n "$RED" ]; then
  say ""
  say "❌ بوابة الفصل: ملفات كاسرة للحدود:"
  printf '%s\n' "$RED" | sed 's|^|   - |'
  exit 1
fi
say ""
say "✅ بوابة الفصل: صفر كسور (أ، ب، ج، د، هـ)"
exit 0
