#!/bin/bash
# (v1519) خطة الفصل (هـ): فحص جاهزية «فصل جيميناي» من غير CI.
# الشرط: كل إشارة لرموز جيميناي (GemPlug / EngGem* / GemLlm / e.gemini. / assets/engines/gemini)
# برّه ملفات المحرك لازم تبقى في EngineList.kt بس. لو شرط ده صفر:
#   فصل المحرك = حذف EngGem*.kt + سطر التسجيل في EngineList + assets/engines/gemini،
#   وباقي التطبيق ميفترضش وجوده (سلوك «مفيش محرك بيدعم الميزة» مغطّى بالعقود).
# في CI (بعد موافقة صاحب المشروع على build.yml): نفس الفحص + compile حقيقي بدون ملفات المحرك.
set -u
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/tttt/subtitler
echo "── فحص جاهزية فصل جيميناي ──"
hits=$(grep -rlnE 'GemPlug|EngGem|GemLlm|e\.gemini\.|assets/engines/gemini' "$SRC" --include='*.kt' \
  | grep -vE '/EngGem[^/]*\.kt$' | grep -v '/EngineList\.kt$' | grep -v '/EngineCfg\.kt$' || true)   # EngineCfg: مالك ترحيلات التوافق (E2 موثقة في البوابة) — مساحة جيميناي فيها ترحيلات بس
res=$(grep -rln 'gemini' app/src/main/res app/src/main/AndroidManifest.xml 2>/dev/null || true)
fail=0
if [ -n "$hits" ]; then echo "❌ مراجع جيميناي برّه ملفات المحرك وEngineList:"; echo "$hits" | sed 's/^/   - /'; fail=1; fi
if [ -n "$res" ]; then echo "❌ ذكر gemini في الموارد:"; echo "$res" | sed 's/^/   - /'; fail=1; fi
if [ $fail -eq 0 ]; then echo "✅ unplug-ready: فصل جيميناي = حذف ملفاته + سطر EngineList"; else exit 1; fi
