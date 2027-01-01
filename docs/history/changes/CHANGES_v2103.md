# Joyboy v2103 — تفريغ عربي بلهجات على الجهاز (Drone مصري + Whisper-small لهجات) كإضافات بتتنزّل (فوق v2102)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- محرك جديد في قايمة المحركات اسمه «تفريغ عربي (لهجات)»: بيفرّغ الكلام العربي على الجهاز من غير نت ولا مفاتيح.
- بيشتغل بموديلين اختياريين بتختار بينهم من إعدادات المحرك:
  - **Drone** — مصري وسريع (الافتراضي). بيطلّع النص من غير علامات ترقيم.
  - **Whisper-small لهجات** — بيغطي 13 لهجة عربية، أبطأ وأتقل.
- حجم البرنامج نفسه ماتغيّرش: الموديلات والمكتبات بتتنزّل من «المزيد ← مركز الموديلات» (قسم «🇪🇬 تفريغ عربي (لهجات)») زي باقي الإضافات، وكاشف الصمت (٣ ميجا) بيتنزّل لوحده. لو دوست تفريغ والموديل مش منزّل بتظهرلك نافذة التنزيل.
- الترجمة بعد التفريغ بتعدّي على «مترجم التفريغ» المعلن زي سينس فويس.

## ⚠️ خد بالك
- لسه ماتجرّبش على موبايلك: السرعة والرام الفعلية مجهولة. جرّب Drone الأول على فيديو مصري واضح.
- ملفات Drone ترخيصها CC-BY-4.0 (لازم نسب لصاحبها Drone Academy وNVIDIA) — النسب مكتوب في بطاقة الموديل في المركز، وشاشة «عن التطبيق» لسه ماتحدّثتش.
- المكتبات هنا نسخة منفصلة (حوالي 27 ميجا) عن مكتبات سينس فويس، يعني لو نزّلت الاتنين هيتحمّلوا مرتين.
- القراءة بتفترض نسخة sherpa-onnx v2.0.3 الموجودة في plugins-v1.

<details><summary>التفاصيل التقنية</summary>
EngArasr.kt (ArasrPlug + ArasrEngine + ArLib JNI) · svbridge.cpp: ArLib_nLoad جديدة (kind 1 = nemo_transducer، kind 2 = whisper) وباقي دوال ArLib بتنادي دوال SvLib · EngineList.kt: تسجيل ArasrPlug · app/kt_manifest.txt: EngArasr.kt.
مفاتيح الإعداد: e.arasr.model (0 = Drone، 1 = Whisper). معرّفات المركز: arasr-libs · arasr-drone · arasr-whisper · arasr-vad.
فحوصات اتشغّلت: check_engine_boundaries ✔ · check_manifest ✔ · check_panic_traces ✔ (مفيش أثر جديد) · check_deleted_features ✔. check_decision_owners بيفشل على joy_acc_d/joy_acc_l (مش من التعديل ده).
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2103.md
✏️ عدّل:   STATUS.txt
✏️ عدّل:   app/kt_manifest.txt
✏️ عدّل:   app/src/main/cpp/svbridge.cpp
➕ أضاف:  app/src/main/java/com/tttt/subtitler/EngArasr.kt
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/EngineList.kt
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2102-run544` (للرجوع: Actions ← Rollback)
