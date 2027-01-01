# v16.84
- محرك جديد 🐬 دولفن (EngDolphin.kt): تفريغ على الجهاز للعربي ولغات الشرق. موديلين (base 104MB / small 250MB ⭐) ملفين منفردين من HuggingFace (ترخيص Apache-2.0 على الكارت) + مكتبات sherpa نسخة لوحدها (~27MB، مكررة عن سينس عشان الفصل).
- الجسر: svbridge.cpp بقى يقبل علامة «@dolphin» ويضبط dolphin.model بدل sense_voice (نفس التقطيع بالـVAD).
- حقل stage (runtime/vad/denoise/sep/diar/lid/asr/punct/ocr/tts) في Entry ومتملي للموجود. LID بقى tool=audio.
- ما اتجرّبش على جهاز، ومش متأكد إن مكتبات plugins-v1 الحالية فيها دعم Dolphin.
