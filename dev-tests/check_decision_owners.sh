#!/bin/bash
# (v1738 — المرحلة 5ب) حرّاس «قرار واحد، مالك واحد». بيتنادى من check_feature_wiring.sh (فبيشتغل مع البوابات الأربع).
# 1) مفاتيح لها مالك: ممنوع Cfg.put بحرفها بره المالك  2) دوال مساعدة متكررة  3) تدقيق مفاتيح Cfg: مفتاح جديد بيتكتب ومحدش بيقراه بيوقّع الباب (استثناءات في cfg_key_allow.txt)
SRC="app/src/main/java/com/tttt/subtitler"
RED=""
# 1) مفاتيح لها مالك
OWNED='tr_src|tr_kind|tr_s_only|tr_audio_engine_id|visual_engine_id'
OWNERS='TrState.kt|LegacyMigrations.kt|EngineCfg.kt|EngGemPlug.kt'
BAD=$(grep -nE "\.put\(\"($OWNED)\"" $SRC/*.kt 2>/dev/null | grep -vE "/($OWNERS):" | head -5)
[ -z "$BAD" ] || RED=$(printf '%s\n%s\n' "$RED" "مفتاح له مالك (TrState) اتكتب بره المالك: $BAD")
# 2) دوال مساعدة متكررة (نفس الاسم أكتر من تعريف)
for f in engSync setSpeedSt loadEng selectEng startTranslation refreshConf liveConf; do
  FILES="$SRC/*.kt"; [ "$f" = startTranslation ] && FILES="$SRC/Player.kt"   # باب البدء بتاع المشغّل بس (فيه دالة بنفس الاسم في شاشة الأغاني)
  N=$(grep -hE "fun $f\b" $FILES 2>/dev/null | wc -l)
  [ "$N" -le 1 ] || RED=$(printf '%s\n%s\n' "$RED" "الدالة $f متعرّفة $N مرة (لازم مرة واحدة)")
done
# 2ب) قايمة مفاتيح «يلا ابدا» من مكان واحد (TrState.armKeys): ممنوع نسخة يدوية في Player
BADSK=$(grep -nE 'val sk = listOf\("lang"' $SRC/Player.kt | head -3)
[ -z "$BADSK" ] || RED=$(printf '%s\n%s\n' "$RED" "قايمة مفاتيح يلا ابدا يدوية في Player (استخدم TrState.settingsSnapshot): $BADSK")
# 2ج) (v1741 — المرحلة 6أ) إعادة البدء («من الأول» / من باتش / باتش لوحده) بتعدّي على الباب: الباب يفحص الأول وبعدين يمسح. ممنوع الدوال/النمط القديم اللي كان بيمسح قبل الباب (redoGo · trFresh · go بتاعة لوحة الباتشات · مزامنة نوع + redoAll على خيط جنب بعض خارج redoExecute)
BADREDO=$(grep -nE 'fun (redoGo|trFresh)\b|redoGo\(|trFresh\(|fun go\(label|syncTxFlag\(.*redoAll' $SRC/Player.kt 2>/dev/null | grep -v 'rd.keep' | head -5)
[ -z "$BADREDO" ] || RED=$(printf '%s\n%s\n' "$RED" "مسح قبل الباب (استخدم startFresh / StartReq(redo=...) — المسح جوه redoExecute بس): $BADREDO")
# 3) تدقيق مفاتيح Cfg
ALLOW="dev-tests/cfg_key_allow.txt"
NEW=$(python3 - "$SRC" "$ALLOW" <<'PY'
import re, sys, glob
src, allow = sys.argv[1], sys.argv[2]
w, r = set(), set()
for f in glob.glob(src + "/*.kt"):
    t = open(f, encoding="utf-8", errors="ignore").read()
    for m in re.finditer(r'Cfg\.put\("([A-Za-z0-9_]+)"', t): w.add(m.group(1))
    for m in re.finditer(r'(?:Cfg\.(?:str|int|bool|long|float|has)|getString|getBoolean|getInt)\("([A-Za-z0-9_]+)"', t): r.add(m.group(1))
ok = set(l.strip() for l in open(allow, encoding="utf-8") if l.strip() and not l.startswith("#"))
print(" ".join(sorted(k for k in w - r - ok if not k.startswith("mig_"))))
PY
)
[ -z "$NEW" ] || RED=$(printf '%s\n%s\n' "$RED" "مفاتيح Cfg بتتكتب ومحدش بيقراها (اقراها أو شيلها أو ضيفها في dev-tests/cfg_key_allow.txt بسبب): $NEW")
if [ -n "$RED" ]; then echo "❌ حرّاس المالك الواحد:"; printf '%s\n' "$RED" | sed '/^$/d;s/^/   - /'; exit 1; fi
echo "✅ حرّاس المالك الواحد: صفر كسور"
