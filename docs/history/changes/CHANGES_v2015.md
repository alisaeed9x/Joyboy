# Joyboy v2015 — دوران الشاشة بقى بحركة

## تحسين
- لما الفيديو العريض يفتح أفقي (أو ترجع طولي) الشاشة مابقتش تنقلب فجأة. بقى فيه انتقال قصير: تلاشي + تصغير بسيط بيرجع لحجمه، بنفس إحساس حركة الصفحات.

<details>
<summary>تفاصيل تقنية</summary>

- `Motion.kt:144-160` — `Motion.rotCross(view)` جديد: alpha 0.55→1 + scale 0.94→1، 200ms (`ROT_MS`)، بنفس `PAGE_EASE` بتاع حركة الصفحات، HARDWARE layer وقت الحركة بس وبعدين `LAYER_TYPE_NONE`.
- `Player.kt:9883-9898` — `onConfigurationChanged`: بقى يقارن الاتجاه الجديد بـ`lastLandCfg` ويشغّل `Motion.rotCross` على `videoBoxRef` (أو `decorView` لو السطح لسه ما اتجهزش) لما الاتجاه يتغيّر فعلًا. أول تغيير اتجاه بعد فتح المشغّل بيتحرك كمان.
- مفيش تغيير في منطق الدوران نفسه (`requestedOrientation` في `enterPageFull`/`onVideoSizeChanged` زي v2013).

</details>
