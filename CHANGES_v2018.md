# Joyboy v2018 — مانع الإعلانات برّه الـAPK

## تحسين
- حجم التطبيق قلّ حوالي ٥ ميجا: مكتبة مانع الإعلانات بقت تتنزّل أول تشغيل بدل ما تكون جوه الـAPK.

## خد بالك
- أول تشغيل قبل ما المكتبة تنزّل: مانع الإعلانات بيقف شوية (مفيش حجب) لحد ما التنزيل يخلص، وبعدها بيشتغل لوحده من غير ما تقفل التطبيق.

<details>
<summary>تفاصيل تقنية</summary>

- `clint/.../QuiverGuardNative.kt:6-27` — اتشال `init { System.loadLibrary("adblockrust") }`. بقى فيه `loader: (() -> Boolean)?` بتحطه التطبيق، و`isReady()` بتعيد المحاولة كل مرة لحد ما تنجح.
- `clint/.../QuiverGuardEngine.kt:42-46` — `preload()` بترجع `FAILED` من غير أي نداء native لو المكتبة لسه ما اتحمّلتش (وما بتخزّنهاش في `lastFailure` فالمحاولة الجاية بتنجح).
- `clint/.../QuiverGuardCompiler.kt:66-71` — نفس الحارس في `compileLocked`.
- `NativeLibs.kt:28-29` — `Lib("adblockrust", …)` بالـsha256 للاتنين (arm64 `48e36a4e…`, armeabi `47f413f4…`).
- `app/build.gradle.kts:70` — `excludes += "**/libadblockrust.so"`.
- `JoyApp.kt:70-72` — `QuiverGuardNative.loader = { NativeLibs.use("adblockrust") }`.
- `native-libs/adblockrust-1-arm64-v8a.so.gz` و`-armeabi-v7a.so.gz` — اترفعوا للريبو (١.٢ و١.١ ميجا)، والاتنين اتأكدنا إنهم بيفكّوا لنفس البصمة.

</details>
