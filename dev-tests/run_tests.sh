#!/usr/bin/env bash
# تشغيل: bash dev-tests/run_tests.sh   (من جذر المشروع)
# بيعمل: (1) compile-check للمشروع كله مقابل android.jar + Media3 stubs  (2) اختبارات JVM للمحرك والصوت وHLS والـ prompts
# محتاج إنترنت لأول مرة بس (بينزل Kotlin compiler و android.jar و org.json من GitHub) — الباقي بيتخزن في $TOOLS
# (v589 T4) تنبيه: الاختبارات اتنقلت لـ app/src/test/java/devtests وبتتشغّل في CI (job «tests») بـ: gradle testDebugUnitTest
# السكريبت ده قديم (Engine/Core بقوا معتمدين على باقي التطبيق فمش بيتعملوا compile لوحدهم) — سيبته للمرجع بس.
set -e
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

# (v1694 — بطلب علي) بوابات التوصيل والشواهد بتتشغّل هنا (وجنب check_engine_boundaries.sh قبل أي push)
echo "== 0) بوابات التوصيل والشواهد"
bash "$ROOT/dev-tests/check_feature_wiring.sh" || exit 1
bash "$ROOT/dev-tests/check_deleted_features.sh" || exit 1
bash "$ROOT/dev-tests/check_manifest.sh" || exit 1   # (v1694) المانيفست بقى بوابة حقيقية (كان سايب Dub.kt/SrtCheck.kt المحذوفين)
TOOLS="${TOOLS:-$HOME/subtitler-tools}"
SRC="$ROOT/app/src/main/java/com/tttt/subtitler"
mkdir -p "$TOOLS" && cd "$TOOLS"

# (v589) نفس نسخة Kotlin بتاعة Gradle (build.gradle.kts) — كانت 1.9.24 ثابتة. تتقرا من هناك لو أمكن.
KV="${KOTLIN_VERSION:-$(grep -oE 'kotlin.android"\) version "[0-9.]+' "$ROOT/build.gradle.kts" | grep -oE '[0-9.]+$')}"; KV="${KV:-2.4.0}"
[ -f "kotlinc/.ver-$KV" ] || { rm -rf kotlinc; curl -fsL -o k.zip "https://github.com/JetBrains/kotlin/releases/download/v$KV/kotlin-compiler-$KV.zip" && unzip -q -o k.zip && rm k.zip && touch "kotlinc/.ver-$KV"; }
[ -f android34.jar ] || curl -sL -o android34.jar https://raw.githubusercontent.com/Reginer/aosp-android-jar/main/android-34/android.jar
if [ ! -d jsonout ]; then
  mkdir -p json jsonout
  for f in JSONObject JSONArray JSONException JSONTokener JSONString JSONPointer JSONPointerException ParserConfiguration JSONParserConfiguration JSONPropertyIgnore JSONPropertyName JSONStringer JSONWriter StringBuilderWriter; do
    curl -sL -o json/$f.java https://raw.githubusercontent.com/stleary/JSON-java/master/src/main/java/org/json/$f.java
  done
  java -m jdk.compiler/com.sun.tools.javac.Main -d jsonout json/*.java
fi
KC="$TOOLS/kotlinc/bin/kotlinc"; AJ="$TOOLS/android34.jar"; STD="$TOOLS/kotlinc/lib/kotlin-stdlib.jar"
OUT="$TOOLS/out"; rm -rf "$OUT" && mkdir -p "$OUT/all" "$OUT/app" "$OUT/t1" "$OUT/t2" "$OUT/t3"

echo "== 1) compile-check للتطبيق كله"
# (v177) compile-check الكامل اتشال: الـ stubs (R / ML Kit / ONNX) كانت قديمة والفحص كان بيطلّع OK غلط. البناء الحقيقي بيتعمل بـ Gradle على GitHub Actions.
echo "OK (skipped)"

echo "== 2) اختبارات JVM (المنطق بدون Android: Core/Store/AudioCore/Engine)"
# (v177) القايمة القديمة كانت متأخرة عن الكود. دلوقتي: ملفات المنطق + stubs لـ VisualMode (محتاج ML Kit)
NOUI="$(for n in Core Store AudioCore Engine BrainCore LinkCore LibraryCore Theme SubStyle PlayerLogic Recents Models ExtrasFlags Blur VideoLib Stats KeyVault Speech Coverage AudioEnc LiveLogic ModePrompts; do echo -n "$SRC/$n.kt "; done) $ROOT/dev-tests/logic-stubs/LogicStubs.kt"
"$KC" -jvm-target 17 -cp "$AJ:$TOOLS/jsonout" -d "$OUT/app" $NOUI 2>&1 | grep -E "error:|^ERROR" && exit 1 || true
CP="$OUT/app:$TOOLS/jsonout:$STD:$AJ"   # jsonout قبل android.jar عشان org.json الحقيقي يتقدم على الـ stubs
JOPT="-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t1" "$ROOT/dev-tests/EngineTest.kt" 2>&1 | grep error && exit 1 || true
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t2" "$ROOT/dev-tests/AudioHlsTest.kt" 2>&1 | grep error && exit 1 || true
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t3" "$ROOT/dev-tests/PromptTest.kt" 2>&1 | grep error && exit 1 || true
# EngineTest بيقرا الـ assets من المسار ده:
export SUBTITLER_ASSETS="$ROOT/app/src/main/assets"
java $JOPT -cp "$OUT/t1:$CP" EngineTestKt | grep -E "^(PASS|FAIL)|الاختبارات"
java $JOPT -cp "$OUT/t2:$CP" AudioHlsTestKt | grep -E "^(PASS|FAIL)|الاختبارات"
java $JOPT -cp "$OUT/t3:$CP" PromptTestKt
mkdir -p "$OUT/tB"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/tB" "$ROOT/dev-tests/BrainCoreTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/tB:$CP" BrainCoreTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/tL"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/tL" "$ROOT/dev-tests/RemoteLibTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/tL:$CP" RemoteLibTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t4"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t4" "$ROOT/dev-tests/SubStyleTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t4:$CP" SubStyleTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t5"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t5" "$ROOT/dev-tests/PlayerLogicTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t5:$CP" PlayerLogicTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t6"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t6" "$ROOT/dev-tests/MoreTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t6:$CP" MoreTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t7"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t7" "$ROOT/dev-tests/PhaseETest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t7:$CP" PhaseETestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t8"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t8" "$ROOT/dev-tests/BlurTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t8:$CP" BlurTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t9"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t9" "$ROOT/dev-tests/LibraryTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t9:$CP" LibraryTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t10"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t10" "$ROOT/dev-tests/SpeechTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t10:$CP" SpeechTestKt | grep -E "^(PASS|FAIL)|اختبارات"
mkdir -p "$OUT/t5"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t5" "$SRC/LockCore.kt" "$ROOT/dev-tests/LockTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t5:$CP" LockTestKt | grep -E "^(PASS|FAIL)|الاختبارات"
mkdir -p "$OUT/t10"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t10" "$ROOT/dev-tests/SoundTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t10:$CP" SoundTestKt | grep -E "^(PASS|FAIL)|الاختبارات"
mkdir -p "$OUT/t11"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t11" "$ROOT/dev-tests/CoverageTest.kt" 2>&1 | grep error && exit 1 || true
java $JOPT -cp "$OUT/t11:$CP" CoverageTestKt | grep -E "^(PASS|FAIL)|الاختبارات|فشل"
mkdir -p "$OUT/t13"
mkdir -p "$OUT/t15"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t15" "$ROOT/dev-tests/NoLossTest.kt" 2>&1 | grep -E "error:" && exit 1 || true
java $JOPT -cp "$OUT/t15:$CP" NoLossTestKt | tee /tmp/noloss.out | grep -E "^(PASS|FAIL)|اختبارات"
grep -q "^FAIL" /tmp/noloss.out && { echo "FAIL: اختبارات عدم الفقد"; exit 1; } || true
mkdir -p "$OUT/t16"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t16" "$ROOT/dev-tests/LiveTest.kt" 2>&1 | grep -E "error:" && exit 1 || true
java $JOPT -cp "$OUT/t16:$CP" LiveTestKt | tee /tmp/live.out | grep -E "^(PASS|FAIL)|اختبارات"
grep -q "^FAIL" /tmp/live.out && { echo "FAIL: اختبارات الترجمة الحية"; exit 1; } || true
mkdir -p "$OUT/t17"
"$KC" -jvm-target 17 -cp "$CP" -d "$OUT/t17" "$ROOT/dev-tests/ModePromptsTest.kt" 2>&1 | grep -E "error:" && exit 1 || true
java $JOPT -cp "$OUT/t17:$CP" ModePromptsTestKt | tee /tmp/modeprompts.out | grep -E "^(PASS|FAIL)|ModePromptsTest"
grep -q "^FAIL" /tmp/modeprompts.out && { echo "FAIL: ModePromptsTest"; exit 1; } || true
