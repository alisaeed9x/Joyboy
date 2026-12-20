# Joyboy v2125 — هَب المشغّلات: باب واحد للتحكم في أي مشغّل (فوق v2124)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- كل حاجة بتتحكم في الفيديو من برّه (ريموت الموبايل، التلفزيون، الطوارئ الأحمر، حارس الداتا، إشعار التشغيل، الـBrain) بقت بتكلّم «هَب المشغّلات» بدل ما تكلّم المشغّل الأساسي لوحده.
- ده بيجهّز الأرض لإضافة مشغّل تاني: أي مشغّل جديد هيفضل يشتغل معاه الريموت والطوارئ والإشعار من غير ما نغيّر في الأماكن دي.

## ⚠️ خد بالك
- مفيش أي تغيير في شكل أو سلوك المشغّل دلوقتي.
- جرّب بعد التحديث: ريموت الموبايل (تشغيل/إيقاف/تقديم)، زرار الطوارئ 🚨 وهو شغّال فيديو، تحذير الداتا، أزرار إشعار التشغيل، وفتح فيديو على التلفزيون والتحكم فيه من الموبايل.

<details><summary>التفاصيل التقنية</summary>

المالك الجديد لقرار «مين المشغّل الشغّال وإزاي نكلّمه»: `PlayerHub` (في `PlayerHub.kt`) + العقد `PlayerControl`. كل مشغّل بيعلنه في `PlayerPlug.control`؛ المشغّل الأساسي: `ClassicPlayerControl` في `PlyClassicPlug.kt` (بينده نفس دوال `PlayerActivity` الـstatic من غير تغيير).
اتبدّلت 24 نقطة نداء static (`panicClose` · `brain` · `brainFrame` · `hasLive` · `remote*` · `takeRemoteNote` · `takePm` · `pauseForGuard` · `resumeForGuard` · `curUri`) في JoyApp · BrainRpc · TvLink · MobileDataGuard · Xfer · TvInput · LinkSession · CoSurf، و`is PlayerActivity` في TvModeFab/TvInput، و`finishIfLocal` في TvDirect، وتتبّع الفتح في VisualMode.
`PlayerRemote.act` (KeepAliveService) بقى `WeakReference<Activity>` والأوامر بتروح `PlayerHub.sendCmd/isRemoteMode`. `TvFreeze.watch(activity, playerProvider)` بدل نوع `PlayerActivity`.
بوابة جديدة `dev-tests/check_player_hub.sh` (متنادية من `check_feature_wiring.sh`): ممنوع ذكر `PlayerActivity` في الكود برّه `Player.kt` و`PlyClassicPlug.kt`. الملف الجديد اتضاف في `app/kt_manifest.txt`.
لسه من المرحلة 2: مفيش — الـ20 static كلها اتغطّت. فاضل لـ`PlayerYtActivity` (نسخة صفحة يوتيوب) إنها بتورّث `PlayerActivity` فبتتعامل كمشغّل أساسي.
ملحوظة: بوابة المالك الواحد بتشتكي من مفتاحين قدام (`joy_acc_d` · `joy_acc_l`) — موجودين قبل النسخة دي ومش من التعديل ده.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2125.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BrainRpc.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/CoSurf.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/KeepAliveService.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/LinkSession.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/MobileDataGuard.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/PlayerHub.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlayerPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlyClassicPlug.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvDirect.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvFreeze.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvInput.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvLink.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/TvModeFab.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/VisualMode.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Xfer.kt
✏️ عدّل:   dev-tests/check_feature_wiring.sh
➕ أضاف:  dev-tests/check_player_hub.sh
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2124-run567` (للرجوع: Actions ← Rollback)
