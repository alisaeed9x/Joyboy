# Joyboy v1987 — الذاكرة: إفلات رنتايم التوقيع عند الضغط

## اتصلح
- لما النظام يطلب من التطبيق يفضّي ذاكرة، بقى بيسيب رنتايم فك التوقيع بتاع يوتيوب كمان (كان محجوز من أول تشغيل ومحدش بيفلتّه).

<details>
<summary>تفاصيل تقنية</summary>

- `Main.kt` — `onTrimMemory` / `onLowMemory`: زيادة `VideoInfoService.releaseSigRuntime()` مع `Glide.clearMemory()`.
- `MtEngine.java:60` بيحجز الرنتايم (`setKeepSigRuntimeAlive(true)`) والـflavor الأصلي للمحرك (`MobileMainApplication`) كان بيفلتّه عند ضغط الذاكرة — الـflavor ده مش موجود في Joyboy، فالرنتايم كان بيفضل محجوز طول الجلسة.
- `releaseSigRuntime` موصوف في المحرك نفسه بإنه آمن من أي خيط ومخصص للضغط. بيرجع يتبني لوحده عند أول فك توقيع تالي.

</details>
