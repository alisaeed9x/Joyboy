# Joyboy v2127 — الجمل الحالية في كلاس مستقل عن شاشة المشغّل (فوق v2126)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- قايمة الجمل والجملة الظاهرة دلوقتي بتتحفظ في مكان مستقل عن شاشة المشغّل، عشان نقدر بعدين نسلّمها لمشغّل تاني من غير ما الترجمة تضيع.

## ⚠️ خد بالك
- مفيش أي تغيير ظاهر. جرّب: ترجمة صوتية، الجمل بتظهر في وقتها، البحث والتنقل بين الجمل، والوضع البصري.

<details><summary>التفاصيل التقنية</summary>

كلاس جديد `SentenceState` (في `PlaySession.kt`): `list` · `starts/ends` · `spMap/spStarts/spEnds` · `sdMap/sdStarts/sdEnds` · `curIdx` · `curKey` · `lastRefresh`. في `Player.kt` بقت خصائص بـget/set بتقرا وتكتب في `ss` (أول عضو في الكلاس) من غير ما أي نداء تاني يتغيّر. مفيش مالك قرار اتغيّر؛ ده نقل حالة بس.
لسه من 3: المحرك (`engine`) و`Host` نفسه، (ج) lanes وبوابة البدء، (د) آخر المشاهدات والأرشيف.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2127.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/PlaySession.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/Player.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2126-run569` (للرجوع: Actions ← Rollback)
