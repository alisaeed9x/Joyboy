package com.tttt.subtitler

/**
 * (v1418) ماسورة ويشبر: التفريغ على الجهاز جوه عقد المواسير.
 * ويشبر بيفرّغ بس — الترجمة بتمشي على المترجم اللي المستخدم اختاره (جوجل/جيميناي/جروك).
 * الماسورة بتملك إعداداتها الخاصة: خانات التفريغ المتوازية (par) وموديل الموديلات (سريع ويشبر = الموديل الصغير).
 * المرحلة هـ: الماسورة بقت هي مدخل التفريغ الأوفلاين — نفس Offline.transcribe حرفيًا تحتها،
 * من غير أي تغيير في السلوك؛ التحويل الطوارئ المعلن لجيميناي (جوّه Offline.transcribe) فاضل زي ما هو.
 */
class WhisperPipe(private val host: Host) {

    /** (v1419) بلوكات السرعة الثابتة بتاعت ماسورة ويشبر — نسخة خاصة بالماسورة دي بس، مابتتخلطش مع بلوكات محرك تاني */
    val blocks: Map<Pipe.Speed, Set<String>> = mapOf(
        Pipe.Speed.FAST to setOf("light", "race", "tone", "holes", "listen", "ctx"),
        Pipe.Speed.BALANCED to setOf("light", "race", "tone", "holes", "listen", "ctx", "fewshot", "topic", "fidelity", "refine"),
        Pipe.Speed.ACCURATE to setOf("light", "race", "hedge", "cache", "tone", "holes", "listen", "ctx", "fewshot", "topic", "fidelity", "refine", "chars", "pron", "relisten", "cross")
    )

    /** تفريغ باتش صوتي على الجهاز — نفس عقد Offline.transcribe بالظبط */
    fun transcribe(wav: ByteArray, durSec: Double, terms: String, fallback: () -> Api.Result, sess: Offline.Session? = null): Api.Result =
        Offline.transcribe(wav, durSec, terms, { host.log(it) }, fallback, { host.notice(it) }, sess)

    /** (v420) خانات التفريغ المتوازية بتاعت ويشبر — إعداد باتشات خاص بالماسورة */
    fun par(): Int = Offline.par()

    /** تفريغ موديل الويشبر من الرام */
    fun releaseModel() { Offline.releaseWhisper() }
}
