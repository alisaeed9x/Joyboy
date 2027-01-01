# Joyboy v2026 — قايمة الاشتراكات كاملة · تسخين أخف

## اتصلح
- قايمة الاشتراكات كانت ناقصة (بتبني من فيد الاشتراكات بدل قنوات حسابك). بقت تجيب قنوات الحساب الأول، ولو ردّ فاضي بتجرب تبويب تاني قبل ما ترجع للفيد.

## تحسين
- تسخين الفيديوهات (اللي بيخلي التشغيل يفتح بسرعة) مابقاش يعيد تسخين نفس الفيديو ولا يكدّس دفعات ورا بعض، فمابقاش يزاحم باقي الصفحة.

<details>
<summary>تفاصيل تقنية</summary>

- `YtAccount.kt:274-283` — `syncSubs`: لو `getSubscribedChannels()` رجّع صفر عناصر، بنجرب `getSubscribedChannelsByNewContent()` قبل `feedChannels()`. السبب: `BrowseService2.getSubscribedChannels` (`BrowseService2.kt:160-162`) بيعمل `TV ?: Web`، ومسار TV بيرجّع جروب **فاضي مش null** فمسار الويب مابيتجربش أبدًا. اللوج بقى بيقول المسار (`مسار=main|newContent|feed`) — الترتيب زي ما هو، مفيش فرز جديد.
- `YtProUi.kt:1412-1432` — `prewarmVisible`: `warmed` (Set للمعرّفات اللي اتسخنت) + `warmBusy` (حد أقصى ٤ في نفس الوقت) قبل إرسال أي `YtFast.warm`.

</details>
