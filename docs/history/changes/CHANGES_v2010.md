# Joyboy v2010 — مفيش سؤال عن مفتاح في أول تشغيل

## اتغير
- التطبيق مابقاش يسأل عن مفتاح Gemini/Groq أول ما تفتحه. السؤال بقى يظهر بس لما تبدأ ترجمة فعلاً ومحتاج مفتاح.
- ولما يظهر، مكتوب جواه مكان المفتاح (اللينك) مش مستخبي في الخانة.

<details>
<summary>تفاصيل تقنية</summary>

- `Main.kt:1063` — نداء `Onboarding.maybeShow(this)` (شاشة «الإعداد الأول») اتشال.
- `Onboarding.kt:57` — سطر جديد في الشيت: `🔗 <keyHint>` بتاع المحرك الحالي (Gemini: aistudio.google.com · Groq: console.groq.com).
- `EngGemKeyDialog.kt` هو المسار الوحيد الباقي (`Onboarding.ask`) — لما الترجمة تحتاج مفتاح.

</details>
