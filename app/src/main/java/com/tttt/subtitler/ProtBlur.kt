package com.tttt.subtitler

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.widget.ImageView

/**
 * (v2121 — طلب علي) 🌫 عرض المحتوى المحمي: بلور على الصورة + اسم «🔒 محتوى محمي» + طلب الرقم السري (VaultPin) قبل أي فتح.
 * الإعداد `prot_blur` (افتراضي شغّال): لو مقفول المحمي بيتخبّى خالص زي v2118. جوه المشغّل مفيش بلور (قرار علي).
 * أندرويد 12+ (SDK 31): بلور حقيقي بـRenderEffect. أقدم: بديل — مربعات كبيرة (موزاييك) لو عندنا Bitmap، وإلا مفيش صورة خالص (بلاطة 🔒).
 * مفيش تسريب: الاسم الحقيقي مابيتعرضش ولا بيدخل في البحث قبل الرقم السري.
 */
object ProtBlur {
    const val LABEL = "🔒 محتوى محمي"

    fun on(): Boolean = try { Protected.on() && Cfg.bool("prot_blur", true) } catch (_: Throwable) { false }

    /** true = العنصر ده محمي ولازم يتعرض مطموس + يتفتح بالرقم السري */
    fun masked(title: String, url: String, uri: String, id: String = ""): Boolean = on() && Protected.check(title, url, uri, id)

    val canBlur: Boolean get() = Build.VERSION.SDK_INT >= 31

    /** بلور على الصورة (أندرويد 12+). على الأقدم مابيعملش حاجة — استخدم mosaic أو سيب الصورة فاضية */
    fun obscure(iv: ImageView) {
        try { if (Build.VERSION.SDK_INT >= 31) iv.setRenderEffect(RenderEffect.createBlurEffect(30f, 30f, Shader.TileMode.CLAMP)) } catch (_: Throwable) {}
    }

    /** بيشيل البلور (الصفوف بتتعاد استخدامها: لازم عنصر عادي مايرثش بلور عنصر محمي) */
    fun clear(iv: ImageView) { try { if (Build.VERSION.SDK_INT >= 31) iv.setRenderEffect(null) } catch (_: Throwable) {} }

    /** البديل للأقدم: موزاييك (الصورة بتتصغّر لـ10 بكسل عرض وبتتكبّر من غير تنعيم). null لو الصورة مش مناسبة */
    fun mosaic(b: Bitmap): Bitmap? = try {
        val w = 10; val h = (b.height * (w.toFloat() / b.width.coerceAtLeast(1))).toInt().coerceAtLeast(2)
        val src = if (Build.VERSION.SDK_INT >= 26 && b.config == Bitmap.Config.HARDWARE) (b.copy(Bitmap.Config.ARGB_8888, false) ?: return null) else b
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        Bitmap.createScaledBitmap(small, w * 24, h * 24, false)
    } catch (_: Throwable) { null }

    /** نفّذ f بعد الرقم السري الصح (VaultPin: أول مرة بيطلب تحديد رقم) */
    fun gate(act: Activity, f: () -> Unit) {
        try { VaultPin.open(act) { try { f() } catch (e: Throwable) { LogStore.err("protblur:run", e) } } } catch (e: Throwable) { LogStore.err("protblur:gate", e) }
    }
}
