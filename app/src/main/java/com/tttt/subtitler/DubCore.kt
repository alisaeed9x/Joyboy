package com.tttt.subtitler

import java.io.File

/**
 * (v2155) عقد الدبلجة المشترك: نموذج البيانات الثابت + واجهات الـPlugin.
 * خطة JOYBOY_DUBBING_PIPELINE_PLAN v1.1 — القسم ١٠ (عقود البيانات) والقسم ١ (كل مرحلة Plugin مستقل).
 * القاعدة: ولا اسم مزوّد في النموذج — المزوّد بيظهر في DubAsset.providerId بس (للتشخيص).
 */

/** حالة المقطع في الخط */
enum class DubSegStatus { PENDING, TRANSLATING, TRANSLATED, TASHKEEL, READY, FAILED, SKIPPED }

/** مراحل الخط — للعرض في الحالة واللوج */
enum class DubStage(val label: String) {
    TRANSLATE("🌐 ترجمة"),
    TASHKEEL("✍ تشكيل"),
    TTS("🔊 توليد الصوت"),
    SEPARATE("🎚 فصل الصوت"),
    PLAY("▶ مزامنة")
}

/**
 * مقطع دبلجة موحّد. كل مزوّد بياخد ويرجّع النوع ده — مفيش نوع خاص بأي مزوّد.
 * translatedText/diacritizedText الاتنين بيتحفظوا مع بعض (القسم ٣.٣: نقدر نقارن ونصحّح).
 */
class DubSeg(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val sourceText: String,
    var translatedText: String? = null,
    var diacritizedText: String? = null,
    var speakerId: String? = null,
    var overlapGroup: String? = null,
    var generatedAudioId: String? = null,
    var status: DubSegStatus = DubSegStatus.PENDING,
    var error: String = "",
    /** مدة الصوت الفعلي اللي اتقاس بعد التوليد (مش تقدير بالحروف) */
    var audioDurMs: Long = 0L,
    /** سرعة التوليد اللي استخدمناها عشان الجملة تدخل في نافذتها */
    var playbackRate: Float = 1f,
    var gain: Float = 1f,
    var emotion: String = "",
    /** تسريع وقت التشغيل (للأصوات السحابية بدل إعادة طلب التوليد) */
    var playSpeed: Float = 1f,
    var playPitch: Float = 1f,
    /** (v2193) سرعة التشغيل الفعلية عشان الجملة تخلص قبل ميعاد اللي بعدها */
    var fitSpeed: Float = 1f
) {
    val windowMs: Long get() = (endMs - startMs).coerceAtLeast(250L)
    val spoken: String get() = (diacritizedText ?: translatedText ?: "").trim()
}

/**
 * ملف صوتي مولّد لمقطع. sampleRate بالهرتز (Tiny-Voca = 24000) ومدة حقيقية بالمللي.
 */
class DubAsset(
    val segmentId: String,
    val localPath: String,
    val durationMs: Long,
    val sampleRate: Int,
    val speakerId: String?,
    val providerId: String,
    val modelId: String?
)

/**
 * تعريف الشخصية — القسم ٤. الصوت بيتختار مرة واحدة ويثبت طول الفيديو وفي كل إعادة توليد.
 * voiceIndex هو القرار الملزم لمحرك Tiny-Voca (0–7)، وvoiceId اسم الصوت المقروء.
 */
class DubSpeaker(
    val id: String,
    var voiceId: String? = null,
    var voiceIndex: Int = -1,
    var genderHint: String? = null,
    /** إزاحة الطبقة (log F0 لمحرك Tiny-Voca: 0.058 ≈ نصف تون) */
    var pitch: Float = 0f,
    var rate: Float = 1f,
    var pitchRange: Float = 1f,
    var confidence: Float = 0f
) {
    fun copyOf(): DubSpeaker = DubSpeaker(id, voiceId, voiceIndex, genderHint, pitch, rate, pitchRange, confidence)
}

/** قدرات أي Plugin — الـPipeline بيرفض اختيار Plugin مايحققهاش بدل ما ينفجر وقت التشغيل (القسم ١٠) */
class DubCaps(
    val languages: List<String> = emptyList(),
    val offline: Boolean = false,
    val streaming: Boolean = false,
    val overlap: Boolean = false,
    val ramMb: Int = 0
) {
    fun speaks(lang: String): Boolean = languages.isEmpty() || languages.any { it.equals(lang, true) }
}

/** ASR: نص + توقيت. مش موجود في أول إصدار Online (بناخد مقاطع المشغّل الجاهزة) لكن العقد موجود للمسار الأوفلاين */
interface DubAsrPlugin {
    val id: String
    val label: String
    val caps: DubCaps
    /** audioPath: ملف صوت، out: مقاطع أولية من غير ترجمة */
    fun transcribe(audioPath: String, report: (String) -> Unit): List<DubSeg>
}

/** تحديد المتحدثين: بيربط كل مقطع بـspeakerId ثابت، ومش بيخلط النوع بالهوية (القسم ٤) */
interface DubDiarizePlugin {
    val id: String
    val label: String
    val caps: DubCaps
    fun assign(audioPath: String, segs: List<DubSeg>, report: (String) -> Unit): Boolean
}

/** الترجمة: بتاخد مقاطع وترجّعها مترجمة بنفس الترتيب والمعرّفات. false = فشل معلن */
interface DubTransPlugin {
    val id: String
    val label: String
    val caps: DubCaps
    fun translate(segs: List<DubSeg>, target: String, report: (String) -> Unit): Boolean
}

/** التشكيل: مرحلة مستقلة قبل TTS. بيكتب diacritizedText ويسيب translatedText زي ما هو */
interface DubTashkPlugin {
    val id: String
    val label: String
    val caps: DubCaps
    fun tashkeel(segs: List<DubSeg>, report: (String) -> Unit): Boolean
}

/** TTS: نص (مشكول) + شخصية ← ملف صوت + مدته الحقيقية. ready = ملفات الموديل موجودة ومتحققة */
interface DubTtsPlugin {
    val id: String
    val label: String
    val caps: DubCaps
    fun ready(): Boolean
    fun whyNot(): String
    /** بيتنادى مرة قبل التشغيل (تحميل الموديل/المحرك) */
    fun open(): Boolean
    fun close()
    /** speed: معامل سرعة نسبي (1 = الطبيعي). null = فشل، والسبب في lastError */
    fun synth(text: String, sp: DubSpeaker, speed: Float, out: File): DubAsset?
    val lastError: String
}

/** فصل الصوت: vocals/background. غير منشور في أول إصدار — Ducking هو المسار الفعلي (القسم ٦) */
interface DubSepPlugin {
    val id: String
    val label: String
    val caps: DubCaps
    fun ready(): Boolean
    fun separate(audioPath: String, outDir: File, report: (String) -> Unit): Boolean
}
