# Joyboy v2292 — «شكل المشغّل» ومكتبة الخطوط (فوق v2291)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- صفحة «🎨 شكل المشغّل» (من إعدادات المشغّل أو من صفحة شكل الترجمة) بمعاينة وأقسام مقفولة: الأكسنت، اللودنج، خط الترجمة، خلفية الترجمة.
- مكتبة خطوط عربي وإنجليزي: شكل كل خط قبل ما تنزّله، وبحث، وتنزيل. دوسة طويلة على خط منزّل بتمسحه.
- ٨ ألوان أكسنت مختلفة بدل القديمة.
- لون لخلفية الترجمة (مش أسود بس).

## ⚠️ خد بالك
- شاشة التلفزيون ما بتاخدش خطوط المكتبة من الموبايل إلا لو نزّلتها عليها.

<details><summary>التفاصيل التقنية</summary>
AppearanceUi، FontLib، SubStyle.libFonts/bgColor، SubtitleView، Design.accents، assets/fontprev.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2291.md
➕ أضاف:  CHANGES_v2292.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/.ci-stamp
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/AndroidManifest.xml
➕ أضاف:  app/src/main/assets/fontprev/almarai.png
➕ أضاف:  app/src/main/assets/fontprev/amiri.png
➕ أضاف:  app/src/main/assets/fontprev/aref_ruqaa.png
➕ أضاف:  app/src/main/assets/fontprev/cairo.png
➕ أضاف:  app/src/main/assets/fontprev/changa.png
➕ أضاف:  app/src/main/assets/fontprev/el_messiri.png
➕ أضاف:  app/src/main/assets/fontprev/harmattan.png
➕ أضاف:  app/src/main/assets/fontprev/ibm_plex.png
➕ أضاف:  app/src/main/assets/fontprev/jomhuria.png
➕ أضاف:  app/src/main/assets/fontprev/katibeh.png
➕ أضاف:  app/src/main/assets/fontprev/lalezar.png
➕ أضاف:  app/src/main/assets/fontprev/lateef.png
➕ أضاف:  app/src/main/assets/fontprev/lib_alexandria.png
➕ أضاف:  app/src/main/assets/fontprev/lib_baloobhaijaan2.png
➕ أضاف:  app/src/main/assets/fontprev/lib_bebasneue.png
➕ أضاف:  app/src/main/assets/fontprev/lib_blaka.png
➕ أضاف:  app/src/main/assets/fontprev/lib_comicneue.png
➕ أضاف:  app/src/main/assets/fontprev/lib_inter.png
➕ أضاف:  app/src/main/assets/fontprev/lib_kufam.png
➕ أضاف:  app/src/main/assets/fontprev/lib_lemonada.png
➕ أضاف:  app/src/main/assets/fontprev/lib_markazitext.png
➕ أضاف:  app/src/main/assets/fontprev/lib_merriweather.png
➕ أضاف:  app/src/main/assets/fontprev/lib_montserrat.png
➕ أضاف:  app/src/main/assets/fontprev/lib_nunito.png
➕ أضاف:  app/src/main/assets/fontprev/lib_opensans.png
➕ أضاف:  app/src/main/assets/fontprev/lib_oswald.png
➕ أضاف:  app/src/main/assets/fontprev/lib_poppins.png
➕ أضاف:  app/src/main/assets/fontprev/lib_qahiri.png
➕ أضاف:  app/src/main/assets/fontprev/lib_rakkas.png
➕ أضاف:  app/src/main/assets/fontprev/lib_roboto.png
➕ أضاف:  app/src/main/assets/fontprev/lib_rubik.png
➕ أضاف:  app/src/main/assets/fontprev/lib_vazirmatn.png
➕ أضاف:  app/src/main/assets/fontprev/mada.png
➕ أضاف:  app/src/main/assets/fontprev/marhey.png
➕ أضاف:  app/src/main/assets/fontprev/mirza.png
➕ أضاف:  app/src/main/assets/fontprev/noto_kufi.png
➕ أضاف:  app/src/main/assets/fontprev/noto_naskh.png
➕ أضاف:  app/src/main/assets/fontprev/noto_sans_arabic.png
➕ أضاف:  app/src/main/assets/fontprev/readex_pro.png
➕ أضاف:  app/src/main/assets/fontprev/reem_kufi.png
➕ أضاف:  app/src/main/assets/fontprev/scheherazade.png
➕ أضاف:  app/src/main/assets/fontprev/tajawal.png
➕ أضاف:  app/src/main/java/com/tttt/subtitler/AppearanceUi.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/BottomNav.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/FontLib.kt
➕ أضاف:  app/src/main/java/com/tttt/subtitler/HistActivity.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/HistRails.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Main.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/NetLedger.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Settings.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubStyle.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/SubtitleView.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Theme.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/home/ClintHome.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/home/HomepageLayout.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2290-run735` (للرجوع: Actions ← Rollback)
