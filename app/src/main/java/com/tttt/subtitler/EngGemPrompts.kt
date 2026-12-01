package com.tttt.subtitler

import org.json.JSONArray
import org.json.JSONObject

/**
 * (v1519) ملف محرك جيميناي: برومبتات وأدوات أوضاع المفاتيح 2–4 + كتالوج شاشة البرومبتات — منطق نقي من غير Android (متختبر في dev-tests/ModePromptsTest.kt). اتسمّى EngGemPrompts.kt في خطة الفصل W2.
 * (v209) برومبتات وأدوات أوضاع المفاتيح 2–4 — منطق نقي من غير Android (متختبر في dev-tests/ModePromptsTest.kt).
 *  - english(): البرومبت الإنجليزي للوضع 2 (صوت ← ترجمة مباشرة في طلب واحد، نفس شكل الـ JSON بتاع القوالب العربي).
 *  - transcribe(): برومبت الترانسكريبشن بس (الصوت ← النص الأصلي + التوقيت + الجنس، من غير ترجمة) للوضعين 3 و4.
 *  - translate(): برومبت الترجمة الاحترافية لدفعة جمل منسوخة (من غير صوت) للوضعين 3 و4.
 *  - TParse: قراءة ردود الترانسكريبشن والترجمة.
 */
/** (v1517) R1: بناء برومبتات جيميناي (PromptPack + PromptBuilder بكل البلوكات والقوالب) اتنقل من Core.kt — البرومبتات ملك المحرك، والمشغّل بيمرّر قارئ assets بس */
// ===== بناء الـ prompt: النصوص مستخرجة بالحرف من كود البرنامج الأصلي (assets/prompts) =====
/** (v1181) قوالب البرومبت (prompts/<10hex>.txt) بقت حزمة أسطر مشتركة واحدة prompts/_pack.txt بدل 96 ملف شبه متطابقين (≈1.3 ميجا أقل في الـAPK) — المحتوى بالحرف نفسه */
object PromptPack {
    private val HEX = Regex("prompts/[0-9a-f]{10}\\.txt")
    @Volatile private var files: Map<String, IntArray>? = null
    @Volatile private var lines: List<String>? = null
    private fun load(raw: (String) -> String) {
        if (files != null) return
        synchronized(this) {
            if (files != null) return
            val parts = raw("prompts/_pack.txt").split('\u001e')
            lines = parts[0].split('\u001f')
            val m = HashMap<String, IntArray>()
            for (i in 1 until parts.size) {
                val s = parts[i]; if (s.isEmpty()) continue
                val c = s.indexOf(':')
                val ids = s.substring(c + 1)
                m[s.substring(0, c)] = if (ids.isEmpty()) IntArray(0) else ids.split(',').map { it.toInt(36) }.toIntArray()
            }
            files = m
        }
    }
    fun wrap(raw: (String) -> String): (String) -> String = { p ->
        if (HEX.matches(p)) {
            load(raw)
            val ids = files!![p.substring(8, 18)] ?: throw java.io.FileNotFoundException(p)
            val ln = lines!!
            val sb = StringBuilder()
            for (k in ids.indices) { if (k > 0) sb.append('\n'); sb.append(ln[ids[k]]) }
            sb.toString()
        } else raw(p)
    }
}

class PromptBuilder(rawRead: (String) -> String) {
    private val readAsset: (String) -> String = PromptPack.wrap(rawRead)
    /** (v1181) الأصلي من assets/الحزمة من غير تعديلات المستخدم */
    fun readAssetOrPack(p: String): String = readAsset(p)
    private val cache = HashMap<String, String>()
    /** (v288) النسخة المعدّلة من المستخدم (إعدادات ← البرومبتات) بتتقدّم على ملف assets من غير كاش عشان التعديل يظهر فورًا */
    fun read(p: String): String { PromptStore.get(p)?.let { return it }; return synchronized(cache) { cache.getOrPut(p) { readAsset(p) } } }
    private val index by lazy { JSONObject(read("prompts/index.json")) }

    companion object {
        /** (v288) بلوك معدّل من المستخدم لو موجود وإلا الأصلي */
        fun blk(name: String, def: String): String = PromptStore.pick("blk:$name", def)
        fun holeBlock(): String = blk("HOLE_BLOCK", HOLE_BLOCK)
        fun holeNearBlock(): String = blk("HOLE_NEAR_BLOCK", HOLE_NEAR_BLOCK)
        const val TAIL_MARK = "\n\n\n⏱ مدة هذا المقطع الصوتي"
        /** تعليمات إضافية بتتحط على كل القوالب: التقسيم عند الوقفات الفعلية + المتحدثين المتداخلين (المحرك هو اللي بيقسّم، مش التطبيق) */
        /** الأصوات غير الكلامية والخلفية: بتتسجل كعناصر مستقلة (is_sound) وبتتعرض فوق الفيديو */
        const val SOUND_BLOCK = "\n═══ العناصر اللي بتظهر فوق الفيديو (is_sound=true) ═══\n" +
            "- 🔴🔴 ممنوع تسجّل أي صوت غير كلامي نهائيًا، لا كعنصر ولا كوصف بين أقواس: موسيقى، صراخ، ضحك، بكاء، تنهيدة، سعال، تصفيق، همهمة، أنين، طرق، باب، تليفون بيرن، مطر، سيارات، طلقات، ضوضاء. الأصوات دي تتجاهل تمامًا ومتتكتبش في أي مكان.\n" +
            "- 🔴 اللي يتسجّل فوق الفيديو هو الكلام المسموع في الخلفية بس (مش حوار الشخصيات الأساسية): مذيع في راديو/تلفزيون/تليفون/مكبّر صوت، أو ناس في سوق/شارع/مظاهرة/تجمع بيتكلموا أو بيهتفوا أو بيعترضوا. كل واحد = عنصر مستقل بتوقيته الفعلي و \"is_sound\": true.\n" +
            "- 🔴 اكتب في translated الكلام اللي اتقال فعلًا مترجم (مش وصف إنهم بيتكلموا)، وابدأ بمين بيتكلم باختصار ثم نقطتين: «المذيع: ...» أو «ناس في السوق: ...» أو «المتظاهرين: ...». لو الكلام فيه أكتر من جملة، خلّيهم كلهم في نفس العنصر واحط بين كل جملة والتانية فاصلة (،) أو نقطة (.) — ده استثناء من قاعدة التقسيم. اكتب original بنفس الشكل بلغة الأصل.\n" +
            "- الحد الأقصى سطرين قصار. لو الكلام الخلفي مش مفهوم خالص ماتسجّلوش، وماتخترعش كلام مسمعتهوش، وماتكررش نفس العنصر لو الكلام مستمر.\n" +
            "- الأغاني بكلماتها تفضل is_song زي ما هي؛ الموسيقى من غير كلام تتجاهل.\n"
        /** شرح المصطلحات الغريبة: عنصر منفصل فوق الفيديو بنفس شكل أسطر الخلفية */
        /** (v143) مانع الاختلاق: بيتحط في آخر التعليمات عشان يغلب ضغط "التغطية الكاملة" فوقه */
        const val NO_INVENT_BLOCK = "\n═══ ممنوع الاختلاق (أهم من التغطية الكاملة) ═══\n" +
            "- 🔴🔴 اكتب بس الكلام اللي بتسمعه فعلًا بصوت إنسان في المقطع الصوتي المرفق ده. فترات الصمت، الموسيقى، المؤثرات، الضوضاء، الصراخ والأنفاس من غير كلمات مفهومة = مفيش subtitles خالص. رد بـ {\"subtitles\":[]} لو المقطع كله كده.\n" +
            "- 🔴 ممنوع تكمّل الحوار من السياق السابق أو من القصة أو من معرفتك بالفيلم: السياق للفهم بس. أي جملة مش مسموعة في الصوت المرفق نفسه ممنوعة حتى لو منطقية جدًا بين الشخصيات.\n" +
            "- 🔴 low_confidence معناها \"سمعت كلام بس مش واضح\"، مش \"خمّنت\". لو مش سامع نطق بشري فعلي ماتكتبش حاجة.\n"
        /** تعليمات إضافية لإعادة طلب ثغرة/فجوة صغيرة: غالبًا مفيهاش كلام أصلًا */
        const val HOLE_BLOCK = "\n═══ مقطع قصير مُعاد طلبه (الأولوية للتعليمات دي على كل اللي فوق) ═══\n" +
            "- 🔴🔴 المقطع ده اتقصّ لأن فيه صوت عالي، بس غالبًا الصوت ده موسيقى أو مؤثرات أو ضوضاء مش كلام. تعليمات \"التغطية الكاملة\" و\"الصوت الخافت\" فوق مش بتنطبق هنا.\n" +
            "- 🔴🔴 اكتب فقط كلام أو غنا بصوت إنسان واضح ومفهوم بتسمعه فعلًا. لو مش متأكد 100% إن فيه كلام: رد {\"subtitles\":[]}. الرد الفاضي هو الإجابة الصحيحة في أغلب الحالات.\n" +
            "- ممنوع faint وممنوع low_confidence وممنوع أي عنصر is_sound (ناس في الخلفية/مذيع) في المقطع ده.\n"
        /** (v177) ثغرة ملزوقة في كلام اتترجم قبلها/بعدها (نفس المتكلم غالبًا): الرد الفاضي مش هو الافتراضي هنا، وفي كلام واطي/خافت لازم يتسجل */
        const val HOLE_NEAR_BLOCK = "\n═══ مقطع قصير مُعاد طلبه — كمّل كلام ناقص (الأولوية للتعليمات دي على كل اللي فوق) ═══\n" +
            "- 🔴🔴 المقطع ده جزء من كلام متصل: الجمل اللي قبله أو بعده اتسجّلت بالفعل، والجزء ده فاتها. غالبًا فيه كلام بشري فعلًا (يمكن واطي أو خافت أو تحت موسيقى).\n" +
            "- 🔴🔴 اسمعه بتركيز وسجّل كل كلمة بشرية منطوقة حتى لو واطية أو مش واضحة (faint=true / low_confidence=true مسموحين). متلغيش جملة عشان صوتها واطي.\n" +
            "- ماتألفش كلام مسمعتهوش. رد {\"subtitles\":[]} بس لو فعلًا مفيش نطق بشري خالص (موسيقى/ضوضاء بس).\n"
        const val TERM_BLOCK = "\n═══ شرح المصطلحات الغريبة (بتظهر فوق الفيديو) ═══\n" +
            "- 🔴 لما يتقال في الكلام حاجة أغلب المشاهدين العرب مش هيفهموها: اسم دوا أو علاج، اسم مرض أو حالة طبية، مثل أو تعبير اصطلاحي (إنجليزي أو ياباني أو أي لغة)، إشارة لمسلسل أو فيلم أو شخصية أو حدث أو أغنية أو مشهور — أضف عنصر مستقل بنفس توقيت الجملة و \"is_sound\": true.\n" +
            "- original = المصطلح زي ما اتقال. translated = «المصطلح»: شرح بسيط بالمصري. الدوا: بيتاخد لإيه. المرض: هو إيه باختصار. المثل أو التعبير: المثل المصري اللي يقابله أو معناه. الإشارة: هي إيه والمقصود بيها في الجزء ده. بحد أقصى سطرين قصار.\n" +
            "- الترجمة الأساسية للجملة تفضل عادية زي ما هي، والشرح عنصر إضافي بس.\n" +
            "- اشرح الحاجات الغريبة فعلًا بس، مش المعروفة. لو مش متأكد من المعنى ماتشرحوش ماتخمّنش. ماتزودش عن مصطلح كل نص دقيقة تقريبًا.\n"
        /** (v179) اسم المتكلم: بيتكتب قبل الجملة في الترجمة */
        const val SPEAKER_NAME_BLOCK = "\n═══ اسم المتكلم ═══\n" +
            "- أضف لكل subtitle حقل \"speaker_name\": اسم الشخص اللي بيقول الجملة دي (مثلًا \"هاوس\"، \"ستيف\"، \"د. كاميرون\") مكتوب بالعربي وبشكل ثابت في كل الجمل (نفس الشخص = نفس الكتابة بالظبط).\n" +
            "- 🔴 لو في جدول شخصيات فوق: استخدم الاسم بالظبط زي ما هو مكتوب هناك لما تتعرف على الشخص. غير كده خد الاسم من الحوار (نداء، تقديم، اسم مكتوب على الشاشة) أو من الصوت لو نفس الصوت اتسمّى قبل كده.\n" +
            "- 🔴 لو مش متأكد 100% مين المتكلم: اكتب \"\" (فاضي). ماتخمّنش اسم وماتكتبش \"متكلم 1\" ولا \"رجل\" ولا \"امرأة\" ولا جنس/وصف. الاسم بس.\n" +
            "- 🔴 الاسم بيتكتب للشخصيات الأساسية بس. أي شخصية فرعية ماتعرفش اسمها (عابر، موظف، صوت مجهول): speaker_name = \"\" (فاضي). فاضي أحسن ألف مرة من اسم غلط.\n" +
            "- ماتحطش الاسم جوه حقل translated ولا original: في حقل speaker_name بس.\n"
        const val SPLIT_BLOCK = "\n═══ تقسيم الجمل عند الوقفات (إلزامي) ═══\n" +
            "- 🔴 كل subtitle = جزء كلام متصل بين وقفتين فعليتين في صوت المتحدث (نَفَس، سكتة قصيرة، تغيير في النبرة، أو نهاية فكرة). لو المتحدث بيتكلم كلام طويل وبيهدى شوية بين الأجزاء، افصل كل جزء في subtitle لوحده.\n" +
            "- 🔴 start = اللحظة الفعلية اللي المتحدث بيبدأ فيها الجزء ده، وend = اللحظة الفعلية اللي بيسكت فيها. الجزء اللي بعده start بتاعه عند بداية كلامه هو، وده بيخلّي الجزء اللي قبله يختفي والجديد يظهر في وقته بالظبط. ممنوع توزيع الوقت بالتساوي أو بعدد الكلمات.\n" +
            "- 🔴🔴 علامات الترقيم هي أماكن القطع: ممنوع يبقى جوه حقل translated الواحد أكتر من جملة مفصولة بنقطة (.) أو ؟ أو ! أو …، وممنوع جزئين مفصولين بفاصلة (،) كل واحد ليه توقيت كلام مختلف. كل جملة بتنتهي بنقطة/؟/! = subtitle مستقل بتوقيته الفعلي (حتى لو المتحدث التاني هو اللي كمّلها بعد الأول مباشرة). وكل جزء بين فاصلتين = subtitle مستقل بتوقيت start/end الحقيقي بتاعه، بشرط يبقى كلمتين فأكتر (الكلمة الواحدة زي \"أيوه،\" بتتلزق في اللي بعدها). مثال غلط: {\"start\":3.0,\"end\":8.0,\"translated\":\"يعني حبر فقعات. آلة الطباعة دي أكتر حاجة بتطبعها هي العلامة المميزة.\"}. الصح: subtitle أول {\"start\":3.0,\"end\":4.6,\"translated\":\"يعني حبر فقعات.\"} وsubtitle تاني {\"start\":5.1,\"end\":8.0,\"translated\":\"آلة الطباعة دي أكتر حاجة بتطبعها هي العلامة المميزة.\"}. كل subtitle يختفي لما صوت صاحبه يخلص ويظهر اللي بعده لما صوت صاحبه يبدأ.\n" +
            "- 🔴 لو الكلام متصل من غير وقفة خالص، قسّم عند أقرب نهاية فكرة أو فاصلة. كل subtitle لازم يكون جملة أو عبارة مفهومة ومكتملة المعنى (ماتقطعش في نص عبارة ولا تسيب جملة ناقصة ولا تحذف أي كلمة من الكلام المسموع).\n" +
            "- 🔴 لو اتنين (أو أكتر) بيتكلموا في نفس الوقت: لكل متحدث subtitle منفصل بتوقيته الفعلي، overlap=true، وspeaker_tag رقم مختلف لكل واحد (1 للأوضح/الأعلى). ممنوع دمج كلامهم في subtitle واحد. التطبيق هيعرض كل واحد منهم لوحده في وقته (مش مع التاني في نفس الوقت).\n"

        /** بلوكات إضافية على كل القوالب: تغطية كاملة، صوت خافت، فصل متحدثين، جودة ترجمة */
        val EXTRA_BLOCK = "\n" +
            "═══ التغطية الكاملة (إلزامي — ممنوع تفويت أي كلام) ═══\n" +
            "- 🔴🔴 اسمع المقطع كله من أوله لآخره وسجّل كل كلمة منطوقة مهما كانت: كلام عالي أو واطي، همس، كلام بعيد أو في الخلفية، صوت من تليفزيون/راديو/تليفون/مكبّر صوت، مقاطعات قصيرة (\"أه\"، \"إيه؟\"، \"لا\")، تعليقات جانبية، وكلام بيتقال فوق موسيقى أو ضوضاء.\n" +
            "- 🔴 ممنوع تتجاهل أي جزء لأنه خافت أو متداخل أو قصير أو لأن فيه موسيقى. لو سمعت كلام بشري فعلًا (حتى لو مش واضح كويس) اكتبه واحط low_confidence=true. لكن ماتألفش كلام من ضوضاء أو موسيقى أو مؤثرات: لو مفيش صوت إنسان بينطق كلام، سيب الفترة دي من غير subtitle.\n" +
            "- 🔴 قبل ما ترد: اعمل مراجعة أخيرة على المقطع من الأول للآخر وتأكد إن مفيش أي فجوة فيها كلام مسموع من غير subtitle (خصوصًا أول ثانيتين وآخر ثانيتين من المقطع وبعد كل وقفة طويلة). لو لقيت فجوة فيها صوت بشري ارجع اسمعها تاني وسجّلها.\n" +
            "- ممنوع تلخّص أو تختصر أو تدمج جمل عشان توفّر. كل جملة منطوقة ليها subtitle خاص بيها وترجمتها كاملة.\n" +
            "- 🔴 كلام جاي من راديو/تلفزيون/تليفون/إذاعة داخلية/مكبّر صوت (مذيع، نشرة، إعلان) أو ناس في الخلفية (سوق، مظاهرة، تجمع): مش جزء من حوار الشخصيات. سجّله كعنصر منفصل بتوقيته و is_sound=true، و translated = «المذيع: الكلام اللي قاله مترجم» (أو «ناس في السوق: ...»)، والجمل مفصولة بفاصلة أو نقطة. مفيش وصف صوت بين أقواس.\n" +
            "\n" +
            "═══ الصوت الخافت / الهمس / كلام الخلفية ═══\n" +
            "- أضف لكل subtitle حقل \"faint\" (true أو false).\n" +
            "- faint=true لأي كلام صوته ضعيف بوضوح مقارنة بالكلام الأساسي في المشهد: همس، همهمة مفهومة، صوت بعيد في الخلفية، حد بيتكلم من غرفة تانية، تعليق جانبي بصوت واطي، صوت جهاز بعيد.\n" +
            "- faint=false للكلام الأساسي الواضح العادي.\n" +
            "- 🔴 الكلام الخافت لازم يتسجّل بنفس الدقة في original وtranslated (ماتسيبوش أبدًا). التطبيق هيعرض الخافت فوق والعادي تحته.\n" +
            "- لو الصوت الخافت مفهوم جزئيًا اكتب اللي فهمته وحط low_confidence=true.\n" +
            "- لو الكلام الخافت بيتقال في نفس وقت كلام أساسي: subtitle منفصل للخافت (faint=true وoverlap=true) وsubtitle منفصل للأساسي.\n" +
            "\n" +
            "═══ فصل المتحدثين ═══\n" +
            "- 🔴 ممنوع subtitle واحد فيه كلام شخصين مختلفين، حتى لو بالتتابع وبدون وقفة. تغيّر المتحدث = subtitle جديد بتوقيته الفعلي. اعتمد على اختلاف الصوت (الطبقة، النبرة، الجنس، العمر) مش على علامات الترقيم بس.\n" +
            "- أي سؤال وجواب (واحد بيسأل والتاني بيرد) لازم يتفصلوا في subtitle لكل واحد.\n" +
            "- لو مش متأكد إن المتحدث اتغيّر: لو في أي اختلاف في الصوت افصل.\n" +
            "- حقل gender في كل subtitle لازم يعبّر عن صاحب الجملة دي بالذات.\n" +
            "\n" +
            "═══ جودة الترجمة (مترجم محترف) ═══\n" +
            "- 🔴 الدقة أولًا: انقل المعنى كاملًا وبدقة. ماتضيفش ولا تحذف ولا تخمّن معلومة مش موجودة في الكلام. كل رقم واسم وتاريخ ووحدة قياس تتنقل صح.\n" +
            "- افهم المقصود قبل الترجمة: العبارات الاصطلاحية والأمثال والسخرية والمجاز ماتتترجمش كلمة بكلمة. ترجم المعنى بما يقابله طبيعيًا في اللغة الهدف مع الحفاظ على نبرة المتحدث (رسمي/ساخر/غاضب/حنون).\n" +
            "- اختار المعنى الصح للكلمة متعددة المعاني حسب السياق والمشهد، مش أول معنى بيخطر على بالك.\n" +
            "- صياغة عربية سليمة وطبيعية: جملة مفهومة تتقري بسهولة، من غير تركيب أجنبي ولا ترجمة آلية ولا كلمات ناقصة.\n" +
            "- ثبّت ترجمة نفس الاسم/المصطلح في كل المقطع وبنفس الكتابة العربية.\n" +
            "- استخدم السياق السابق وجدول الشخصيات في تحديد الضمائر (هو/هي/هم) والمخاطَب.\n" +
            "- ماتكرّرش الجملة ولا تنسخ الأصل. راجع كل subtitle قبل الرد: هل المعنى مطابق للمسموع؟ هل العربية سليمة؟ هل المتحدث صح؟\n" +
            "\n" +
            "═══ مراجعة قبل الرد: اسمع تاني لو الجملة مش منطقية (إلزامي) ═══\n" +
            "- 🔴🔴 قبل ما ترجّع أي جملة اسأل نفسك: هل original ليه معنى كامل ومنطقي في السياق؟ لو فيه كلمة أو جزء مش منطقي أو مش مترابط أو شكله اتسمع غلط (حروف أو كلمة غريبة، اسم مش مظبوط، جملة ناقصة أو مالهاش معنى): ارجع اسمع نفس الجزء ده من المقطع تاني بتركيز على الكلمة دي بالذات، وصحّحها لأقرب نطق بيطابق الصوت فعلًا، وبعدين اكتب الجملة.\n" +
            "- 🔴 التصحيح لازم يبقى مبني على اللي بتسمعه في الصوت مش على تخمين من السياق. لو بعد ما سمعتها تاني لسه مش واضحة: اكتب اللي سمعته فعلًا وحط low_confidence=true. ممنوع تخترع كلام مسمعتهوش أو تبدّل كلمة بكلمة تناسب القصة لو الصوت مش بيقولها.\n" +
            "- 🔴 الأسماء والأرقام والمصطلحات: اسمع تاني أي اسم أو رقم مش متأكد منه، ونفس الاسم يتكتب بنفس الشكل في كل المقطع.\n" +
            "- 🔴🔴 قبل ما تقفل الرد: عدّي على المقطع من الأول للآخر مرة أخيرة وقارنه بالـ subtitles اللي كتبتها. أي فترة فيها كلام بشري مسموع من غير subtitle (بين جملتين، بعد وقفة، أول المقطع وآخره) اسمعها تاني وأضفها. ممنوع ترجّع رد فيه أجزاء كلام ناقصة.\n"
    }

    /** قواعد اللهجة/الفصحى: بتتحط في آخر الـ prompt (أقوى مكان) */
    fun dialectBlock(lang: String): String = when (lang) {
        "فصحى" -> "\n═══ أسلوب الفصحى ═══\n- ترجمة حرفية أمينة بالعربية الفصحى المعاصرة السليمة نحويًا، قريبة من نص الكلام الأصلي ومعناه، بدون أي لفظ عامي أو لهجة، وبدون إعادة صياغة حرة.\n"
        "مصري" -> "\n═══ قواعد اللهجة المصرية (إلزامي) ═══\n" +
            "- 🔴🔴 كل translated لازم يبقى بالمصري الصرف زي ما مصري حقيقي بيتكلم في الشارع — مش فصحى مبسطة ومش فصحى فيها كلمتين عامية.\n" +
            "- ممنوع الألفاظ الفصحى اللي المصريين مابيقولوهاش: لقد، سوف، لماذا، ماذا، هذا/هذه/هؤلاء، هناك، الآن، أريد، كيف، أين، متى، الذي/التي، لكن، سوى، حيث، يجب أن، أستطيع.\n" +
            "- استعمل بدالها: ده/دي/دول، إيه، ليه، إزاي، فين، إمتى، مين، اللي، بس، عايز/عايزة، مش، مفيش، لسه، دلوقتي، كده، عشان/علشان، أوي، خالص، برضه، لازم، أقدر.\n" +
            "- الأفعال بالتصريف المصري: المضارع بـ\"ب\" (بيقول، بتعمل، بنروح)، المستقبل بـ\"ه\" (هعمل، هنروح)، النفي بـ\"ما…ش\" (ماعرفش، مشفتهوش)، والأمر بالمصري (قول، تعالى، خليك).\n" +
            "- حافظ على الأسلوب المحدد (تلقائي/حرفي/شعبي/جرئ) بس بالمصري، وماتغيّرش المعنى.\n"
        else -> "\n═══ قواعد اللهجة ($lang) (إلزامي) ═══\n- 🔴 كل translated لازم يبقى بلهجة $lang الحقيقية زي ما أهلها بيتكلموا فعلًا: مفردات وتعبيرات وتصريفات اللهجة، مش فصحى ولا مصري. ممنوع الفصحى الرسمية إلا لو الكلام الأصلي رسمي فعلًا.\n- حافظ على الأسلوب المحدد وماتغيّرش المعنى.\n"
    }

    /** قفل لغة الإخراج: بيتحط آخر الـ prompt دايمًا (بالعربي) مهما كانت لغة القالب أو لغة الصوت */
    fun langLock(c: Conf, strict: Boolean): String {
        val target = if (c.lang == "فصحى") "اللغة العربية الفصحى" else "اللهجة ${c.lang}"
        var t = "\n\n═══ لغة الإخراج (إلزامي — أهم قاعدة في الرد) ═══\n" +
            "- 🔴🔴 حقل translated في كل subtitle لازم يتكتب بـ$target وبالحروف العربية فقط. ممنوع تسيب جملة بلغتها الأصلية، وممنوع الإنجليزي، وممنوع تنسخ النص الأصلي في translated — حتى لو الجملة قصيرة أو غناء أو اسم أو كلمة واحدة (الأسماء تتكتب بحروف عربية).\n" +
            "- حقل original بس هو اللي بيتكتب بلغة الصوت الأصلية (وtranslated_en_pivot للإنجليزي). translated ما بيبقاش أبدًا بلغة الصوت الأصلية ولا بالإنجليزي.\n" +
            "- لغة الترجمة النهائية ثابتة ($target) مهما كانت لغة التعليمات اللي فوق أو لغة الصوت أو لغة المقاطع اللي قبل كده.\n"
        t += dialectBlock(c.lang)
        t += "- 🔴 ترجم اللي اتقال بس — متضيفش ألفاظ ولا معاني مش موجودة في الأصل، ومتحذفش اللي موجود (التخفيف بيتم بس لو الأسلوب «عائلي»).\n"
        if (strict) t += "- ⚠⚠ الرد اللي فات فيه جمل في translated مش بالعربي. راجع كل subtitle قبل ما ترد وتأكد إن كل translated عربي بـ$target.\n"
        return t
    }

    fun rosterText(chars: List<Chr>, gloss: List<Gloss>): String {
        var out = read("prompts/roster_base.txt")
        if (chars.isNotEmpty()) {
            val lines = chars.joinToString("\n") { "- ${it.name}: الجنس الحقيقي = ${if (it.gender == "female") "أنثى" else "ذكر"}${if (it.role.isNotEmpty()) " — " + it.role else ""}" }
            out += read("prompts/roster_chars.txt").replace("{{LINES}}", lines)
        }
        if (gloss.isNotEmpty()) {
            val lines = gloss.joinToString("\n") { "- ${it.term}${if (it.note.isNotEmpty()) ": " + it.note else ""}" }
            out += read("prompts/roster_gloss.txt").replace("- §T§: §NOTE§", lines)
        }
        return out
    }

    fun caseOf(srcLang: String, detectDone: Boolean) = if (!detectDone) "first" else when {
        srcLang.contains("ياباني") -> "ja"
        srcLang.contains("إنجليز") || srcLang.contains("انجليز") || srcLang.contains("انكليز") -> "en"
        else -> "other"
    }

    /** (v288) رقم القالب للهجة + أسلوب + حالة لغة الصوت (first/ja/en/other) بنفس احتياطي templateId */
    fun idFor(lang: String, style: String, case: String): String {
        // (v999) «تلقائي» مالوش ملف قالب خاص: بيستخدم قالب «حرفي» لنفس اللهجة والحالة — سلوك تلقائي لكل جملة بييجي من toneBlock/styleEn/styleOf مش من القالب
        val eff = if (style == "تلقائي") "حرفي" else style
        var id = index.optString("$lang|$eff|$case")
        if (id.isEmpty()) id = index.optString("$lang|حرفي|$case")
        if (id.isEmpty()) id = index.optString("مصري|حرفي|$case")
        return id
    }

    fun templateId(c: Conf, case: String): String {
        val id = idFor(c.lang, c.style, case)
        return id
    }

    /** الجزء الثابت من القالب (قبل سطر المدة). فيه علامة §ROSTER§ مكان جدول الشخصيات. */
    fun fixedPart(id: String): String {
        val raw = read("prompts/$id.txt")
        val cut = raw.indexOf(TAIL_MARK)
        return if (cut < 0) raw else raw.substring(0, cut)
    }

    private fun customBlock(text: String): String =
        if (text.isBlank()) "" else "\n═══ مسرد ثابت إلزامي (من المستخدم) ═══\nالأسماء/المصطلحات دي لازم تتترجم بالظبط بالشكل المحدد جنبها في كل مرة تظهر، بدون أي اجتهاد أو تغيير:\n" + text.trim()

    /**
     * @param translatedFixed نسخة مترجمة من الجزء الثابت (للغات اللي ملهاش قالب جاهز) أو null
     */
    fun build(c: Conf, srcLang: String, detectDone: Boolean, durSec: Double, prev: String,
              chars: List<Chr>, gloss: List<Gloss>, translatedFixed: String? = null, strict: Boolean = false, hole: Boolean = false): String {
        val case = caseOf(srcLang, detectDone)
        val id = templateId(c, case)
        val raw = read("prompts/$id.txt")
        val cut = raw.indexOf(TAIL_MARK)
        val fixed0 = if (cut < 0) raw else raw.substring(0, cut)
        val tail = if (cut < 0) "" else raw.substring(cut)
        val fixed = (if (case == "other" && !translatedFixed.isNullOrEmpty()) translatedFixed else fixed0)
            .replace("§ROSTER§", rosterText(chars, gloss))
        val ctxBlock = if (prev.isNotBlank()) read("prompts/ctx.txt").replace("§PREV§", prev) else ""
        val glossBlock = customBlock(c.manualGloss)
        val tailFinal = if (tail.isEmpty()) "" else tail.substring(1)
        return (fixed + "\n" + blk("SPLIT_BLOCK", SPLIT_BLOCK) + blk("EXTRA_BLOCK", EXTRA_BLOCK) + (if (Extras.spkNames && !hole) blk("SPEAKER_NAME_BLOCK", SPEAKER_NAME_BLOCK) else "") + blk("TERM_BLOCK", TERM_BLOCK) + (if (c.soundTags && !hole) blk("SOUND_BLOCK", SOUND_BLOCK) else "") + (if (Extras.deaf && !hole) Extras.SFX_BLOCK else "") + glossBlock + tailFinal + langLock(c, strict) + blk("NO_INVENT_BLOCK", NO_INVENT_BLOCK) + (if (hole) holeBlock() else ""))
            .replace("\u0001", ctxBlock)
            .replace("{{DUR}}", String.format(java.util.Locale.US, "%.1f", durSec))
    }
}

object ModePrompts {
    fun dialectEn(lang: String): String = when (lang) {
        "مصري" -> "Egyptian Arabic (everyday colloquial, as spoken on the streets of Cairo)"
        "شامي" -> "Levantine (Shami) Arabic"
        "لبناني" -> "Lebanese Arabic"
        "خليجي" -> "Gulf Arabic"
        "مغربي" -> "Moroccan Arabic (Darija)"
        "عراقي" -> "Iraqi Arabic"
        "سوداني" -> "Sudanese Arabic"
        else -> "Modern Standard Arabic (Fusha)"
    }

    /** (v1199) أسلوبين بس: حرفي · عائلي */
    fun styleEn(style: String): String = when (style) {
        "عائلي" -> "family-friendly: soften profanity, insults and sexual innuendo into mild, polite wording suitable for all ages (for example use the polite or medical word for body parts, and light insults like 'son of a dog' or 'donkey' instead of heavy ones), keeping the meaning and intent, never dropping a line and never adding content that is not in the original"
        else -> "literal: translate exactly what was said, word for word in spirit — same words, same strength of swearing and innuendo, with no softening, no polishing and no exaggeration; never add or remove content"
    }

    private fun dur(d: Double) = String.format(java.util.Locale.US, "%.1f", d)
    /** (v288) النسخة المعدّلة من المستخدم (إعدادات ← البرومبتات) لو موجودة وإلا الأصلي */
    private fun P(name: String, def: String) = PromptStore.pick("mp:$name", def)

    // ───────────────────────── الوضع 2: برومبت إنجليزي كامل (صوت ← ترجمة) ─────────────────────────

    internal const val MAIN_EN = """You are a professional audio translator specialized in natural, complete speech translation.
This is a standalone audio segment; timestamps start at 0.0 relative to the beginning of this segment only.

═══ TASKS ═══
1. Listen and extract every spoken sentence, including singing. Split songs into separate lyric lines (one subtitle per line or musical phrase, each with its real start and end). Never return a whole song, or a large part of it, as one long subtitle.
2. detected_source_language: the language actually spoken in this segment, written in Arabic, one or two words only (for example: يابانية، إنجليزية، كورية، صينية، فرنسية، إسبانية، عربية، تركية). No explanation.
3. Translate every sentence into {{TARGET}} ({{STYLE}}), written in Arabic letters only, in the field "translated".
4. For each sentence also fill: gender (the speaker), addressee (who is being spoken to: male / female / plural / unknown), topic_gender (gender of an absent third person being talked about: male / female / plural, or none), people (names of people explicitly mentioned), places (names of places explicitly mentioned), is_song, emotion (exactly one of: shout, surprise, cry, whisper, neutral; judge by the actual tone of voice, not the content), low_confidence (true if the audio is unclear and you are not sure of what you heard), overlap and speaker_tag (when several people talk at the same time give each a different number, 1 for the clearest or loudest; otherwise ""), faint (true for clearly quiet speech: whispers, far-away voices, side comments), is_continuation (true only on the first subtitle of the segment, only if it directly continues the last sentence of the preceding context).
5. Unclear, garbled or stuttered speech: never copy the mess. Use the surrounding sentences, the scene and the character table to work out what was meant, and write a clean, grammatical sentence. If it is still unintelligible, write your closest logical reading and set low_confidence=true.

"""

    internal const val TIMING_EN = """
═══ TIMING RULES ═══
- start and end are relative to this segment only (0.0 = first moment of the audio). Do not add any external offset.
- 🔴 Report exactly what you hear. start = the real moment the speaker's voice begins, end = the real moment it stops (not the grammatical end of the sentence if the speaker paused before it).
- 🔴 Never round to round numbers and never space sentences evenly. Each sentence has its own independent timing; write the real value with at least one decimal place (12.7, not 13 or 12.5).
- 🔴 If there is silence or music between two sentences, the first one ends where its voice stops (not stretched to the next start), and the next begins where its voice begins.
"""

    internal const val GENDER_EN = """
═══ GENDER RULES ═══
- gender is the gender of the character who is actually speaking (not necessarily what the voice sounds like). Priority: (1) the fixed character table, if the character is listed; (2) for Japanese, Korean and Chinese, the linguistic evidence in the speech itself: first-person pronouns (僕 / 俺 / 私 / あたし), honorifics, sentence-final particles, kinship titles such as 오빠 / 형; (3) for other languages, clues in the speech or in what others say about the speaker (name, a gendered descriptor, a pronoun, a title); (4) only as a last resort, the voice.
- 🔴 Voices mislead: an adult voice actor may play a young boy, or the reverse. Linguistic evidence always beats voice tone.
- addressee is the gender or number of the person being addressed in this sentence. Arabic needs it for correct verbs, pronouns and adjectives.
- 🔴 Gendered vocabulary: some Arabic words change completely, not only in pronoun or verb form, depending on the owner's gender (body parts, clothing, some personal traits). Never use a feminine word for a male speaker, addressee or third person, or the reverse. When the sentence describes someone's body or personal state, decide the gender of the person it describes (not automatically the speaker). If you are truly unsure and nothing in the table or the context helps, rephrase with a neutral expression instead of risking a word that belongs to the other gender.
"""

    internal const val RULES_EN = """
═══ SPLITTING AND COMPLETENESS (mandatory) ═══
- 🔴 One subtitle = one stretch of continuous speech between two real pauses (a breath, a short silence, a change of tone, the end of a thought). When a speaker talks at length, cut at every breath or pause of about half a second or more, exactly like song lines, each part with its true start and end.
- 🔴 Hard limit: one subtitle is at most about 12-14 Arabic words. If the translation of a continuous speech would be longer, split it into two or more consecutive subtitles whose start and end match the part of the audio each one covers. Look for the nearest natural cut (breath, comma, end of a sub-thought) even if the pause is tiny. Shorter subtitles beat smoother ones.
- 🔴 Punctuation marks are cut points: never put two sentences separated by a full stop, question mark, exclamation mark or ellipsis in one "translated" field. Each sentence = its own subtitle with its own real timing. Parts separated by a comma are also separate subtitles when each has its own timing and at least two words (a single word like "yes," is attached to the next part).
- 🔴 Never merge the speech of two different speakers into one subtitle, even back to back. A question and its answer are two subtitles. If you are unsure whether the speaker changed and the voice differs at all, split.
- 🔴 If several people talk at the same time: one subtitle per speaker with its own real timing, overlap=true, and a different speaker_tag for each.
- 🔴 Full coverage: listen from the first to the last second and transcribe every spoken word, loud or quiet, whispered, far away, from a TV / radio / phone / loudspeaker, short interjections ("uh", "what?", "no"), side comments, and speech over music or noise. Never summarise, shorten or merge sentences to save space. Short sentences ("yes", "no", "okay", "really?") are translated just as briefly.
- 🔴 Faint speech must be transcribed and translated with the same care as normal speech, with faint=true. If a faint voice is only partly intelligible, write what you understood and set low_confidence=true. If it overlaps normal speech, use a separate subtitle (faint=true, overlap=true).
- 🔴 Precision of terms beats politeness: scientific, medical, anatomical, legal and technical terms must be translated with the exact correct term, never swapped for a nicer, softer or different word.
"""

    internal const val QUALITY_EN = """
═══ TRANSLATION QUALITY (professional translator) ═══
- 🔴 Accuracy first: convey the full meaning. Never add, drop or guess information. Numbers, names, dates and units must be carried over correctly.
- 🔴 Translate only what was actually said: never add words or meanings that are not in the original, and never drop what is there (softening happens only when the requested style is family-friendly).
- Understand the intent before translating: idioms, proverbs, sarcasm and metaphors are never translated word by word. Render the meaning with the natural equivalent in the target language and keep the speaker's tone (formal, ironic, angry, tender). Pick the right sense of a multi-meaning word from the scene.
- Natural, correct, readable Arabic: no foreign sentence structure, no machine-translation feel, no missing words. Keep the same name or term spelled the same way across the segment.
- Use the preceding context and the character table to decide pronouns (he / she / they) and the addressee.
- Do not repeat sentences and do not copy the original into "translated".
- Readability: each translated line must be short enough to read in its display time (about 17 characters per second at most) and about as long as the original sentence. Cut filler, never meaning.
- Consistency: one fixed Arabic rendering for each name, title, drug, medical or technical term across the whole video; proper names are transliterated, not translated.
- Register and tone: keep the speaker's register (slang, formal, vulgar, childish) and emotion. Keep vocatives and interjections that carry tone. Do not soften or censor unless the chosen style says so.
- Before answering, re-read every translated line alone: would a native speaker really say it this way? If not, rewrite it.
"""

    internal const val REVIEW_EN = """
═══ SELF-REVIEW BEFORE ANSWERING (mandatory) ═══
- 🔴 For every sentence ask: does "original" make complete, logical sense in this context? If a word or part looks wrong (strange letters, a name that is off, a sentence that is cut or meaningless), listen to that exact part again, focusing on that word, and correct it to the closest pronunciation that really matches the audio. The correction must come from what you hear, never from a guess based on the story. If it is still unclear, write what you actually heard and set low_confidence=true.
- 🔴 Names, numbers and terms: listen again to any you are not sure of; the same name is always written the same way.
- 🔴 Last pass: go through the whole segment once more against your subtitles. Any stretch with audible human speech and no subtitle (between two sentences, after a pause, the first and last two seconds) must be listened to again and added.
"""

    internal const val NO_INVENT_EN = """
═══ NO INVENTION (more important than full coverage) ═══
- 🔴🔴 Write only speech you actually hear a human voice say in the attached audio. Silence, music, sound effects, noise, screams and breaths without intelligible words produce no subtitles at all. If the whole segment is like that, answer {"subtitles":[]}.
- 🔴 Never continue the dialogue from the previous context, from the story or from your knowledge of the film: context is for understanding only. A sentence that is not audible in the attached audio is forbidden even if it fits the characters perfectly.
- 🔴 low_confidence means "I heard speech but it is unclear", not "I guessed". If you do not hear real human speech, write nothing.
- 🔴 Repetition guard: if you notice yourself writing the same sentence or phrase three or more times in a row, you are looping or hallucinating: keep only what is truly audible and stop. Never write stock endings (thanks for watching, subscribe, subtitles by someone) unless they are clearly spoken.
"""

    internal const val SOUND_EN = """
═══ ITEMS SHOWN ABOVE THE VIDEO (is_sound=true) ═══
- 🔴🔴 Never record non-speech sounds, neither as an item nor as a description in brackets: music, screaming, laughing, crying, sighing, coughing, applause, humming, groaning, knocking, doors, ringing phones, rain, cars, gunshots, noise. Ignore them completely.
- 🔴 What is recorded above the video is background speech only (not the dialogue of the main characters): a presenter on radio / TV / phone / loudspeaker, or people in a market, street, protest or crowd who talk, chant or object. Each one is its own item with its real timing and "is_sound": true.
- 🔴 In "translated" write what was actually said, translated (not a description that they are talking), starting with a short label of who speaks, then a colon: «المذيع: ...» or «ناس في السوق: ...». If it has several sentences keep them all in the same item separated by a comma or a full stop (an exception to the splitting rule). Maximum two short lines. If the background speech is unintelligible, skip it; never invent it; never repeat the same item while the speech continues.
- Songs with lyrics stay is_song as they are; instrumental music is ignored.
"""

    internal const val TERMS_EN = """
═══ EXPLAINING UNFAMILIAR TERMS (shown above the video) ═══
- When the speech contains something most Arabic viewers would not understand (a drug or treatment name, a disease or medical condition, an idiom or proverb in any language, a reference to a series, film, character, event, song or celebrity), add one extra item with the same timing as that sentence and "is_sound": true.
- original = the term as said. translated = «the term»: a simple explanation in the target dialect (a drug: what it is taken for; a disease: what it is in a few words; an idiom or proverb: the equivalent expression or its meaning; a reference: what it is and what it means here). Maximum two short lines.
- The sentence's own translation stays normal; the explanation is an extra item only. Explain only things that are really unfamiliar. If you are not sure of the meaning, do not explain and do not guess. No more than about one term per half minute.
"""

    internal const val SPEAKER_EN = """
═══ SPEAKER NAME ═══
- Add to every subtitle a field "speaker_name": the name of the person saying this sentence, written in Arabic and spelled identically for the same person everywhere.
- 🔴 If a character table is given, use the name exactly as written there when you recognise the person. Otherwise take it from the dialogue (a call, an introduction, a name on screen) or from a voice that was already named before.
- 🔴 If you are not 100% sure who speaks, write "" (empty). Never guess, never write "speaker 1", "man" or "woman". Names are for main characters only; minor or unknown voices get "". Never put the name inside "original" or "translated".
"""

    internal const val CTX_EN = """
═══ CONTEXT FROM THE IMMEDIATELY PRECEDING DIALOGUE (for understanding only; do not translate it again or repeat it) ═══
These are the last sentences translated before the current segment. Each line shows the translation, then the original text after "[أصلي]", with the speaker / addressee / absent-person genders that were set at the time:
{{PREV}}

Use this context to:
1. Work out who the characters are and how they relate (who talks to whom, who is being talked about).
2. Translate correctly (pronouns, names, tone). 🔴 It is for understanding only: never write a sentence that is not actually audible in the attached audio, and never continue the dialogue yourself even if the segment contains silence or music.
3. Keep every name spelled exactly as it appears in the context.
4. Keep the same addressee and topic_gender while the conversation continues without a clear change.
5. 🔴 Check old genders and pronouns: compare the original text of each previous sentence with the gender set for it. If one is clearly wrong (for example a masculine first-person pronoun was labelled female, or a Korean kinship title proves the opposite gender), report it in "prev_corrections": [{"original_snippet":"part of the old original text that identifies it exactly","gender":"male","addressee":"female","topic_gender":"none","translated":"the full corrected Arabic translation"}]. Only report an error you are sure about from clear linguistic evidence; otherwise leave prev_corrections as [].
"""

    internal const val HOLE_EN = """
═══ SHORT RE-REQUESTED SEGMENT (these instructions override everything above) ═══
- 🔴🔴 This segment was cut because it contains a loud sound, but that sound is most likely music, effects or noise, not speech. The "full coverage" and "faint speech" rules above do not apply here.
- 🔴🔴 Write only clear, intelligible human speech or singing that you really hear. If you are not 100% sure there is speech, answer {"subtitles":[]}: the empty answer is the correct one in most cases.
- No faint, no low_confidence and no is_sound items in this segment.
"""

    internal const val HOLE_NEAR_EN = """
═══ SHORT RE-REQUESTED SEGMENT: COMPLETE MISSING SPEECH (these instructions override everything above) ═══
- 🔴🔴 This segment is part of continuous speech: the sentences before or after it were already recorded and this part was missed. It most likely contains real human speech (maybe quiet, faint or under music).
- 🔴🔴 Listen closely and record every human word, even if quiet or unclear (faint=true and low_confidence=true are allowed). Never drop a sentence because its voice is low.
- Never invent speech you did not hear. Answer {"subtitles":[]} only if there is truly no human speech at all (only music or noise).
"""

    // ───────────────────────── (v1164) تفريغ أولًا ثم ترجمة بالسياق — في نفس الطلب ─────────────────────────

    internal const val TWO_STAGE_EN = """
═══ TWO STAGES IN THIS ONE REPLY (mandatory order) ═══
You work in two stages, in this exact order, inside the single JSON answer. The translation must come from reading, never straight from the sound.
STAGE 1 — "transcript" (written FIRST in the JSON): listen to the whole segment and write the complete dialogue exactly as heard, one entry per sentence or lyric line, each with start, end and original (the language actually spoken, native script). No translation in this stage. This is your working draft: if a word sounds odd, listen again and fix the reading HERE, before translating.
STAGE 2 — "subtitles" (written AFTER the transcript): now read the transcript you just wrote as one continuous conversation and translate it with full context: who talks to whom, what was said before and after, jokes, sarcasm, idioms, references, pronouns and genders. Translate the meaning of the whole exchange, not each sound on its own.
- 🔴 Each subtitle is exactly one transcript entry: same order, same count, same start, end and original. Never merge, drop, add or re-split entries in stage 2 (fix splitting in stage 1).
- 🔴 "translated" must follow from the transcript and the context, never from a fresh guess at the audio. If a line makes no sense in context, correct it in the transcript first, then translate the corrected line.
- 🔴🔴 No shifting: "translated" of entry k translates the original of entry k and nothing else. A translation that really belongs to the previous or the next entry (the translations slid one place) is the worst possible error. Before writing each translated, re-read that entry's own original, and check afterwards that no two neighbours swapped or shifted their meaning.
- The transcript is only a working draft and is not shown to anyone: keep each entry to start, end and original only, nothing else.
"""

    internal const val FAST_TWO_STAGE = """Work in two stages inside one JSON answer. STAGE 1 "transcript" (write it first): listen to the whole segment and write every spoken sentence exactly as heard, in the language actually spoken, with start and end (no translation yet). STAGE 2 "subtitles" (after it): read that transcript as one conversation and translate it with full context (who talks to whom, what came before, jokes, idioms, pronouns, gender) into the target dialect. Never translate straight from the sound. Each subtitle = one transcript entry (same order, count, start, end, original); fix any odd-sounding word in the transcript before translating it. No shifting: the translation of entry k translates the original of entry k only, never the previous or next entry; re-check this before answering."""

    private fun schema(): String {
        val spk = if (Extras.spkNames) ",\"speaker_name\":\"\"" else ""
        // (v1165) رد أقصر = أسرع: الحقول الفاضية/الافتراضية بتتشال (Parse.sub بيقراها بنفس القيم الافتراضية) وtranslated_en_pivot اتشال خالص
        return "Return JSON only, in exactly this shape, with no text outside it:\n" +
            "{\"transcript\":[{\"start\":0.0,\"end\":2.0,\"original\":\"...\"},...],\"subtitles\":[{\"start\":0.0,\"end\":2.0,\"original\":\"...\",\"translated\":\"...\",\"gender\":\"male\",\"addressee\":\"male\",\"topic_gender\":\"none\",\"emotion\":\"neutral\"$spk},...],\"prev_corrections\":[],\"detected_source_language\":\"...\"}\n" +
            "\"original\" holds the text in the language actually spoken. Always write start, end, original, translated, gender and addressee.\n" +
            "🔴 Speed: keep every entry as short as possible. Add these optional fields ONLY when they are not the default, and leave them out otherwise: people (array of names), places (array), is_song:true, low_confidence:true, overlap:true, speaker_tag, is_continuation:true, faint:true, is_sound:true. Do not write translated_en_pivot at all.\n"
    }

    private fun charTable(chars: List<Chr>): String {
        if (chars.isEmpty()) return ""
        val lines = chars.joinToString("\n") { "- ${it.name}: real gender = ${if (it.gender == "female") "female" else "male"}${if (it.role.isNotEmpty()) " — " + it.role else ""}" }
        return "\n═══ FIXED CHARACTER TABLE (the gender here overrides every other evidence) ═══\n$lines\n"
    }

    private fun glossBlock(c: Conf, gloss: List<Gloss>): String {
        val auto = gloss.joinToString("\n") { "- ${it.term}${if (it.note.isNotEmpty()) ": " + it.note else ""}" }
        val manual = c.manualGloss.trim()
        if (auto.isEmpty() && manual.isEmpty()) return ""
        return "\n═══ MANDATORY GLOSSARY ═══\nThese names and terms must be translated exactly as given next to them, every time they appear, without any variation:\n" +
            listOf(manual, auto).filter { it.isNotEmpty() }.joinToString("\n") + "\n"
    }

    private fun langLock(pb: PromptBuilder, c: Conf, strict: Boolean): String {
        val tgt = dialectEn(c.lang)
        var t = "\n═══ OUTPUT LANGUAGE (mandatory, the most important rule of the reply) ═══\n" +
            "- 🔴🔴 Every \"translated\" field must be written in $tgt, in Arabic letters only. Never leave a sentence in its source language, never write English, and never copy the original text into \"translated\", even for a very short sentence, a song, a name or a single word (names are written in Arabic letters).\n" +
            "- Only \"original\" is written in the spoken language. \"translated\" is never in the spoken language and never English.\n" +
            "- The target language is fixed ($tgt) whatever the audio language, the language of these instructions, or the language of earlier segments.\n"
        t += pb.dialectBlock(c.lang)
        if (strict) t += "- ⚠⚠ Your previous reply had sentences whose \"translated\" was not Arabic. Review every subtitle before replying and make sure each \"translated\" is Arabic in $tgt.\n"
        return t
    }

    /** برومبت الوضع 2: إنجليزي بالكامل (ما عدا قواعد اللهجة العربية ومصطلحات الأمثلة)، نفس JSON القوالب العربي فـ Parse.subs يقراه من غير تغيير */
    /** (v331) لغة الكلام الأصلية اتحدّدت من باتشات سابقة: نثبّتها عشان الباتش مايغيّرش اللغة لو كلمة غامضة (بس لو سمع لغة تانية واضحة يكتبها) */
    private fun srcLock(srcLang: String): String = if (srcLang.isBlank()) "" else
        "\n- 🔴 Spoken language: earlier segments of this same video were identified as $srcLang (the language name is written in Arabic). Unless you clearly hear a different language in this segment, hear and write the speech as $srcLang: when a word is ambiguous, choose the reading that is a real word of $srcLang with a meaning that fits the sentence; never switch language only because a word sounds similar, and never write random letters of another script for it.\n"

    fun english(pb: PromptBuilder, c: Conf, durSec: Double, prev: String, chars: List<Chr>, gloss: List<Gloss>,
                strict: Boolean = false, hole: Boolean = false, holeNear: Boolean = false, srcLang: String = ""): String {
        val sb = StringBuilder()
        sb.append(P("MAIN_EN", MAIN_EN).replace("{{TARGET}}", dialectEn(c.lang)).replace("{{STYLE}}", styleEn(c.style)))
        sb.append(schema())
        sb.append(P("TWO_STAGE_EN", TWO_STAGE_EN))   // (v1164) تفريغ ثم ترجمة بالسياق في نفس الرد
        sb.append(P("TIMING_EN", TIMING_EN)).append(P("GENDER_EN", GENDER_EN)).append(P("RULES_EN", RULES_EN)).append(P("QUALITY_EN", QUALITY_EN)).append(P("REVIEW_EN", REVIEW_EN))
        sb.append(charTable(chars)).append(glossBlock(c, gloss))
        if (Extras.spkNames && !hole) sb.append(P("SPEAKER_EN", SPEAKER_EN))
        if (!hole) sb.append(P("TERMS_EN", TERMS_EN))
        if (c.soundTags && !hole) sb.append(P("SOUND_EN", SOUND_EN))
        if (prev.isNotBlank() && !hole) sb.append(P("CTX_EN", CTX_EN).replace("{{PREV}}", prev))
        sb.append("\n\n⏱ Exact duration of this audio segment: ${dur(durSec)} seconds. Every start and end must be a number between 0.0 and ${dur(durSec)}, measured by real listening, not estimated.\n")
        sb.append("- If no speech is audible: {\"subtitles\":[]}\n- JSON only: no explanation, no introduction, no markdown.\n")
        sb.append(langLock(pb, c, strict)).append(srcLock(srcLang)).append(P("NO_INVENT_EN", NO_INVENT_EN))
        if (hole) sb.append(if (holeNear) P("HOLE_NEAR_EN", HOLE_NEAR_EN) else P("HOLE_EN", HOLE_EN))
        return sb.toString()
    }

    /**
     * (v1066) ⚡ برومبت الوضع السريع للباتشات الأولى: خفيف ورد مختصر (start/end/original/translated + اللغة بس).
     * من غير قالب طويل ولا أمثلة ولا سياق ولا شخصيات ولا حقول جنس/مخاطَب/emotion… — الرد الأقصر = أسرع أول ترجمة.
     * الجودة بتتظبط بعدين: الباتشات اللي بعده بالبرومبت الكامل + التنقيح/الضمائر في الخلفية.
     */
    fun fast(pb: PromptBuilder, c: Conf, durSec: Double, gloss: List<Gloss>, srcLang: String = "", strict: Boolean = false): String {
        val sb = StringBuilder()
        sb.append("You are a fast, accurate audio translator. This is a standalone audio segment; timestamps start at 0.0 at its beginning.\n\n")
        sb.append("0. " + P("FAST_TWO_STAGE", FAST_TWO_STAGE) + "\n")   // (v1164)
        sb.append("1. Listen and write every spoken sentence (singing too: one line per lyric line) in the transcript, in the language actually spoken, exactly as heard; each subtitle repeats it in \"original\".\n")
        sb.append("2. Translate each transcript sentence into ${dialectEn(c.lang)} (${styleEn(c.style)}), Arabic letters only, in \"translated\".\n")
        sb.append("3. One subtitle = one stretch of speech between two pauses, at most about 12 spoken words; split longer speech at the nearest breath or pause. Different speakers are different subtitles.\n")
        sb.append("4. start and end are seconds relative to this segment only, real measured values with one decimal (never rounded or evenly spaced).\n")
        sb.append("5. Ignore music, noise and other non-speech sounds; never invent speech that is not audible. If nothing is spoken: {\"subtitles\":[]}.\n")
        sb.append("6. Accuracy (v1151): write only words that really exist in the spoken language and match the sounds; never replace an unfamiliar word with a more common or English-sounding one, and never write English for non-English speech. Quiet, distant, TV/phone speech and short interjections are sentences too. Keep names, numbers and technical terms exactly as spoken, with one consistent spelling. If a word is unclear, write your closest phonetic reading.\n\n")
        sb.append("Return JSON only, no text outside it, exactly this shape:\n{\"transcript\":[{\"start\":0.0,\"end\":2.0,\"original\":\"...\"},...],\"subtitles\":[{\"start\":0.0,\"end\":2.0,\"original\":\"...\",\"translated\":\"...\"},...],\"detected_source_language\":\"...\"}\n")
        sb.append("detected_source_language: the spoken language written in Arabic, one or two words.\n")
        sb.append(glossBlock(c, gloss))
        sb.append("\n⏱ Exact duration of this audio: ${dur(durSec)} seconds; every start and end is between 0.0 and ${dur(durSec)}.\n")
        sb.append(langLock(pb, c, strict)).append(srcLock(srcLang))
        return sb.toString()
    }

    // ───────────────────────── الوضعين 3 و4: ترانسكريبشن بس ─────────────────────────

    internal const val TRANSCRIBE_MAIN = """You are a professional speech transcriber (verbatim, with exact timing). You do NOT translate.
This is a standalone audio segment; timestamps start at 0.0 relative to the beginning of this segment only.

═══ TASKS ═══
1. Listen and write down every spoken sentence exactly as said, in the language actually spoken (field "original"). Do not translate, summarise, correct the speaker's grammar or clean up what they said. Singing is transcribed too: split songs into separate lyric lines, one subtitle per line or musical phrase, each with its real start and end.
2. detected_source_language: the language actually spoken, written in Arabic, one or two words only (for example: يابانية، إنجليزية، كورية، صينية، فرنسية، إسبانية، عربية، تركية).
3. For each sentence fill: gender (the speaker: male / female), addressee (male / female / plural / unknown), topic_gender (gender of an absent third person being talked about: male / female / plural, or none), people (names of people explicitly mentioned), places (names of places explicitly mentioned), is_song, emotion (exactly one of: shout, surprise, cry, whisper, neutral; by tone of voice, not content), low_confidence, overlap and speaker_tag (several people talking at once: a different number for each, 1 for the clearest; otherwise ""), faint (quiet speech, whispers, far voices), is_continuation (true only on the first subtitle of the segment, only if it directly continues the last sentence of the preceding context).
   These fields matter: the sentences will be translated into Arabic later by someone who cannot hear the audio, so gender, addressee, topic_gender and names are what lets them choose the right Arabic forms.
4. Unclear, garbled or stuttered speech: listen again and write the closest reading that really matches the sound. If it stays unclear, write what you heard and set low_confidence=true. Never replace what was said with what the story would suggest.

"""

    internal const val TRANSCRIBE_RULES = """
═══ SPLITTING AND COMPLETENESS (mandatory) ═══
- 🔴 One subtitle = one stretch of continuous speech between two real pauses (a breath, a short silence, a change of tone, the end of a thought). When a speaker talks at length, cut at every breath or pause of about half a second or more, each part with its true start and end.
- 🔴 Hard limit: one subtitle holds at most about 12 spoken words. Longer continuous speech is split into consecutive subtitles at the nearest natural cut (breath, comma, end of a sub-thought), each with the timing of the part it covers. Shorter subtitles beat smoother ones.
- 🔴 Every sentence ending with a full stop, question mark, exclamation mark or ellipsis is its own subtitle with its own real timing.
- 🔴 Never merge the speech of two different speakers into one subtitle, even back to back. A question and its answer are two subtitles. If several people talk at once: one subtitle per speaker, overlap=true, a different speaker_tag for each.
- 🔴 Full coverage: write every spoken word from the first to the last second: loud or quiet, whispered, far away, from a TV / radio / phone / loudspeaker, short interjections, side comments, and speech over music or noise. Never summarise, shorten or merge sentences. Quiet speech gets faint=true; if only partly intelligible write what you understood and set low_confidence=true.
- Keep proper names, drug names, medical and scientific terms exactly as spoken, spelled correctly.
- Write numbers, dates and units the way they are spoken, in the script and punctuation of the spoken language. Mark a stutter or cut-off word once, never repeat it as a loop.
- Do not write sound descriptions (music, applause, laughter) as text, and no stock hallucinations (thanks for watching, subscribe) unless truly spoken.
- 🔴 Write the words in the everyday spoken register exactly as said. If the speech is Arabic, write the natural colloquial Arabic people actually speak today — never classical or old-fashioned bookish phrasing, and never "correct" the speaker into formal written Arabic.
"""   // (v1376) سطر الأسلوب العامي

    /** (v425) إدخالات جانبية بتظهر فوق الصورة: كلام الأجهزة/الخلفية + شرح المصطلحات + قصة أسماء الأفلام + التلميحات. بتطلع من الترانسكريبشن نفسه والترجمة بتحافظ عليها فوق. */
    internal const val ANNOTATE_EN = """
═══ SIDE ENTRIES SHOWN ABOVE THE PICTURE (is_sound=true) ═══
Besides the normal dialogue, add a few separate entries with "is_sound": true. They are displayed above the normal subtitles, so keep them rare, short and certain. Same JSON shape as every other entry (start/end as usual).
1. 🔴 Speech from a device or from the background: a TV, radio, phone speaker, microphone / public address, loudspeaker, intercom, announcer, or a crowd. Transcribe it word for word as its own entry (never inside the normal dialogue), with "is_sound": true and "speaker_tag" set to exactly one of: tv, radio, phone, mic, intercom, loudspeaker, crowd. Its start/end are the real timing of that speech.
2. 📖 Hard terms: when someone says a medical, scientific, engineering, legal or other specialised word or abbreviation that an ordinary viewer would not know, add one entry with the same start/end as that sentence, "is_sound": true, and "original" = "📖 <term>: <what it means, in plain words, max 14 words>". Never for common words; one entry per term.
3. 📖 Titles: when a film, series, book, game or song title is mentioned and you know it for sure, add "📖 <title>: <its story in less than one line, max 18 words>". If you are not sure what it is, skip it.
4. 💡 Hints: when a speaker is being sarcastic, ironic, joking with a hidden meaning, or alluding to something (a person, event, saying, culture), add "💡 <what is really meant, max 16 words>".
Rules for entries 2 to 4: they are explanations, so they are the only entries allowed to contain words that are not spoken; write them in English (they get translated later), put at most about 4 of them in one segment, never invent, never explain what is obvious, and never repeat a term already explained earlier in the context. Entries of type 1 are real speech and must be accurate and complete.
"""

    /** برومبت الترانسكريبشن (صوت ← نص أصلي + توقيت + جنس، من غير ترجمة). الرد: {"subtitles":[...],"detected_source_language":"..."} */
    fun transcribe(pb: PromptBuilder, c: Conf, durSec: Double, prev: String, chars: List<Chr>, gloss: List<Gloss>,
                   strict: Boolean = false, hole: Boolean = false, holeNear: Boolean = false, srcLang: String = "", notes: Boolean = false): String {
        val spk = if (Extras.spkNames) ",\"speaker_name\":\"\"" else ""
        val sb = StringBuilder(P("TRANSCRIBE_MAIN", TRANSCRIBE_MAIN))
        sb.append("Return JSON only, in exactly this shape, with no text outside it:\n")
        sb.append("{\"subtitles\":[{\"start\":0.0,\"end\":2.0,\"original\":\"...\",\"gender\":\"male\",\"addressee\":\"male\",\"topic_gender\":\"none\",\"people\":[],\"places\":[],\"is_song\":false,\"emotion\":\"neutral\",\"low_confidence\":false,\"overlap\":false,\"speaker_tag\":\"\",\"is_continuation\":false,\"faint\":false$spk},...],\"detected_source_language\":\"...\"}\n")
        sb.append("There is no \"translated\" field in this task.\n")
        sb.append(P("TIMING_EN", TIMING_EN)).append(P("GENDER_EN", GENDER_EN).substringBefore("- 🔴 Gendered vocabulary"))
        sb.append(P("TRANSCRIBE_RULES", TRANSCRIBE_RULES))
        sb.append(P("REVIEW_EN", REVIEW_EN))
        if (notes && !hole) sb.append(P("ANNOTATE_EN", ANNOTATE_EN))   // (v425)
        sb.append(charTable(chars))
        if (gloss.isNotEmpty() || c.manualGloss.isNotBlank()) {
            val g = gloss.joinToString("\n") { "- ${it.term}${if (it.note.isNotEmpty()) ": " + it.note else ""}" }
            sb.append("\n═══ NAMES AND TERMS THAT APPEAR IN THIS VIDEO (spell them this way when you hear them) ═══\n").append(listOf(c.manualGloss.trim(), g).filter { it.isNotEmpty() }.joinToString("\n")).append("\n")
        }
        if (Extras.spkNames && !hole) sb.append(P("SPEAKER_EN", SPEAKER_EN))
        if (prev.isNotBlank() && !hole) {
            sb.append("\n═══ CONTEXT FROM THE PRECEDING DIALOGUE (for understanding only; never repeat it) ═══\n").append(prev)
            sb.append("\nUse it only to keep names spelled the same way, to keep the addressee consistent, and to set is_continuation. Never write a sentence that is not audible in the attached audio.\n")
        }
        sb.append("\n\n⏱ Exact duration of this audio segment: ${dur(durSec)} seconds. Every start and end must be a number between 0.0 and ${dur(durSec)}, measured by real listening, not estimated.\n")
        sb.append("- If no speech is audible: {\"subtitles\":[]}\n- JSON only: no explanation, no introduction, no markdown.\n")
        sb.append(srcLock(srcLang)).append(P("NO_INVENT_EN", NO_INVENT_EN))
        if (strict) sb.append("- ⚠⚠ Your previous reply was incomplete or not valid JSON. Return every spoken sentence of the segment, as valid JSON in the exact shape above.\n")
        if (hole) sb.append(if (holeNear) P("HOLE_NEAR_EN", HOLE_NEAR_EN) else P("HOLE_EN", HOLE_EN))
        return sb.toString()
    }

    // ───────────────────────── الوضعين 3 و4: ترجمة احترافية لدفعة جمل منسوخة ─────────────────────────

    internal const val TRANSLATE_MAIN = """You are a senior professional translator and subtitler. You translate already-transcribed speech (you do not hear any audio) into {{TARGET}}, written in Arabic letters, as {{STYLE}}.
The sentences below are consecutive speech from one video, in order. Each one already has its fixed timing on screen, so the translation must stay faithful to its own sentence.

═══ HARD RULES ON STRUCTURE (the app breaks if you violate them) ═══
- 🔴🔴 Return exactly one entry for every input "idx", in the same order. Never skip an idx, never add one, never merge two sentences into one, never split one sentence into two, never move content from one idx to another.
- 🔴 Every entry must have a non-empty "translated", even for a one-word sentence, a name, an interjection or a half-garbled sentence (give your best reading of the meaning; if it is truly meaningless noise, transliterate it in Arabic letters). Never leave an entry empty and never answer with the original text.
- Keep each translation about as long as its sentence deserves (at most about 12-14 Arabic words). The screen timing is fixed, so no padding, no explanations, no notes, and no summarising either: every idea in the sentence must appear.

═══ HOW TO TRANSLATE ═══
- 🔴 Translate the meaning in context, not word by word. The sentences are one flowing conversation: a sentence may finish the previous one, answer it, or refer back to it. Read the neighbouring sentences (and the context blocks) before deciding the meaning, pronouns and tone.
- 🔴 Scientific, medical, anatomical, pharmaceutical, legal and technical terms stay exactly as they are: use the precise, correct, standard term, never a softer, nicer or different word. When the professional norm in Arabic is to keep the Latin or English term (drug names, disease names, abbreviations, lab values), keep it exactly as spoken, in its original letters. Numbers, units, doses and dates are carried over exactly.
- 🔴 Proverbs, idioms and popular sayings are never translated literally. Find the saying a native speaker of the target dialect would really use for the same meaning (for Egyptian Arabic: the matching Egyptian proverb or expression) and use it. If there is no real equivalent, express the meaning naturally in the target dialect.
- Slang, sarcasm, jokes and metaphors: carry over the effect and the tone (formal, ironic, angry, tender), not the words.
- Gender: use the speaker_gender, addressee_gender and topic_gender given for each sentence to choose correct Arabic verbs, pronouns and adjectives, and use the character table if provided. If speaker_gender is "unknown" (the transcript came from speech-to-text, which cannot hear gender), decide it from the context, names and the character table; if still unclear, prefer a neutral phrasing over guessing masculine. 🔴 Gendered vocabulary (body parts, clothing, some traits) must match the gender of the person the sentence describes; if you are unsure, rephrase neutrally instead of risking a word that belongs to the other gender.
- Names: write in Arabic letters, and spell the same name the same way as in the context and in the character table.
- Songs (is_song=true): translate the lyrics meaningfully line by line, naturally, not word by word.
- Rows with faint=true are quiet or background speech: translate them with the same care.
- 🔴 Translate only what was actually said: never add words or meanings that are not in the original, and never drop what is there (softening happens only when the requested style is family-friendly). Do not invent, do not censor beyond what the register asks for.
"""

    /** (v425) قواعد الإدخالات الجانبية (is_sound) في الترجمة: الشرح والكلام الخارجي بيتترجموا ويفضلوا فوق، والحوار العادي تحت */
    internal const val TRANSLATE_NOTES = """
═══ SIDE ENTRIES (items with "is_sound": true) — they are shown ABOVE the picture, separate from the dialogue ═══
- An item whose original starts with 📖 or 💡 is an explanatory note, not speech. Translate it as one short helpful line (at most about 14 Arabic words) in the target language and keep its leading emoji. For 📖 keep the shape "<term>: <meaning>": the term in the form an Arabic reader knows (Arabic letters, or the Latin term when that is the professional norm), then a colon, then the meaning. For 💡 write what is really meant, plainly. Never add information that is not in the note.
- An item with a speaker_tag of tv, radio, phone, mic, intercom, loudspeaker or crowd is speech coming from a device or the background. Translate the speech normally and start the translation with the Arabic source label and a colon: tv = «التلفزيون:» (or «المذيع:» if it is an announcer), radio = «الراديو:», phone = «التليفون:», mic = «الميكروفون:», intercom = «الإنتركوم:», loudspeaker = «مكبّر الصوت:», crowd = «الناس:».
- Every other item is normal dialogue and is translated as described above. Side entries still count: return one entry for each idx.
"""

    /**
     * دفعة جمل للترجمة. [items] = جمل الدفعة بالترتيب (idx = رقمها من 0 جوه الدفعة)، [before] = آخر جمل اتترجمت قبلها (سياق + ثبات مصطلحات)،
     * [after] = جمل جاية بنصها الأصلي بس (سياق).
     */
    fun translate(pb: PromptBuilder, c: Conf, items: List<Sub>, before: List<Sub>, after: List<Sub>, chars: List<Chr>, gloss: List<Gloss>, strict: Boolean = false): String {
        val tgt = dialectEn(c.lang)
        val sb = StringBuilder(P("TRANSLATE_MAIN", TRANSLATE_MAIN).replace("{{TARGET}}", tgt).replace("{{STYLE}}", styleEn(c.style)))
        sb.append(charTable(chars)).append(glossBlock(c, gloss))
        if (items.any { it.isSound }) sb.append(P("TRANSLATE_NOTES", TRANSLATE_NOTES))   // (v425)
        if (before.isNotEmpty()) {
            sb.append("\n═══ ALREADY TRANSCRIBED AND TRANSLATED JUST BEFORE THIS BATCH (earlier transcript with its translation: context and terminology consistency; do not translate again) ═══\n")
            before.takeLast(20).forEach { s ->
                sb.append("- ").append(s.original.replace('\n', ' '))
                if (s.translated.isNotBlank()) sb.append("  ⇒  ").append(s.translated.replace('\n', ' '))
                sb.append('\n')
            }
        }
        if (after.isNotEmpty()) {
            sb.append("\n═══ WHAT COMES RIGHT AFTER THIS BATCH (original text only, for context; do not translate) ═══\n")
            after.take(6).forEach { sb.append("- ").append(it.original.replace('\n', ' ')).append('\n') }
        }
        sb.append("\n═══ SENTENCES TO TRANSLATE (").append(items.size).append(" sentences, idx 0 to ").append(items.size - 1).append(") ═══\n")
        sb.append(itemsJson(items).toString()).append("\n")
        sb.append("\nReturn JSON only, with exactly ").append(items.size).append(" entries, no text outside it:\n")
        sb.append("{\"translations\":[{\"idx\":0,\"translated\":\"...\"},{\"idx\":1,\"translated\":\"...\"}]}\n")
        sb.append(langLock(pb, c, false))
        if (strict) sb.append("- ⚠⚠ Your previous reply was missing sentences or had empty / non-Arabic entries. This time return all ").append(items.size).append(" idx values, each with a non-empty Arabic translation.\n")
        return sb.toString()
    }

    // ───────────────────────── (v219) الوضع 4: ترجمة سياقية بعد ما النص كله اتنسخ ─────────────────────────

    internal const val CONTEXT_RULES = """
═══ WHOLE-VIDEO CONTEXT (this is what makes this task different) ═══
- 🔴🔴 You are given the COMPLETE transcript of the video (or a very large part of it) in order, before the sentences you must translate. Read all of it first. Understand the whole story: who the people are, how they relate to each other, who is speaking to whom, what is happening, what was said earlier that explains what is said later, the tone of each scene.
- Translate realistically, the way a native speaker would naturally say it in that situation, using the meaning of the WHOLE conversation, never a piece-by-piece or sentence-by-sentence rendering. A line that is ambiguous alone must be resolved by what comes before and after it anywhere in the transcript.
- 🔴 Pronouns and gender: decide who every "he/she/you/they/it/this/that" refers to from the full context, and write the correct Arabic pronoun, verb form and adjective for that person (masculine/feminine, singular/dual/plural, formal/informal "you"). If the speaker_gender / addressee_gender / topic_gender fields of a sentence contradict what the full context clearly shows, trust the full context.
- Keep every name, nickname, title, relationship word (father, boss, sir, darling…) and recurring term translated the same way everywhere. Keep the register of each character consistent from the first line to the last.
- Callbacks, running jokes, sarcasm and references to earlier events must keep their link to the earlier lines in the translation.
- Translate ONLY the sentences listed under "SENTENCES TO TRANSLATE". The transcript above is for understanding only: never translate, return or repeat any line from it that is not in that list.
"""

    /**
     * (v219) ترجمة سياقية لجزء من الجمل: [all] = النص الأصلي الكامل (أو نافذة كبيرة منه) كسياق، [ctxFrom] = ترتيب أول جملة فيه في الفيديو كله،
     * [refs] = ترتيب كل جملة من [items] في الفيديو كله (0-based)، [before] = آخر جمل اتترجمت في الأجزاء اللي قبل (ثبات المصطلحات والضمائر).
     */
    fun contextual(pb: PromptBuilder, c: Conf, all: List<Sub>, ctxFrom: Int, refs: List<Int>, items: List<Sub>, before: List<Sub>, chars: List<Chr>, gloss: List<Gloss>, part: Int, parts: Int, strict: Boolean = false, beforeMax: Int = 20): String {
        val tgt = dialectEn(c.lang)
        val main = P("TRANSLATE_MAIN", TRANSLATE_MAIN).replace("{{TARGET}}", tgt).replace("{{STYLE}}", styleEn(c.style))
            .replace("The sentences below are consecutive speech from one video, in order.", "The transcript and the sentences below are speech from one video, in order.")
        val sb = StringBuilder(main).append(P("CONTEXT_RULES", CONTEXT_RULES))
        if (items.any { it.isSound }) sb.append(P("TRANSLATE_NOTES", TRANSLATE_NOTES))   // (v425)
        sb.append(charTable(chars)).append(glossBlock(c, gloss))
        sb.append("\n═══ FULL TRANSCRIPT OF THE VIDEO, FOR UNDERSTANDING ONLY (line numbers are #N) ═══\n")
        all.forEachIndexed { k, s ->
            sb.append('#').append(ctxFrom + k + 1).append(" [").append(String.format(java.util.Locale.US, "%d:%02d", (s.start / 60).toInt(), (s.start % 60).toInt())).append("] ")
            if (s.speakerName.isNotEmpty()) sb.append('[').append(s.speakerName).append("] ")
            else if (s.speakerTag.isNotEmpty()) sb.append('[').append(s.speakerTag).append("] ")
            sb.append(s.original.replace('\n', ' ')).append('\n')
        }
        if (before.isNotEmpty()) {
            sb.append("\n═══ ALREADY TRANSLATED IN EARLIER PARTS (keep names, terms and pronoun choices consistent with these; do not translate again) ═══\n")
            before.takeLast(beforeMax).forEach { s -> sb.append("- ").append(s.original.replace('\n', ' ')).append("  ⇒  ").append(s.translated.replace('\n', ' ')).append('\n') }
        }
        sb.append("\n═══ SENTENCES TO TRANSLATE (part ").append(part).append(" of ").append(parts).append(": ").append(items.size).append(" sentences, idx 0 to ").append(items.size - 1).append("; \"ref\" = their line number #N in the transcript above) ═══\n")
        val arr = itemsJson(items)
        for (k in 0 until arr.length()) arr.getJSONObject(k).put("ref", refs.getOrElse(k) { 0 } + 1).put("time", String.format(java.util.Locale.US, "%d:%02d", (items[k].start / 60).toInt(), (items[k].start % 60).toInt()))
        sb.append(arr.toString()).append("\n")
        sb.append("\nReturn JSON only, with exactly ").append(items.size).append(" entries, no text outside it:\n")
        sb.append("{\"translations\":[{\"idx\":0,\"translated\":\"...\"},{\"idx\":1,\"translated\":\"...\"}]}\n")
        sb.append(langLock(pb, c, false))
        if (strict) sb.append("- ⚠⚠ Your previous reply was missing sentences or had empty / non-Arabic entries. This time return all ").append(items.size).append(" idx values, each with a non-empty Arabic translation.\n")
        return sb.toString()
    }

    /** الجمل كـ JSON للبرومبت: idx + النص الأصلي + أجناس المتكلم/المخاطَب/الغايب + علامات */
    fun itemsJson(items: List<Sub>): JSONArray {
        val a = JSONArray()
        items.forEachIndexed { i, s ->
            val o = JSONObject().put("idx", i).put("original", s.original)
                .put("speaker_gender", when (s.gender) { "female" -> "female"; "unknown" -> "unknown"; else -> "male" })
                .put("addressee_gender", s.addressee).put("topic_gender", s.topicGender)
            if (s.speakerTag.isNotEmpty()) o.put("speaker_tag", s.speakerTag)
            if (s.speakerName.isNotEmpty()) o.put("speaker_name", s.speakerName)
            if (s.isSong) o.put("is_song", true)
            if (s.isSound) o.put("is_sound", true)   // (v425)
            if (s.faint) o.put("faint", true)
            if (s.people.isNotEmpty()) o.put("people", JSONArray(s.people))
            a.put(o)
        }
        return a
    }
}

/** قراءة ردود الترانسكريبشن والترجمة للوضعين 3 و4 */
object TParse {
    /**
     * رد الترانسكريبشن ← جمل بـ translated فاضي (لسه متترجمتش). نفس تصحيحات Parse.subs (توقيت مطلق/نسبي، قص آخر المقطع، مدة للجملة بدون end).
     * [off] = بداية المقطع في الفيديو، [maxEnd] = مدة المقطع.
     */
    fun transcript(j: JSONObject, off: Double, maxEnd: Double): List<Sub> {
        val arr = j.optJSONArray("subtitles") ?: return emptyList()
        val fixed = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val cp = JSONObject(o.toString())
            // Parse.subs بتعتمد على translated في الفلترة والمدة: نحط الأصل مؤقتًا ونفضّيه بعد القراءة
            if (cp.optString("translated").isEmpty()) cp.put("translated", cp.optString("original").ifEmpty { cp.optString("text") })
            fixed.put(cp)
        }
        return Parse.subs(JSONObject().put("subtitles", fixed), off, maxEnd).map { it.copy(translated = "") }
    }

    /** idx ← (الترجمة، البيفوت). المفقود أو الفاضي مش بيدخل الخريطة. لو الموديل نسي idx والعدد مطابق بنقراهم بالترتيب. */
    fun translations(j: JSONObject, n: Int): Map<Int, Pair<String, String>> {
        val arr = j.optJSONArray("translations") ?: j.optJSONArray("subtitles") ?: return emptyMap()
        val out = LinkedHashMap<Int, Pair<String, String>>()
        val positional = arr.length() == n && (0 until arr.length()).none { arr.optJSONObject(it)?.has("idx") == true }
        for (p in 0 until arr.length()) {
            val o = arr.optJSONObject(p) ?: continue
            val idx = if (positional) p else if (o.has("idx")) o.optInt("idx", -1) else -1
            if (idx !in 0 until n || out.containsKey(idx)) continue
            val tr = o.optString("translated").ifEmpty { o.optString("translation") }.trim()
            if (tr.isEmpty()) continue
            out[idx] = tr to o.optString("translated_en_pivot").trim()
        }
        return out
    }

    /** أرقام الجمل اللي ما رجعتش (أو رجعت فاضية) من دفعة حجمها n */
    fun missing(got: Map<Int, Pair<String, String>>, n: Int): List<Int> = (0 until n).filter { !got.containsKey(it) }
}

object EnginePrompts {
    const val REFINE = """أنت مراجع ترجمة محترف. دي جمل فيلم/مسلسل/فيديو بالترتيب. الترجمة الحالية (translated) اتعملت على مقاطع صوتية منفصلة، كل مقطع حوالي دقيقة اتترجم لوحده من غير ما يشوف اللي قبله واللي بعده كويس — يعني غالبًا فيها جمل اتترجمت حرفيًا أو بمعنى الكلمة لوحدها، ولما الجملة تتقرا وسط اللي حواليها معناها الحقيقي بيبقى مختلف.
لكل جملة: i = رقمها، original = الأصل، en = نقل إنجليزي حرفي (لو موجود)، translated = الترجمة الحالية، speaker = جنس المتكلم، to = المخاطَب، gap = ثواني الصمت قبلها (فجوة كبيرة غالبًا = مشهد أو موضوع جديد).
{{ROSTER}}
الجمل:
{{ARR}}

طريقة الشغل: اقرا كل جملة مع 4-5 جمل قبلها وبعدها كأنك بتتفرج على المشهد، واسأل نفسك: هل الترجمة الحالية بتوصّل اللي المتكلم يقصده فعلًا هنا؟ صحّح الجملة لما تلاقي:
1) ترجمة حرفية معناها بيتغيّر مع السياق: تعبير اصطلاحي، سخرية، تلميح، مجاز، سؤال بلاغي، شتيمة أو مجاملة بتتقال بمعنى غير معناها الحرفي، أو رد على جملة سابقة.
2) فاعل أو مفعول أو ضمير محذوف في الأصل واتفهم غلط، أو مرجع الضمير (هو/هي/ده) مش هو اللي في المشهد.
3) جملة مكمّلة لجملة قبلها أو بعدها (اتقطعت بين مقطعين) وترجمتها مش متصلة بيها.
4) اسم أو مصطلح أو لقب متترجم بأشكال مختلفة، أو جنس/ضمير غلط، أو جملة مش مفهومة، أو بتتناقض مع اللي حواليها.
5) 🔴 ترحيل: ترجمة الجملة i هي في الحقيقة ترجمة original الجملة اللي قبلها أو اللي بعدها (الترجمات اتزحلقت مكان بعض). قارن كل translated بـoriginal بتاعه هو، ورجّع كل جملة لترجمة أصلها بالظبط — حتى لو الترحيل في جملة أو اتنين بس.
القواعد:
- حافظ على لهجة {{LANG}} وأسلوب {{STYLE}}، وخلّي الجملة قصيرة ومناسبة للعرض كترجمة (قد الأصلية تقريبًا).
- ماتغيّرش جملة سليمة ولا تحسّن أسلوب بس. التصحيح لازم يبقى لمعنى أدق أو أوضح من السياق.
- ممنوع تضيف أو تحذف أو تدمج جمل، والتوقيت مش بتاعك.
رجّع JSON فقط: {"corrections":[{"i":12,"why":"السبب في كلمتين تلاتة","translated":"النص المصحح الكامل للجملة"}]} — الجمل السليمة ماتتحطش. لو كله سليم: {"corrections":[]}"""
}

/** (v1519) خطة الفصل W2: كتالوج برومبتات جيميناي لشاشة البرومبتات — اتنقل من Prompts.kt؛ الشاشة بتقراه من عقد المحرك */
object EngGemCatalog {
    val langs = listOf("مصري", "فصحى")
    val styles = listOf("حرفي", "عائلي")
    private val caseTitle = linkedMapOf(
        "first" to "أول باتش (لغة الصوت لسه مش معروفة)",
        "ja" to "لو الصوت ياباني",
        "en" to "لو الصوت إنجليزي",
        "other" to "لو لغة تانية (كورية · صينية · …)")

    /** القوالب الأربعة (حسب لغة الصوت) للهجة + أسلوب معيّنين. [read] = قارئ assets الأصلي (من غير تعديلات) */
    fun templates(read: (String) -> String, lang: String, style: String): List<PEntry> {
        val pb = PromptBuilder(read)
        return caseTitle.map { (case, title) ->
            val id = pb.idFor(lang, style, case)
            PEntry("prompts/$id.txt", title, "قالب $lang · $style", listOf("{{DUR}}", "§ROSTER§", "{{CTX}}")) { pb.readAssetOrPack("prompts/$id.txt") }
        }
    }

    private fun mp(name: String, title: String, note: String, req: List<String>, d: () -> String) = PEntry("mp:$name", title, note, req, d)
    private fun blk(name: String, title: String, note: String, d: () -> String) = PEntry("blk:$name", title, note, emptyList(), d)
    private fun asset(read: (String) -> String, file: String, title: String, note: String, req: List<String>) =
        PEntry("prompts/$file", title, note, req) { read("prompts/$file") }

    fun groups(read: (String) -> String): List<PGroup> = listOf(
        PGroup("🧱 البلوكات اللي بتتضاف على كل قالب", "بتتحط بعد القالب الأساسي في وضع المفاتيح 1 (وبتتضاف للقوالب كلها).", listOf(
            blk("SPLIT_BLOCK", "تقسيم الجمل عند الوقفات", "") { PromptBuilder.SPLIT_BLOCK },
            blk("EXTRA_BLOCK", "التغطية الكاملة · الصوت الخافت · فصل المتحدثين · جودة الترجمة · المراجعة", "") { PromptBuilder.EXTRA_BLOCK },
            blk("SPEAKER_NAME_BLOCK", "اسم المتكلم", "بيتضاف لما «اسم المتكلم» شغّال") { PromptBuilder.SPEAKER_NAME_BLOCK },
            blk("TERM_BLOCK", "شرح المصطلحات الغريبة", "") { PromptBuilder.TERM_BLOCK },
            blk("SOUND_BLOCK", "الأصوات الخلفية (is_sound)", "بيتضاف لما «التقاط الأصوات الخلفية» شغّال") { PromptBuilder.SOUND_BLOCK },
            blk("NO_INVENT_BLOCK", "ممنوع الاختلاق", "") { PromptBuilder.NO_INVENT_BLOCK },
            blk("HOLE_BLOCK", "إعادة طلب مقطع قصير (ثغرة)", "") { PromptBuilder.HOLE_BLOCK },
            blk("HOLE_NEAR_BLOCK", "إعادة طلب مقطع قصير جنب كلام", "") { PromptBuilder.HOLE_NEAR_BLOCK })),
        PGroup("🌐 الوضع 2 — برومبت إنجليزي كامل (صوت ← ترجمة)", "بيتبعت في وضع المفاتيح 2. بيتركّب من القطع دي بالترتيب.", listOf(
            mp("MAIN_EN", "الأساسي (المهام)", "", listOf("{{TARGET}}", "{{STYLE}}")) { ModePrompts.MAIN_EN },
            mp("TWO_STAGE_EN", "تفريغ ثم ترجمة بالسياق (في نفس الرد)", "بيتحط بعد شكل الرد مباشرة — الترتيب: transcript الأول وبعدين subtitles", emptyList()) { ModePrompts.TWO_STAGE_EN },
            mp("FAST_TWO_STAGE", "الوضع السريع — تفريغ ثم ترجمة بالسياق", "سطر 0 في برومبت الوضع السريع", emptyList()) { ModePrompts.FAST_TWO_STAGE },
            mp("TIMING_EN", "قواعد التوقيت", "", emptyList()) { ModePrompts.TIMING_EN },
            mp("GENDER_EN", "قواعد الجنس والمخاطَب", "", emptyList()) { ModePrompts.GENDER_EN },
            mp("RULES_EN", "التقسيم والتغطية", "", emptyList()) { ModePrompts.RULES_EN },
            mp("QUALITY_EN", "جودة الترجمة", "", emptyList()) { ModePrompts.QUALITY_EN },
            mp("REVIEW_EN", "المراجعة قبل الرد", "بيتستخدم كمان في برومبت التفريغ (وضع 3/4)", emptyList()) { ModePrompts.REVIEW_EN },
            mp("NO_INVENT_EN", "ممنوع الاختلاق", "بيتستخدم كمان في برومبت التفريغ", emptyList()) { ModePrompts.NO_INVENT_EN },
            mp("SOUND_EN", "الأصوات الخلفية", "", emptyList()) { ModePrompts.SOUND_EN },
            mp("TERMS_EN", "شرح المصطلحات", "", emptyList()) { ModePrompts.TERMS_EN },
            mp("SPEAKER_EN", "اسم المتكلم", "بيتستخدم كمان في برومبت التفريغ", emptyList()) { ModePrompts.SPEAKER_EN },
            mp("CTX_EN", "سياق الحوار السابق", "", listOf("{{PREV}}")) { ModePrompts.CTX_EN },
            mp("HOLE_EN", "إعادة طلب مقطع قصير (ثغرة)", "بيتستخدم كمان في التفريغ", emptyList()) { ModePrompts.HOLE_EN },
            mp("HOLE_NEAR_EN", "إعادة طلب مقطع قصير جنب كلام", "بيتستخدم كمان في التفريغ", emptyList()) { ModePrompts.HOLE_NEAR_EN })),
        PGroup("📝 الوضعين 3 و4 — تفريغ ثم ترجمة (والأوفلاين)", "التفريغ: صوت ← نص أصلي. الترجمة: نص ← عربي (دفعات في وضع 3، وبالسياق الكامل في وضع 4 والأوفلاين).", listOf(
            mp("TRANSCRIBE_MAIN", "التفريغ — الأساسي", "", emptyList()) { ModePrompts.TRANSCRIBE_MAIN },
            mp("TRANSCRIBE_RULES", "التفريغ — التقسيم والتغطية", "", emptyList()) { ModePrompts.TRANSCRIBE_RULES },
            mp("TRANSLATE_MAIN", "الترجمة — الأساسي", "بيتستخدم في وضع 3 و4", listOf("{{TARGET}}", "{{STYLE}}")) { ModePrompts.TRANSLATE_MAIN },
            mp("CONTEXT_RULES", "الترجمة السياقية (وضع 4 والأوفلاين)", "", emptyList()) { ModePrompts.CONTEXT_RULES })),
        PGroup("🛠 المهام الجانبية", "اللي بيشتغل بعد الباتشات: التنقيح · الشخصيات · الضمائر · قالب البرومبت.", listOf(
            PEntry("eng:refine", "التنقيح (الجزئي والنهائي)", "مراجعة الترجمة بالسياق. الأماكن: {{ARR}} الجمل · {{ROSTER}} الشخصيات · {{LANG}} · {{STYLE}}", listOf("{{ARR}}")) { EnginePrompts.REFINE },
            asset(read, "analyze_chars.txt", "تحليل الشخصيات", "الجدول التلقائي للشخصيات والمصطلحات", listOf("§DIALOGUE§")),
            asset(read, "pronoun_fix.txt", "تصحيح الضمائر", "", listOf("§TABLE§", "§LIST§")),
            asset(read, "tpl_translate.txt", "ترجمة قالب البرومبت للغات التانية", "وضع 1 بس", listOf("§LANG§", "§TEXT§")),
            asset(read, "ctx.txt", "سياق الباتش السابق (قوالب وضع 1)", "", listOf("§PREV§")),
            asset(read, "roster_base.txt", "قاعدة المفردات المرتبطة بالجنس", "بتتحط قبل جدول الشخصيات", emptyList()),
            asset(read, "roster_chars.txt", "جدول الشخصيات الثابت", "", listOf("{{LINES}}")),
            asset(read, "roster_gloss.txt", "المصطلحات الثابتة", "لازم يفضل فيه السطر «- §T§: §NOTE§» زي ما هو", listOf("- §T§: §NOTE§"))))
    )
}
