# Joyboy v2377 — ميني بلاير التلفزيون وخروجه من الموسيقى (فوق v2376)

> **ما اتجرّبش على جهاز.**

## 🐞 اتصلح
- الرجوع (Back) من مشغّل الموسيقى على التلفزيون كان بيرميك على صفحة بحث يوتيوب، والأغنية بتفضل شغالة من غير أي زرار توقفها → دلوقتي Back بيسألك: تخرج والموسيقى شغالة، ولا توقفها وتخرج، ولا ترجع. ولما تخرج بتبقى على الصفحة الرئيسية للتلفزيون والأغنية شغالة.
- التركيز بالريموت في مشغّل الموسيقى كان واقف على زرار واحد → دلوقتي بيتحرك يمين وشمال بين كل أزرار التشغيل، وحلقة التركيز بتبان على كل زرار، وأول ما المشغّل يفتح التركيز بيبقى على زرار التشغيل.
- الموبايل لما كان يفصل، التلفزيون كان بيسكت → دلوقتي بيقول «الاتصال فصل» و«الاتصال رجع».

- لما قايمة الموبايل طويلة (أكتر من ١٠٠ أغنية) التلفزيون كان ممكن يروح لأغنية غلط → بيروح للأغنية الشغالة.
- تكرار أغنية واحدة على التلفزيون كان بيحمّلها من الأول كل لفة → نسختها بتفضل.

## ✨ جديد
- الغلاف المحفوظ على الموبايل بيتبعت للتلفزيون مع قايمة الأغاني.
- دوسة OK على خانة البحث في التلفزيون بتطلّع الكيبورد.
- **ميني بلاير فوق شاشة التلفزيون الرئيسية**: بيظهر لما تكون فيه أغنية شغالة (من التلفزيون أو من الموبايل)، وفيه: السابق · تشغيل/إيقاف · التالي · وقف نهائي · دايرة الصوت · دايرة الفيديو · تكبير للمشغّل الكامل. كله بيتحكم بالريموت، ومكانه تحت — مش مكان قايمة الـ⋯ — وبياخد مساحة تحته عشان ما يغطّيش آخر صف.

## 🗑️ اتشال
- الكلمات خرجت من مشغّل الموسيقى على التلفزيون بالكامل: مفيش لوحة كلمات، ولا وضع «غلاف وكلمات»/«كلمات كبيرة»/«غلاف بس»، ولا زرار كلمات، ولا أي بند كلمات في قايمة الـ⋯، ولا عرض «جيب الكلمات بجيميناي» لما مفيش كلمات. التلفزيون بقى: الغلاف + اسم الأغنية + شريط التقدّم + أزرار التشغيل. الكلمات فضلت على الموبايل زي ما هي.

- **مزامنة الموبايل ← التلفزيون أسرع**: لما تغيّر الأغنية من الموبايل، التلفزيون بيروح لنفس الأغنية على طول بدل ما يفضل على اللي قبلها.
- **كاش الأغنية على التلفزيون**: الأغنية بتتحمّل كاملة على التلفزيون قبل ما تتشغّل، وأول ما تخلص بيتشال الكاش بتاعها.

## ⚠️ خد بالك
- اللي محتاج تجربة على التلفزيون: مكان الكارت على الشاشة، تنقّل الريموت بين أزراره وبين صفوف اللانشر، وسؤال الخروج.
- دايرة الفيديو بتفتح الفيديو الشغّال على التلفزيون لو موجود، وغير كده بتفتح صفحة الفيديوهات (مفيش طريقة ترجّع مشغّل فيديو اتقفل).

<details><summary>التفاصيل التقنية</summary>
- TvMiniPlay.kt (جديد): كارت عايم في جذر TvActivity فوق السكِن، مصدره MusicEngine، أزراره بحلقة TvFocus.selfRing وترتيب nextFocus ثابت، وبيقيس ارتفاعه ويبعت المساحة لـ content.setPadding عن طريق applyMiniPad.
- TvHome.kt: TvMiniPlay.attach/detach + applyMiniPad + miniVideo (PlayerHub.hasLive/curUri → playFile، وإلا showVideosPage).
- Main.kt: tvMusicAsk/tvMusicLeave/tvMusicHome (تلفزيون بس)، onFullToggle بيعلّم مسار التلفزيون، onFullClosed ما بيوقفش الأغنية على التلفزيون، onStop ما بيوقفش الأغنية على التلفزيون.
- MusicUi.kt: tvFocusGraph() (focusable + nextFocusLeft/Right/Down + selfRing + seekBar مش focusable) + أول تركيز على bPlay.
- TvLink.kt: phoneLost + كلام «الاتصال فصل/رجع» في الـwatcher وفي الاتصال.
- app/kt_manifest.txt: تسجيل TvMiniPlay.kt.
- MediaOps.kt: القايمة اللي بتتبعت للتلفزيون بقت معاها رقم الأغنية الشغالة (i).
- TvLink.kt + MusicService.kt: TvAudio.adoptAt (التلفزيون يروح لنفس الأغنية)، MusicEngine.ctx()، TvPrefetch.drop + نداءها في onEnded.
- MusicUi.kt (v2378): التلفزيون ما بيضيفش lyrPanel/topTv/lyrBtn ولا زرار وضع العرض، وما بينداش loadLyrics ولا noKeysDialog ولا lyricsTick/lyricsPoll، وقايمة ⋯ من غير مجموعة الكلمات.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
✏️ عدّل:   AI_GUIDE.md
➕ أضاف:  CHANGES_v2377.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/MainBackup.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MediaOps.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MusicUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayerQuiz.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvHome.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvHomeStorage.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/TvMiniPlay.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VideoScan.kt
✏️ عدّل:   dev-tests/check_player_hub.sh
➕ أضاف:  docs/FEATURES.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2376-run788` (للرجوع: Actions ← Rollback)
