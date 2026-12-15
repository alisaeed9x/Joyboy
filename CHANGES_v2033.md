# Joyboy v2033 — إصلاح بناء v2032 (ملف جديد مش مسجّل في المانيفست)

## اتصلح
- بناء v2032 وقع لأن ملف الكود الجديد ماكانش مسجّل في `app/kt_manifest.txt`، ومهمة `pruneStaleKt` بتمسح أي ملف مش مسجّل قبل الكومبايل. الملف اتسجّل والبناء رجع.

## خد بالك
- نفس نتيجة v2031/v2032 اللي كانت مطلوبة: جي ترانس بيشتغل على قايمة مفاتيح جيميناي نفسها، قايمة واحدة وتوزيع واحد، ومفيش خانة ولا سؤال مفاتيح خاصة بجي ترانس.

<details>
<summary>تفاصيل تقنية</summary>

- سبب الفشل من لوج CI: `> Task :app:pruneStaleKt` ثم `pruning stale source: com/tttt/subtitler/KeysSource.kt` ثم `Unresolved reference 'KeysSource'` في `EngGtransPlug.kt:23` و`EngineList.kt:23`.
- `app/build.gradle.kts:139-151` — `pruneStaleKt` بيمسح كل `.kt` تحت `app/src/main/java` مش موجود في `app/kt_manifest.txt` (نفس اللي كسر v775).
- `app/kt_manifest.txt:150` — `com/tttt/subtitler/KeysSource.kt` اتضاف في مكانه الأبجدي (سطر واحد بس).
- الفحوصات التلاتة عدّت محليًا قبل الدفع: `check_manifest.sh` rc=0 · `check_engine_boundaries.sh` rc=0 · `no_gemini_build.sh` rc=0.

</details>
