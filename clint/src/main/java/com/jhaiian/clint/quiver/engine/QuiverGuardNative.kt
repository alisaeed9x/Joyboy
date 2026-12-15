package com.jhaiian.clint.quiver.engine

// (v2020) كان internal — والتطبيق (موديول app) محتاج يوصّله عشان يحطّ محمّل NativeLibs، فبقى عام
object QuiverGuardNative {

    /**
     * (v2018 — تصغير الـAPK) مكتبة adblockrust بقت برّه الـAPK وبتتنزّل أول تشغيل (NativeLibs).
     * التطبيق بيحط هنا المحمّل بتاعه (`NativeLibs.use("adblockrust")`)؛ لو null بنرجع للطريقة القديمة.
     * مفيش `init` بيتحمّل تلقائي: أول لمسة للمكتبة قبل ما تنزّل مكانتش تكسر أي حاجة، بنرجّع false بس.
     */
    @Volatile var loader: (() -> Boolean)? = null

    @Volatile private var ready = false

    /** true لو المكتبة النيتف محمّلة. بتعيد المحاولة كل مرة لحد ما تنجح (التنزيل ممكن يخلص بعد أول لمسة) */
    fun isReady(): Boolean {
        if (ready) return true
        val ok = try {
            val l = loader
            if (l != null) l() else { System.loadLibrary("adblockrust"); true }
        } catch (_: Throwable) { false }
        if (ok) ready = true
        return ok
    }

    @JvmStatic
    external fun nativeNewFilterSetBuilder(): Long

    @JvmStatic
    external fun nativeAddFilterListRules(builderHandle: Long, rules: String, trusted: Boolean): String

    @JvmStatic
    external fun nativeDestroyFilterSetBuilder(builderHandle: Long)

    @JvmStatic
    external fun nativeFinalizeEngine(builderHandle: Long, outputPath: String): String

    @JvmStatic
    external fun nativeLoadEngine(path: String): Long

    @JvmStatic
    external fun nativeDestroyEngine(handle: Long)

    @JvmStatic
    external fun nativeCheckNetworkRequest(
        handle: Long,
        url: String,
        sourceUrl: String,
        requestType: String,
        method: String,
    ): String

    @JvmStatic
    external fun nativeUrlCosmeticResources(handle: Long, url: String): String

    @JvmStatic
    external fun nativeScriptletScript(handle: Long, url: String): String

    @JvmStatic
    external fun nativeHiddenClassIdSelectors(
        handle: Long,
        classesJson: String,
        idsJson: String,
        exceptionsJson: String,
    ): String
}
