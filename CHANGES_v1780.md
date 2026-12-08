# Joyboy v1780 — شاشة ترجمة موحّدة بمسارين مستقلين (🎧 الصوت / 🖥 الشاشة)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## ✨ جديد
- شاشة واحدة في نص الشاشة (مش شيت): كارت لكل مسار بتشغيل/زرار/إعدادات. الهجين = الاتنين شغالين.
- سطر «الوضع الحالي: …» تحت اسم الفيديو على الشمال.
- مفاتيح وموديل منفصلين للمسار البصري، ومفتاح مالك واحد لكل مسار (engine_id للصوت، hy_v للشاشة).
- لو المفتاح في المسار التاني: «المفتاح محطوط في الوضع التاني، يتمسح من هناك؟» نعم/لأ.
- «مش متنزّلة» + زرار تنزيل في نفس المكان بدايرة نسبة، من غير ما تروح مركز الموديلات.
- ResumeAsk بقى شريط خفيف (الافتراضي كمّل).
- ريموت: tr_pause/tr_resume/tr_cancel بالمسار.

## 🗑 اتحذف
- translateMenu وشيت البدء وpreStartSheet وcancelDialog وtranslatorChooser وofflineEngineAsk وmlkitLangAsk وhardSub dialogs وsameRunAsk وhyStart وconfirmCancelTr، وحوارات البوابة الأربعة (الصوت والشاشة مستقلين).
- visual_engine_id وtr_audio_engine_id وhy_a (بيتهاجروا).

## ⚠️ خد بالك
- كل ده ما اتجرّبش على جهاز. التلفزيون: الدي-باد زي ما هو.

<details><summary>التفاصيل التقنية</summary>

- ملفات جديدة: LaneKeys.kt وTrRing.kt وInPlaceDl.kt. TrState/TrPure/TrProfile/EngineRegistry/EngineCfg/EngGem*/Player/PlugKit/ResumeAsk/VisualMode/Onboarding متعدّلة.
</details>

- CI: أول تشغيل فشل في تنزيل NDK (مشكلة بنية مش كود)؛ اتعاد بنفس الكود.

- CI: تصليح مرجعين (vision().plug) بعد أول بيلد.

- CI: تصليح اختبار العزل (visualShare اتشال: مفاتيح البصري قايمة منفصلة).

- CI: تصليح اختبار syncKeyFields (١١ حقل بعد vkeys/vmodel).
