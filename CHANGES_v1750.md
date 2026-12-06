# v1750 — عزل تهيئة OCR في عملية منفصلة
- OcrProbe.kt (جديد، في kt_manifest): OcrProbeService (Messenger، بدون AIDL) على عملية :ocrprobe + OcrProbe.run بيجرّب nLoad/nFree هناك ويستنى لحد ٤٥ث.
- ToolBox.kt: قبل nLoad في العملية الرئيسية اختبار منفصل (مرة لكل مجموعة ملفات/وضع)؛ فشل أو موت العملية = OCR يتعطّل برسالة واضحة والتطبيق سليم.
- AndroidManifest.xml: خدمة OcrProbeService (exported=false، process=:ocrprobe). JoyApp: تخطّي التهيئة في العملية دي.
- مفيش مكتبات ولا Gradle ولا تغيير onnxruntime. ما اتجرّبش على جهاز.
