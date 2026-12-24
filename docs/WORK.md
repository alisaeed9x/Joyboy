# الشغل الحالي
الحالة: شغال

## المطلوب
«نضيف كايرو TTS وكاميتون، بس نضيف كايرو TTS الأول، منضيفش كاميتون هنا بقى، نضيف كايرو TTS.»

## الخطة (علّم اللي خلص)
- [x] سكريبت تحويل ONNX: tools/cairo_tts_to_onnx_colab.py (ما اتجرّبش)
- [ ] علي يشغّله على Colab ويبعت cairo_onnx.zip (الأوزان على Hugging Face ومش متاحة من جوه الجلسة)
- [ ] التأكد إن sherpa-onnx (Pocket) يقبل tokenizer الحروف
- [ ] محرك CairoTts في DubEngines + تنزيل الموديل + الأصوات + تجهيز النص المصري

## لقيت / قررت
- Cairo-TTS = Pocket TTS متدرّب (6 طبقات)، 20 صوت، tokenizer حروف. الكود: cairo-tts على PyPI (text/frontend.py للأرقام والتشكيل).

## الخطوة الجاية
مستني ملف ONNX من علي.
