# Joyboy v1996 — زر الرجوع من فيديو المتصفح بيرجّعك للصفحة

## اتصلح
- لو شغّلت فيديو من المتصفح ودوست زر الرجوع من المشغّل، بترجع لصفحة المتصفح اللي كنت فيها بنفس التابات والتاريخ، بدل ما التطبيق يقفل.

<details>
<summary>تفاصيل تقنية</summary>

- `JoyHost.kt:149-154` — `playStream` (مسار المتصفح) بقى بيحط `ret = "browser"` في intent المشغّل.
- المشكلة: `MainActivity` بتاعة المتصفح `singleTask` بـ`taskAffinity` لوحده (task منفصل)، والمشغّل بيتفتح بـ`NEW_DOCUMENT | MULTIPLE_TASK` + `autoRemoveFromRecents` (task تالت). من غير `ret`، `Player.returnToOrigin()` (`Player.kt:10260`) مكانش بيعمل حاجة، فقفل المشغّل كان بيقفل التاسك من غير ما يرجّع المتصفح.
- `returnToOrigin()` بيستدعي `openJoyboyBrowser()` → `singleTask` بتاعة المتصفح بترجع تقدم بنفس التابات، و`onNewIntent` من غير URL مابيعملش حاجة (`MainActivity.kt:446-457`).

</details>
