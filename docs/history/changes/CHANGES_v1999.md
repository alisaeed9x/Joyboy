# Joyboy v1999 — تصليح بناء: السكلتون كان بيشاور على متغيّر مش موجود

## ملاحظات
- مفيش تغيير في السلوك — تصليح خطأ بناء في نسخة 1993 بس.

<details>
<summary>تفاصيل تقنية</summary>

- `LibraryUi.kt:382-388` — `skelShow()` كان بيستخدم `body` وهو `val` محلي جوه دالة البناء (سطر 635) مش حقل في الكلاس → `Unresolved reference 'body'` وفشل `:app:compileDebugKotlin`.
- الحل: حقل `bodyHost: FrameLayout?` بيتظبط عند إنشاء `body` (سطر 635)، و`skelShow()` بيستخدمه.

</details>
