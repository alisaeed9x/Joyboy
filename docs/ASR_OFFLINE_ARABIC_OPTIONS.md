# تفريغ الصوت أوفلاين للعربي بلهجات — الخيارات والروابط (تحديث 2026-12-19)

> **الغرض:** ملف تسليم لأي جلسة/شخص تاني هيكمّل الشغل. الأرقام كلها من صفحات الموديلات نفسها (أغلبها منشور من أصحابها)، **ولسه ماجرّبنا ولا موديل على موبايل**.

## المطلوب (من علي)
- تفريغ **أوفلاين**، **سريع**، بيفهم العربي **بلهجاته** (مش بس الفصحى).
- مش Whisper: بطيء جدًا ومش بيفهم عربي كويس عنده.
- سينس فويس مش بيدعم العربي أصلًا (لغاته: صيني/إنجليزي/ياباني/كوري/كانتونيز).
- «تعرّف النظام» (SysAsr) بيرفض العربي على موبايله برسالة «اللغة مش مدعومة»: خدمة جوجل عنده مفيهاش `ar-EG` لا منزّل ولا قابل للتنزيل ولا أونلاين. ده من جهاز المستخدم مش من الكود.

## وضع التطبيق الحالي (مهم قبل أي تنفيذ)
- المحركات بتتسجّل في `EngineList.kt`، ونموذج محرك أوفلاين جاهز هو `EngSenseVoice.kt` (SensePlug).
- مكتبات **sherpa-onnx + onnxruntime** مش جوه الـAPK: بتتنزّل من مركز الموديلات من Release اسمه **`plugins-v1`** في ريبو Joyboy (`libsherpa-onnx-c-api.<abi>.so` و`libonnxruntime.<abi>.so`، آخر رفع 2026-12-02، arm64-v8a وarmeabi-v7a). نسخة sherpa اللي اتبنت منها **مش مسجّلة** — اتأكد منها الأول.
- الجسر الأصلي `app/src/main/cpp/svbridge.cpp` بيبني إعداد **SenseVoice فقط** (مفيش transducer/nemo/omnilingual فيه). أي موديل جديد يحتاج توسيع الجسر.
- الهيدر `app/src/main/cpp/sherpa-c-api.h` فيه إعدادات: Transducer، NemoCtc، Omnilingual، Moonshine، Whisper، Dolphin، FireRed. **مفيهوش Qwen3-ASR ولا FunASR-Nano** → Qwen3 يحتاج تحديث الهيدر والمكتبة.
- قواعد المشروع: `AI_GUIDE.md` (patch-vNNNN.zip، `kt_manifest.txt` لأي `.kt` جديد، CHANGES بالعربي، بوابة فصل المحركات: ملف `Eng*.kt` مايذكرش محرك تاني)، و`docs/PANIC_RULES.md` لأي حاجة بتسجّل أثر فيديو.
- آخر نسخة sherpa-onnx منشورة: **v2.0.3** (22 نوفمبر 2026): https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.3

## الخيارات (من الأنسب لطلبنا)

### 1) Drone Transcripter 4 Mini — مصري، جاهز لـsherpa ⭐ (ابدأ بيه)
- https://huggingface.co/AbdelrhmanX2/drone-transcripter-4-mini
- FastConformer hybrid RNNT/CTC، **115M** بارامتر، متدرّب على ~967 ساعة مصري (محاضرات وتسجيلات وكلام يومي) من NVIDIA Arabic FastConformer.
- ملفات int8 جاهزة: `onnx/encoder.int8.onnx` و`decoder.int8.onnx` و`joiner.int8.onnx` + `tokens.txt` (RNNT، `model_type=nemo_transducer`)، ومعاهم `ctc-model.int8.onnx` (أضعف بنقط قليلة، نفس السرعة).
- WER (منشورة من صاحبه): 13.84 محاضرات مصرية · 23.39 MGB-3 مصري (الأصلي 30.25) · 43.97 Casablanca (كلام عادي) · 34.53 خلط عربي/إنجليزي.
- السرعة المنشورة: ~30× realtime على CPU بـ8 خيوط (جهاز مكتب، **مش موبايل**).
- عيوب: ضعيف في الكلام العفوي والتسجيلات الواطية والخلط؛ من غير ترقيم؛ الأرقام غالبًا حروف.
- الترخيص: CC-BY-4.0 (لازم نسب ونرجّع لصفحته).

### 2) Omnilingual ASR CTC 300M — متعدد اللغات واللهجات
- أحدث نسخة (v2): https://huggingface.co/csukuangfj2/sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-v2-2026-02-05
- نسخة int8 الرسمية في Releases (2025-11-12): https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-omnilingual-asr-1600-languages-300M-ctc-int8-2025-11-12.tar.bz2
- الوثائق: https://k2-fsa.github.io/sherpa/onnx/omnilingual-asr/models.html
- حزمة عربي جاهزة ومقيسة (تطبيق Transly): https://github.com/saeedtechshop/transly-speech-packs — ملف int8 ~365MB، **WER 19.9% / CER 7.6% على FLEURS ar_eg** (كلام مقروء مش عفوي). الترخيص Apache-2.0.
- مدعوم في الهيدر الحالي (Omnilingual).

### 3) Qwen3-ASR 0.6B — يدعم العربي، لكن الأصلي ضعيف في المصري
- حزمة sherpa الرسمية (2026-03-25): https://huggingface.co/csukuangfj2/sherpa-onnx-qwen3-asr-0.6B-int8-2026-03-25 (~987MB)
- أحدث إعادة تكميم (2026-12-11): https://huggingface.co/mccma/sherpa-onnx-qwen3-asr-0.6B-q8-2026-12-11
- السرعة المنشورة على موبايل Dimensity 9300: RTF ≈ 0.30؛ رام الذروة ≈ 2GB (تقارير مستخدمين على GitHub issue k2-fsa/sherpa-onnx#3865).
- الأصلي (1.7B) على اختبار مصري: ~41.5% WER. نسخ معدّلة للهجات (بصيغة HF مش ONNX → محتاجة تحويل لتخطيط sherpa):
  - https://huggingface.co/oddadmix/qwen3-asr-0.6b-arabic-dialectal (متعدد اللهجات بما فيها المصري)
  - https://huggingface.co/Eman-Fouda/qwen3-asr-round1-checkpoints (سعودي ومصري)
  - https://huggingface.co/mohammedaly22/QwenCleo-ASR (1.7B، مصري + خلط إنجليزي — تقيل على موبايل)
- لازم تحديث الهيدر والمكتبة (مش مدعوم في الهيدر الحالي).

### 4) Moonshine عربي — الأسرع والأصغر، لكن فصحى أكتر
- نسخة sherpa (2026-02-27): https://k2-fsa.github.io/sherpa/onnx/moonshine/models-v2.html (الملف: https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-moonshine-base-ar-quantized-2026-02-27.tar.bz2)
- الصفحة الأصلية (tiny): https://huggingface.co/UsefulSensors/moonshine-tiny-ar — قائمة النماذج الحالية: https://github.com/moonshine-ai/moonshine/blob/main/docs/models/available-models.md (فيها Arabic Tiny Streaming 34M بـ15.5% وترخيص MIT؛ الـBase القديم 5.63% ومعلّم Deprecated).
- WER على FLEURS (فصحى مقروءة): base ≈ 24.5%، tiny ≈ 27%. على اللهجات المتوقع أسوأ (**ماتقاسش**).
- مدعوم في الهيدر الحالي (Moonshine).

### 5) Nawah-Parakeet-60M — صغير ودقيق على لهجات متعددة، بس مش جاهز لـsherpa
- https://huggingface.co/oddadmix/Nawah-Parakeet-60M
- 62.7M بارامتر، متوسط WER 31.34 على ست مجموعات لهجات (الترتيب 8 من 38، قدّام كل نسخ Whisper وQwen3-ASR-1.7B) على Open Universal Arabic ASR Leaderboard.
- الملف `.pt` (241MB) بصيغة PyTorch مخصّصة (مش NeMo ولا ONNX) → محتاج تحويل ومش متأكدين إنه ينفع مع sherpa.
- **الترخيص مش ظاهر في الصفحة اللي قريناها — اتأكد قبل أي استخدام.** مدرّب 20 ثانية كحد أقصى للمقطع.

### 6) EgypTalk-ASR-v2 (CTC int8) — مصري، جاهز لـsherpa
- https://github.com/Mmohamedtarek/Ishara/releases/tag/model-egyptalk-asr-v2-ctc-int8-r1
- ملف واحد ~131MB، `OfflineNemoEncDecCtcModelConfig` على sherpa-onnx 2.0.3، CC BY 4.0، متعدّل من NVIDIA FastConformer.
- **ماشفناش أرقام دقة** له — لازم نقيسه بنفسنا.

### 7) NVIDIA FastConformer Arabic (الأساس) — فصحى
- https://huggingface.co/nvidia/stt_ar_fastconformer_hybrid_large_pcd_v1.0 (~115M، CC BY 4.0)
- تصدير int8 جاهز لـsherpa بحجم ~174MB: https://huggingface.co/odinjason/ar-fastconformer-int8 (اتجرّب على 4 جمل بصوت اصطناعي بس).
- فصحى أساسًا؛ المصري يحتاج واحد من الخيارات 1 أو 6.

## مش مناسب
- **SenseVoice:** مفيش عربي.
- **Whisper:** بطيء ومش دقيق على اللهجات عند علي.
- **تعرّف النظام (SysAsr):** حسب جهاز المستخدم؛ العربي مش متاح عنده.

## مقارنة سريعة (الأرقام من مجموعات اختبار مختلفة — **مش قابلة للمقارنة مباشرة**)
| الموديل | الحجم التقريبي | لهجة؟ | جاهز لـsherpa؟ | في الهيدر الحالي؟ |
|---|---|---|---|---|
| Drone Transcripter 4 Mini | 115M | مصري | ✅ | ✅ (transducer) |
| EgypTalk-ASR-v2 CTC | ~131MB | مصري | ✅ | ✅ (NemoCtc) |
| Omnilingual 300M | ~365MB | متعدد | ✅ | ✅ |
| Qwen3-ASR 0.6B | ~1GB | متعدد (يحتاج ضبط) | ✅ | ❌ |
| Moonshine ar | 27–62M | فصحى | ✅ | ✅ |
| Nawah-Parakeet-60M | 62.7M | متعدد | ❌ | — |

## الخطة المقترحة
1. تأكيد نسخة sherpa في `plugins-v1` (وتحديثها لـv2.0.3 لو لازم).
2. توسيع `svbridge.cpp` لدعم **nemo_transducer** (و`nemo_ctc`) وإضافة محرك تجريبي واحد يدخل `EngineList` ويتنزّل من مركز الموديلات.
3. أول محرك: **Drone Transcripter 4 Mini**. بعده نقارن بـ**Omnilingual** و**EgypTalk** على نفس الفيديوهات (قياس السرعة والرام على موبايل علي، والدقة بالنظر).
4. لو ماكفاش: Qwen3-ASR مضبوط للمصري (يحتاج تحويل + تحديث المكتبة).
5. بديل بدون تحميل موديل: تفريغ مرة أونلاين (جيميناي) وحفظ النتيجة، أو أخد ترجمة الفيديو الجاهزة لو موجودة.

## أسئلة مفتوحة
- نسخة sherpa المبنية في `plugins-v1`؟ وهل بتدعم `nemo_transducer`؟
- موبايل علي: معالج/رام؟ (Omnilingual وQwen3 محتاجين رام أعلى).
- السرعة المقبولة (مثلًا ساعة فيديو في كام دقيقة)؟
- الترخيص: كل الخيارات اللي فوق CC-BY أو Apache/MIT ما عدا Nawah (غير مؤكّد) → لازم شاشة نسب في «عن التطبيق».

## مراجع
- لوحة ترتيب: https://huggingface.co/spaces/elmresearchcenter/open_universal_arabic_asr_leaderboard (الورقة: arXiv 2412.13788)
- دليل عام: https://github.com/h9-tec/Arabic-Speech-Handbook
- أحدث موديلات sherpa: https://k2-fsa.github.io/sherpa/onnx/pretrained_models/index.html
