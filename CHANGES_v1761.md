# Joyboy v1761 — شاشة «قبل البدء» واحدة + حذف مونشاين + قراءة الهاردسب بـ ML Kit (فوق v1760)

> **ما اتعملش compile على جهاز — اتفحص syntax بس.**

## 🐞 اتصلح
- لفّة الأسئلة مع سينس فويس (تترجم بإيه ← لغة ← تترجم بإيه تاني ← لغة ← ابدأ ← تبدأ من فين): كانت علامتين عامتين («اخترت المترجم» و«اتسألت») بيتصفّروا في أماكن مختلفة، فكل اختيار كان بيرجّع السؤال اللي قبله. دلوقتي الإجابة محمولة في طلب البدء نفسه ومفيش حاجة بتتسأل مرتين.

## ✨ جديد
- شاشة واحدة اسمها «قبل البدء»: فيها «تترجم بإيه؟» + «لغة الكلام» (والموديل لو فيه أكتر من واحد) + «تبدأ من فين؟» + زرار «ابدأ». بتغيّر اللي عايزه (الاختيار بيتعلّم مكانه من غير ما النافذة تتقفل) وتدوس ابدأ والترجمة تبدأ على طول.
- محرك جديد 🔥 «قراءة الهاردسب»: بيقرا الترجمة المحروقة في الفيديو (إنجليزي/ياباني/كوري/صيني) بـ ML Kit Text Recognition على الجهاز من غير نت ولا مفاتيح، وبعدين بيترجمها بنفس مترجمات سينس فويس (جوجل/جيميناي/جروك/ML Kit) من نفس شاشة «قبل البدء». بيقرا شريط الترجمة بس (الجزء السفلي افتراضي) وبيتخطى الفريم اللي ما اتغيّرش عشان يبقى أسرع من OCR القديم. إعداداته: لغة الخط · كل قد إيه ناخد فريم · مكان الترجمة.

## 🗑️ اتشال
- مونشاين بالكامل (EngMoon + مكتبته ai.moonshine) لأنه بطيء، وكاشف اللغة بتاعه (LidDetect) لأنه كان مربوط بيه. الاعتماد دلوقتي على سينس فويس وجروك وجيميناي.

## ⚠️ خد بالك
- قراءة الهاردسب بتشتغل على ملفات الفيديو والروابط المباشرة؛ روابط HLS ويوتيوب بصوت منفصل هتطلع رسالة واضحة إنها مش مدعومة.
- حجم البرنامج هيزيد شوية (مكتبات التعرّف على النص اللاتيني والياباني والكوري والصيني).
- جرّب: سينس فويس ← ترجم ← شاشة واحدة ← ابدأ. وجرّب فيديو بترجمة محروقة بالمحرك الجديد.

<details><summary>التفاصيل التقنية</summary>

- المالك: `Player.startTranslation` (الباب الوحيد) — أضفنا `StartReq.pre` + `answered()`؛ `preStartSheet()` بدل `offboardTranslatorAsk` و`localModelAskIfNeeded` وحوار «تبدأ من فين» (نقاط القرار الأربعة اتحذفت). `offboardJustPicked` فاضل لأبواب الشيت اللي بتتخطى الأسئلة.
- مترجم التفريغ بيتحفظ لكل محرك (`TrRouter.set(id, eng)` لو المحرك ليه اختيار خاص).
- `EngFrameText.kt` جديد (FrameTextPlug/FrameTextEngine على SimpleEngine) + `AudioSource.mediaLoc()` (AudioCore/AudioIO) + هوكس في SimpleEngine: `audioTools()` و`stopping()`.
- مسح: `EngMoon.kt` `LidDetect.kt` وسطرهم من kt_manifest، `Core.kt` (LidDetect.attach)، `EngineList.kt`، سطر ai.moonshine من build.gradle.kts.
- build.gradle.kts: text-recognition (+japanese/korean/chinese) 16.0.1.
- check_feature_wiring.sh: قائمة محركات التفريغ بقت EngFrameText + EngSenseVoice.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v1761.md
✏️ عدّل:   DECISIONS.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/build.gradle.kts
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioCore.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/AudioIO.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Core.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngFrameText.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/EngMoon.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
🗑️ حذف:   app/src/main/java/com/tttt/subtitler/LidDetect.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SimpleEngine.kt
✏️ عدّل:   dev-tests/check_feature_wiring.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v1760-run409` (للرجوع: Actions ← Rollback)
