# الثيمات والتصميم

> الفحص ساكن على v2360/v2361 (31/12). مفيش compile ولا تجربة على جهاز. دي **جولة أولى** مش مراجعة كاملة.

**ما اتعملش فحص بصري، فمفيش تعارض ثيم مثبت.** مؤشرات للمراجعة:
- INFO: حوالي 1135 لون مكتوب بالإيد في app (منهم Player.kt 133، TvHome.kt 63، PlayerPad.kt 46). العدد لوحده مش عطل.
- INFO: بوابة الزجاج: 69 لون زجاج بالإيد والسقف 64.
- INFO: [PrayerWidget.kt:100](../../app/src/main/java/com/tttt/subtitler/PrayerWidget.kt#L100) الويدجت بيمشي على ليلي/نهاري النظام مش ثيم التطبيق (ممكن يكون مقصود).
- التصميم الفعلي بيتحدد من [Theme.kt:80-83](../../app/src/main/java/com/tttt/subtitler/Theme.kt#L80-L83) (classic/material/neo)، و`joyNeo` في clint بيتظبط من Theme.kt:92 وJoyFx.kt:33.
