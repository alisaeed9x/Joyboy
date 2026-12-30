# الأمان

> الفحص ساكن على v2360/v2361 (31/12). مفيش compile ولا تجربة على جهاز. دي **جولة أولى** مش مراجعة كاملة.

## SEC-01 · P0 · Confirmed · توكن GitHub مدمج
- [GhCi.kt:45-66](../../app/src/main/java/com/tttt/subtitler/GhCi.kt#L45-L66) `GhSecret.open()`: البيانات والمفتاح وطريقة الفك كلهم في نفس الملف، والريبو public. التشفير ده تمويه بس.
- ما فكّيتش التوكن وما جرّبتش صلاحياته.
- الإصلاح: **الغي التوكن ده من GitHub فورًا.** بعدها شيل التوكن من التطبيق (الريبو عام، فقراءة الـReleases مش محتاجة توكن؛ لوجات Actions هي اللي محتاجة).
- اختبار: فحص في CI يمنع أي سر مدمج.

## SEC-02 · P0 · Confirmed · مفتاح التوقيع
- `app/subtitler.keystore` متتبّع في git، وباسورده في [build.gradle.kts:19](../../app/build.gradle.kts#L19).
- أي حد يقدر يوقّع APK يتثبّت فوق تطبيقك وياخد بياناته.
- الإصلاح: مفتاح جديد في GitHub Secrets. تنبيه: تغيير المفتاح محتاج key rotation (مدعوم من أندرويد 9) وإلا هيطلب مسح وتثبيت. **محتاج قرارك، ومايتنفذش من غير خطة.**

## SEC-03 · P1 · Confirmed · اقتران من غير كود
- [TvLink.kt:317-340](../../app/src/main/java/com/tttt/subtitler/TvLink.kt#L317-L340) `pair`: `tvlink_need_code` الافتراضي "0"، فطلب من غير كود بياخد توكن. ده قرار منتج من v598.
- اللي بيتفتح: /key و/type و/open و/offer و/wifisave ([TvLink.kt:229-258](../../app/src/main/java/com/tttt/subtitler/TvLink.kt#L229-L258)).
- سلسلة P0 (Strong evidence): [TvLink.kt:857-868](../../app/src/main/java/com/tttt/subtitler/TvLink.kt#L857-L868) `offer` بيقبل رابط http لـAPK؛ لو موقّع بالمفتاح المكشوف (SEC-02) والمستخدم داس «نعم»، أندرويد هيقبله.
- الإصلاح: الكود إجباري لأول اقتران بس (الأجهزة المقترنة تفضل). اختبار: `/pair` من غير كود يرجّع 403.

## SEC-04 · P2 · Confirmed · TypeServer
- [TypeServer.kt:20-36](../../app/src/main/java/com/tttt/subtitler/TypeServer.kt#L20-L36) بيتشغّل من [TvHome.kt:280](../../app/src/main/java/com/tttt/subtitler/TvHome.kt#L280). مفيش توكن، وthread لكل اتصال، و`readLine` من غير حد.
- `lastText` بيتكتب ومالقيتش حد بيقراه.
- الإصلاح: وقّف السيرفر وسيب `ip()`/`url()` للي بيستخدمهم.

## SEC-05 · P3
- FileProvider بـ`root-path` (res/xml/fm_paths.xml). مش exported، بس أي URI غلط بيكشف أي ملف.
- `usesCleartextTraffic="true"`، و`MIXED_CONTENT_ALWAYS_ALLOW` في [LinkRefresh.kt:104](../../app/src/main/java/com/tttt/subtitler/LinkRefresh.kt#L104) و[ClipWatch.kt:158](../../app/src/main/java/com/tttt/subtitler/ClipWatch.kt#L158).
