# Joyboy v1998 — التابات المتوقفة: تابين شغّالين بس + لوج بالأرقام

## اتغير
- المتصفح بقى يفضّي ذاكرة التابات الزيادة ويسيب تابين شغّالين (اللي إنت عليه واللي قبله)، ويرجّعهم زي ما كانوا لما ترجع.

<details>
<summary>تفاصيل تقنية</summary>

- `MainTabDelegate.kt:472` — `parkInactiveTabs`: شرط `tabs.size <= 2` خروج، و`secondId` = أحدث تاب غير نشط بـ`lastActiveAt` بيفضل حي مع النشط.
- `MainTabDelegate.kt:487` — سطر لوج لكل تاب بيتوقف: المعرّف + الرابط.
- `MainTabDelegate.kt:493` — لوج ملخّص: عدد اللي اتوقف وعدد اللي فضل شغّال.
- `MainTabDelegate.kt:514` — لكل تاب بيرجع: `restoreState` نجح ولا فشل (وفشل → بيفتح الرابط).
- `MainTabDelegate.kt:523` — ملخّص الرجوع: كام استرجاع كامل وكام بالرابط.
- `MainTabDelegate.kt:527` — `jlog()` بيروح لـ`JoyHost.log` = نفس لوج البرنامج (📜).

</details>
