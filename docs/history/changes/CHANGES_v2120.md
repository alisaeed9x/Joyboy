# Joyboy v2120 — المحتوى المحمي: كشف من الصورة (فوق v2119)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- **🖼 كشف المحتوى المخالف من الصورة:** موديل صغير (حوالي 6 ميجا) بيفحص ثامبنيل الفيديو على الجهاز نفسه من غير نت. بتنزّله بإيدك من مركز الموديلات ← «🔒 الحماية» ← «موديل كشف الصور».
- بيفحص الفيديوهات المحلية في المكتبة والمشاهدات المحلية في آخر المشاهدات، في الخلفية وبأقل أولوية. أي فيديو يتحكم عليه مخالف بيتعامل زي المحمي بالاسم (يتخبّى، ولو النقل مسموح بيتنقل للفولدر الآمن).
- الإشارات التلاتة (الاسم · الدومين · الصورة) أي واحدة تكفي. «🔒 احميه» و«✅ مش محمي» لسه أقوى من الكشف التلقائي.
- إعداد جديد «🖼 كشف المحتوى المخالف من الصورة» (افتراضي شغّال، ومابيعمل حاجة قبل ما تنزّل الموديل).

## ⚠️ خد بالك
- الكشف بالصورة مش مضمون: العتبة دقيقة عشان الإيجابيات الكاذبة تقل، فممكن حاجة تفلت. اللي يفلت تحميه بإيدك.
- بيتفحص لقطة واحدة (الثامبنيل) لكل فيديو. الفحص بياخد ثواني قليلة لكل فيديو في الخلفية، فمكتبة كبيرة محتاجة كام مرة فتح عشان تتغطى كلها (150 فيديو في المرة).
- فيديوهات الويب في آخر المشاهدات مابتتفحصش بالصورة (الاسم والدومين بس).
- لسه ما اتعملش: البلور بدل الإخفاء وطلب الرقم عند الضغط على المحمي من الشاشات.

<details><summary>التفاصيل التقنية</summary>

- قرار الـruntime: LiteRT/TFLite ما اتنفّذش (Maven مش واصل من بيئة العمل، والكلاسات محتاجة dependency جديدة في الـbuild). بدله `NsfwNet.kt`: مشغّل كوتلن نقي لموديل GantMan MobileNetV2 140 (MIT) بصيغة JNSF (أوزان int8 لكل قناة، حوالي 6.27 ميجا، SHA-256 جوه `ProtImage.kt`). الملف في `native-libs/nsfw-gantman-1.jnsf` وبيتنزّل من raw GitHub عن طريق `ModelDl` (إدخال `prot-img` في قسم «🔒 الحماية»). أداة التحويل: `tools/nsfw_export.py`.
- اتقارن بـLiteRT الأصلي على 9 صور: نفس الفئة، أقصى فرق في الاحتمالات 0.07. السرعة على سيرفر حوالي 0.4 ثانية للصورة (الموبايل ما اتقاسش).
- `ProtImage.kt`: `kick(ctx, local)` من `VideoScan.scan` ← خيط خلفي `prot-img` بأقل أولوية، حد أقصى 150 عنصر في الدورة، `Thumbs.frame` للمحلي و`MediaMetadataRetriever` لـ`Recent.uri` المحلي. الحكم هاشات SHA-256 في SharedPreferences `prot_img` (1 مخالف · 0 سليم · 2 ما اتقرأتش لقطته). العتبة `(hentai+porn) ≥ prot_img_a (0.75)` أو `sexy ≥ prot_img_b (0.90)`.
- `Protected.check` ← `ProtImage.hit(id, uri, url)` بعد القرار اليدوي والكشف بالاسم/الدومين؛ `checkLocal` ← `ProtImage.hit(videoId)`. `Protected.hk` بقت public. `Core.kt`: `ProtImage.attach`. `Settings.kt`: `prot_img`. `kt_manifest.txt`: الملفين الجداد.
- الأحمر (docs/PANIC_RULES.md): `prot_img` متسجّل NOT_VIDEO (هاشات + رقم بس) في `panic_registry.txt`.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2120.md
✏️ عدّل:   JOYBOY_PROTECTED_CONTENT_PLAN.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/NsfwNet.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/ProtImage.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Protected.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VideoScan.kt
✏️ عدّل:   dev-tests/panic_registry.txt
➕ أضاف:  native-libs/nsfw-gantman-1.jnsf
➕ أضاف:  tools/nsfw_export.py
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2119-run561` (للرجوع: Actions ← Rollback)
