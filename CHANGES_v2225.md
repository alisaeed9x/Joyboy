# Joyboy v2225 — دمج صوت وصورة يوتيوب حتى لو قفلت التطبيق (فوق v2224)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لو قفلت التطبيق والفيديو لسه بينزل، كان بيفضل ملفين: صورة لوحدها وصوت لوحده → دلوقتي بيتدمجوا في فيديو واحد أول ما الاتنين يخلصوا والتطبيق مفتوح.

## ⚠️ خد بالك
- وهو بينزل لسه هتشوف سطرين، وبعد الدمج بيبقى فيديو واحد.
- ده للتحميلات الجديدة بس. الملفين القدام مش هيتدمجوا لوحدهم.

<details><summary>التفاصيل التقنية</summary>
JoyDl: أزواج joy_av_pairs في SharedPreferences و JoyDl.watch من JoyApp.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2225.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyApp.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/JoyDl.kt
✏️ عدّل:   docs/OPEN.md
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2224-run668` (للرجوع: Actions ← Rollback)
