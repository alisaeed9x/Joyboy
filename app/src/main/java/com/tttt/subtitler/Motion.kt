package com.tttt.subtitler

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.AnimationSet
import android.view.animation.DecelerateInterpolator
import android.view.animation.LayoutAnimationController
import android.view.animation.TranslateAnimation
import android.view.animation.PathInterpolator
import java.util.WeakHashMap
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

/**
 * (v312) أنيميشنز مركزية خفيفة: كلها قصيرة (≤ 300ms) وبتتبع «مقياس مدة الأنيميشن» بتاع النظام
 * (لو المستخدم قفله من خيارات المطوّر بتتنفّذ فورًا من غير حركة).
 */
object Motion {
    private fun dp(v: View, n: Float): Float = n * v.resources.displayMetrics.density
    private fun ease(def: android.view.animation.Interpolator): android.view.animation.Interpolator = if (MtGlass.on()) MtGlass.EMPHASIZED_DECELERATE else def

    /** (v445) ظهور القوايم المنسدلة: فيد + تكبير خفيف + انزلاق ناحية الزرار */
    fun popIn(v: View, up: Boolean) {
        v.animate().cancel()
        v.alpha = 0f; v.scaleX = 0.86f; v.scaleY = 0.86f; v.translationY = dp(v, if (up) 14f else -14f)   // (v2037) ارتداد موحّد
        v.animate().setStartDelay(0L).alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(Skins.dur(320L)).setInterpolator(BOUNCE).start()
    }

    /** نطّة: العنصر بيكبر من حجم أصغر بارتداد خفيف (اختيار chip، ظهور زرار عائم، تبديل سويتش) */
    fun pop(v: View, from: Float = 0.8f) {
        if (MtGlass.on()) { MtGlass.pop(v, minOf(from, 0.97f), 1f + (1f - from) * 0.5f); return }   // (v893) دفعة MeeTube
        v.animate().cancel()
        v.scaleX = from; v.scaleY = from
        v.animate().setStartDelay(0L).scaleX(1f).scaleY(1f).setDuration(Skins.dur(280L)).setInterpolator(Skins.interp(2.6f)).start()
    }

    private val springs = WeakHashMap<View, HashMap<DynamicAnimation.ViewProperty, SpringAnimation>>()

    /** (v1247) سبرينج فيزيائي (androidx.dynamicanimation الموجودة أصلًا في المشروع): بيبدأ بسرعة الحركة الحالية فمفيش قفزة سرعة لو الحركة اتقطعت، وبيستقر ناعم (damping قريب من الحرج: من غير ارتداد ظاهر). لو الحركات مقفولة من النظام بيحط القيمة فورًا */
    fun spring(v: View, prop: DynamicAnimation.ViewProperty, to: Float, stiffness: Float = 380f, damping: Float = 0.9f) {
        try {
            if (Skins.dur(100L) <= 0L) { cancelSprings(v); prop.setValue(v, to); return }
            val m = springs.getOrPut(v) { HashMap() }
            val s = m.getOrPut(prop) { SpringAnimation(v, prop).apply { spring = SpringForce(to) } }
            s.spring.setFinalPosition(to).setStiffness(stiffness).setDampingRatio(damping)
            s.start()
        } catch (e: Throwable) { try { prop.setValue(v, to) } catch (_: Throwable) {} }
    }
    fun cancelSprings(v: View) { try { springs[v]?.values?.forEach { if (it.isRunning) it.cancel() } } catch (_: Throwable) {} }

    /** (v1203) استقرار الأيقونة لما تتفعّل: من أصغر شوية ومنزّلة 3dp لمكانها في اتجاه واحد (expo-out) — من غير قفزة لفوق ورجوع */
    fun bounce(v: View) {
        v.animate().cancel(); cancelSprings(v)
        v.scaleX = 0.86f; v.scaleY = 0.86f; v.translationY = dp(v, 3f)
        spring(v, DynamicAnimation.SCALE_X, 1f, 420f, 0.88f); spring(v, DynamicAnimation.SCALE_Y, 1f, 420f, 0.88f); spring(v, DynamicAnimation.TRANSLATION_Y, 0f, 420f, 0.9f)   // (v1247) سبرينج بدل expo-out
    }

    private val blurring = WeakHashMap<View, Animator>()

    /** (v1203) بلور بيصفى مع الدخول (أندرويد 12+ وموبايل/تابلت بس؛ غير كده مفيش أثر). بيتشال في الآخر فمفيش تكلفة بعد كده. */
    fun blurIn(v: View, dur: Long = 360L, delay: Long = 0L, radiusDp: Float = 7f) {
        if (Build.VERSION.SDK_INT >= 0) return   // (v2000) البلور اتلغى من كل الحركات
        blurring.remove(v)?.cancel()
        val r0 = radiusDp * v.resources.displayMetrics.density
        val a = ValueAnimator.ofFloat(r0, 0f)
        a.startDelay = delay; a.duration = Skins.dur(dur); a.interpolator = MtGlass.EXPO_OUT
        a.addUpdateListener { x ->
            val r = x.animatedValue as Float
            try { v.setRenderEffect(if (r < 0.5f) null else RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP)) } catch (_: Throwable) {}
        }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                try { v.setRenderEffect(null) } catch (_: Throwable) {}
                if (blurring[v] === animation) blurring.remove(v)
            }
        })
        blurring[v] = a
        a.start()
    }

    /** دخول بتلاشي + انزلاق من اتجاه */
    fun fadeSlideIn(v: View, dx: Float = 0f, dy: Float = 0f, dur: Long = 320L, delay: Long = 0L, blur: Boolean = false) {
        v.animate().cancel()
        v.alpha = 0f; v.translationX = dx; v.translationY = dy
        v.animate().setStartDelay(delay).alpha(1f).translationX(0f).translationY(0f).setDuration(Skins.dur(dur)).setInterpolator(BOUNCE).start()   // (v2037) ارتداد موحّد
        if (blur) blurIn(v, dur, delay)
    }

    /** انزلاق أفقي من غير تلاشي (للقوايم والـ WebView: التلاشي على الـ WebView بيعمل وميض) */
    fun slideIn(v: View, side: Int, dur: Long = 300L) {
        v.animate().cancel()
        v.translationX = side * dp(v, 40f)
        v.animate().setStartDelay(0L).translationX(0f).setDuration(Skins.dur(dur)).setInterpolator(MtGlass.EXPO_OUT).start()
    }

    /** أول N عناصر في الحاوية بتدخل ورا بعض */
    fun stagger(group: ViewGroup, max: Int = 10, step: Long = 55L) {
        // (v1203) كل عنصر: يطلع من blur لوضوح + ارتفاع بسيط (14dp)، بتأخير متساوي بين العناصر — البلور لأول 5 بس عشان الأداء
        val d = group.resources.displayMetrics.density
        val n = minOf(group.childCount, max)
        for (i in 0 until n) fadeSlideIn(group.getChildAt(i), 0f, 14f * d, 360L, i * step, blur = i < 5)
    }

    /**
     * (v2037 — طلب علي) لغة حركة واحدة بارتداد لكل البرنامج، بمنحنى Skipii: cubic-bezier(0.35, 0, 0.15, 1.12) —
     * بداية بطيئة وتجاوز خفيف واستقرار. فتح 480ms · قفل 380ms. أي حاجة بتظهر (صفحة/نافذة/قايمة/بند) بتستخدمه.
     */
    @JvmField val BOUNCE: android.view.animation.Interpolator = PathInterpolator(0.35f, 0f, 0.15f, 1.12f)
    /** قفل من غير ارتداد (التجاوز في القفل بيبان كأنه خطأ) */
    @JvmField val BOUNCE_CLOSE: android.view.animation.Interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    const val BOUNCE_IN_MS = 480L
    const val BOUNCE_OUT_MS = 380L
    const val PAGE_BOUNCE_MS = 440L

    /** (v2037) صفحة بتكبر من مكان الكارت المضغوط (أو من تحت لو المكان مجهول) بارتداد — فتح صفحة فيديو يوتيوب */
    fun morphIn(v: View, src: android.graphics.Rect?) {
        v.animate().cancel()
        v.alpha = 0f; v.scaleX = 0.6f; v.scaleY = 0.6f; v.translationY = 0f
        fun go() {
            try {
                val loc = IntArray(2); v.getLocationOnScreen(loc)
                v.pivotX = if (src != null) (src.exactCenterX() - loc[0]).coerceIn(0f, v.width.toFloat()) else v.width / 2f
                v.pivotY = if (src != null) (src.exactCenterY() - loc[1]).coerceIn(0f, v.height.toFloat()) else v.height.toFloat()
            } catch (_: Throwable) {}
            v.animate().setStartDelay(0L).alpha(1f).scaleX(1f).scaleY(1f).setDuration(Skins.dur(BOUNCE_IN_MS)).setInterpolator(BOUNCE).start()
        }
        if (v.width > 0) go() else v.post { go() }
    }

    /** (v2037) قفل صفحة الفيديو: بتصغر وتتلاشى ناحية تحت (ناحية المشغّل المصغّر) 380ms */
    fun morphOut(v: View, done: () -> Unit) {
        v.animate().cancel()
        try { v.pivotX = v.width / 2f; v.pivotY = v.height.toFloat() } catch (_: Throwable) {}
        v.animate().setStartDelay(0L).alpha(0f).scaleX(0.6f).scaleY(0.6f).setDuration(Skins.dur(BOUNCE_OUT_MS)).setInterpolator(BOUNCE_CLOSE)
            .withEndAction { try { done() } finally { v.scaleX = 1f; v.scaleY = 1f; v.alpha = 1f } }.start()
    }

    /** (v2037) تبديل المحتوى (فيديو تاني من القايمة اللي تحت): المحتوى الجديد بيطلع بارتداد */
    fun bounceSwap(v: View) {
        v.animate().cancel()
        v.alpha = 0f; v.scaleX = 0.96f; v.scaleY = 0.96f; v.translationY = dp(v, 28f)
        v.animate().setStartDelay(0L).alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(Skins.dur(420L)).setInterpolator(BOUNCE).start()
    }

    /** (v1990 — تصميم علي) انتقال الصفحات — اتغيّر في v2037 لارتداد (طلب علي): دخول من تحت بتكبير + ارتداد، خروج تلاشي + تصغير خفيف. */
    const val PAGE_MS = 160L
    private val PAGE_EASE = PathInterpolator(0f, 0f, 0.2f, 1f)
    /** نفس المنحنى متاح لباقي الحركات (ظهور البنود) — (v1991) */
    val PAGE_EASE_PUB: android.animation.TimeInterpolator get() = PAGE_EASE

    /** بتتحط قبل أي شغل تقيل: الصفحة الجديدة ظاهرة بالاسم بس alpha صفر + إزاحة — كده أول فريم يقدر يرسم فورًا من غير ما يستنى layout ولا داتا */
    fun pagePrepare(v: View, side: Int) {
        v.animate().cancel(); cancelSprings(v)
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        v.visibility = View.VISIBLE
        v.alpha = 0f
        v.translationX = 0f; v.translationY = dp(v, 24f)   // (v2037) من تحت مش من الجنب
        v.scaleX = 0.93f; v.scaleY = 0.93f
    }

    /** الحركة نفسها — بتتنادى في نفس فريم الدوسة عشان ما تستناش أول layout ولا الداتا */
    fun pageIn(v: View, side: Int) {
        v.animate().setStartDelay(0L).alpha(1f).translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(Skins.dur(PAGE_BOUNCE_MS)).setInterpolator(BOUNCE)
            .withEndAction { try { v.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Throwable) {} }.start()
        v.post { try { JoyFx.cascade(v) } catch (_: Throwable) {} }
    }

    /**
     * (v2015 — بطلب علي) دوران الشاشة (طولي ↔ أفقي) كان بيحصل كقطع فوري. ده انتقال قصير بنفس عيلة حركة الصفحات:
     * تلاشي + تصغير بسيط بيرجع لحجمه، 200ms، بنفس المنحنى. مفيش دوران مصفوفة ومفيش شغل على خيط الواجهة غير الأنيميشن نفسه.
     */
    fun rotCross(v: View?) {
        if (v == null) return
        try {
            v.animate().cancel(); cancelSprings(v)
            v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            v.alpha = 0.55f
            v.scaleX = 0.94f; v.scaleY = 0.94f
            v.animate().setStartDelay(0L).alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(Skins.dur(ROT_MS)).setInterpolator(PAGE_EASE)
                .withEndAction { try { v.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Throwable) {} }.start()
        } catch (_: Throwable) {}
    }

    /** (v2015) مدة انتقال الدوران — أطول شوية من صفحة عادية عشان العين تلحق التغيير */
    const val ROT_MS = 200L

    /** الصفحة اللي خرجت: تلاشي بس من غير أي حركة. done() = لسه المفروض تبقى ظاهرة؟ */
    fun pageOut(v: View, done: () -> Boolean) {
        v.animate().cancel()
        v.visibility = View.VISIBLE
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        v.animate().setStartDelay(0L).alpha(0f).scaleX(0.97f).scaleY(0.97f).setDuration(Skins.dur(PAGE_MS)).setInterpolator(PAGE_EASE)
            .withEndAction {
                try { v.setLayerType(View.LAYER_TYPE_NONE, null) } catch (_: Throwable) {}
                v.alpha = 1f; v.translationX = 0f; v.translationY = 0f; v.scaleX = 1f; v.scaleY = 1f
                if (!done()) v.visibility = View.INVISIBLE   // (v940) INVISIBLE: الصفحة تفضل متقاسة وجاهزة
            }.start()
    }

    /** قوايم ListView: كل صف بيدخل بتأخير بسيط عن اللي قبله (بيشتغل مرة عند الجدولة بس، مش مع كل سكرول) */
    fun listAnim(lv: ViewGroup) {
        // (v2037 — طلب علي) كل بند بيدخل بارتداد: ارتفاع 20dp + تكبير من 0.92 · 380ms · 38ms بين البند واللي بعده
        val set = AnimationSet(true)
        set.addAnimation(AlphaAnimation(0f, 1f))
        set.addAnimation(android.view.animation.ScaleAnimation(0.92f, 1f, 0.92f, 1f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f))
        set.addAnimation(TranslateAnimation(0f, 0f, 20f * lv.resources.displayMetrics.density, 0f))
        set.duration = Skins.dur(380L)
        set.interpolator = BOUNCE
        lv.layoutAnimation = LayoutAnimationController(set, 0.1f)
    }

    fun replay(lv: ViewGroup) { lv.scheduleLayoutAnimation() }

    private val breathing = WeakHashMap<View, ObjectAnimator>()

    /** تنفّس: نبض بطيء مستمر لحد ما يتقفل (زرار المهام وفيه مهام شغّالة) */
    fun breathe(v: View, on: Boolean) {
        val cur = breathing[v]
        if (!on) {
            if (cur != null) { cur.cancel(); breathing.remove(v); v.scaleX = 1f; v.scaleY = 1f }
            return
        }
        if (cur != null) return
        val a = ObjectAnimator.ofPropertyValuesHolder(v, PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, if (Design.isNew()) 1.04f else 1.06f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, if (Design.isNew()) 1.04f else 1.06f))
        a.duration = if (Design.isNew()) 1200L else 900L; a.repeatCount = ValueAnimator.INFINITE; a.repeatMode = ValueAnimator.REVERSE; a.interpolator = AccelerateDecelerateInterpolator()
        breathing[v] = a
        a.start()
    }
}
