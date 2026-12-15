# Joyboy v2032 — إصلاح بناء v2031 (بوابة فصل المحركات)

## اتصلح
- بناء v2031 وقع على بوابة فصل المحركات: ملف محرك ماينفعش يذكر محرك تاني. التغيير اتعمل من غير ما المحرك يعرف صاحبه.

## خد بالك
- نفس نتيجة v2031: جي ترانس بيشتغل على قايمة مفاتيح جيميناي نفسها، قايمة واحدة وتوزيع واحد، ومفيش خانة ولا سؤال مفاتيح خاصة بجي ترانس.

<details>
<summary>تفاصيل تقنية</summary>

- `dev-tests/check_engine_boundaries.sh` القاعدة (ب): `EngGtransPlug.kt` كان بيذكر `GemKeys`/`GemPlug` مباشرة — مرفوض. القاعدة (أ) كمان بتمنع رموز جيميناي برّه ملفاته.
- `KeysSource.kt` (ملف جديد، محايد): `put(id, EngineKeys)` / `get(id)` — قناة حقن مفاتيح من غير أي اسم محرك.
- `EngineList.kt:22` — `init { KeysSource.put("gtrans", GemPlug.keys) }`. الحقن في ملف التسجيل، وهو الملف الوحيد المسموح له يذكر كل المحركات.
- `EngGtransPlug.kt:22-28` — `kit` بيقرا من `KeysSource.get(id)` بدل `GemKeys`.
- `EngGtransPlug.kt:40-41` — `txKeys()`/`trKeys()` بقوا `kit.all()`.
- `EngGtransPlug.kt:53-56` — `needKey = false` و`ensureKeys` بيكمّل و`keyGuide` فاضي: مفيش برومبت جديد خالص، والرسالة بتظهر في اللوج من `notReady()` لو القايمة فاضية.
- البوابتين عدّوا محليًا: `check_engine_boundaries.sh` rc=0 و`no_gemini_build.sh` rc=0.

</details>
