# Joyboy v2035 — شيل زرار «لفّ الشاشة» اللي بيظهر جنب الشاشة

## اتشال
- الزرار 🔄 اللي كان بيظهر على الحافة اليمين لما التطبيق يدور وانت برّه المشغّل. مابقاش موجود خالص.
- ما فيش حاجة اتغيّرت في التدوير نفسه: المشغّل بيلف عادي، وزرار التدوير جوّه المشغّل زي ما هو.

<details>
<summary>تفاصيل تقنية</summary>

- الملف `RotateHint.kt` اتشال بالكامل (كان `object RotateHint` + `Hint` + `OrientationEventListener` + مؤقّت الإظهار ٩٠٠ms والإخفاء ٧ ثواني).
- `Main.kt:1023` — سطر `RotateHint.attach(this)` اتشال، ومكانه مافيش أي بديل.
- `app/kt_manifest.txt` — سطر `com/tttt/subtitler/RotateHint.kt` اتشال (وإلا `pruneStaleKt`/`check_manifest.sh` كان هيقف).
- `app/src/main/baseline-prof.txt` — تلات سطور بروفايل كانت بتشاور على الكلاس المحذوف اتشالوا.
- ما اتلمسش: `Player.kt` مسار التدوير (`onConfigurationChanged` · `Motion.rotCross` عند `Player.kt:9927-9928` · زرار التدوير عند `Player.kt:9874`) و`Motion.kt:148` — كلهم زي ما هم.
- الفحوصات: `check_manifest.sh` · `check_engine_boundaries.sh` · `no_gemini_build.sh` كلها rc=0.

</details>
