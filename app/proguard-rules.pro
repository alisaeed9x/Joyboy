# Subtitler — R8 rules (v458, deliberately conservative)
# الهدف من أول تفعيل: تصغير المكتبات والموارد من غير ما نكسر الانعكاس/JNI.
# بعد اختبار إصدار كامل، ممكن تضييق قاعدة التطبيق تدريجيًا.

# كل كلاسات التطبيق (فيها نداءات بالانعكاس وJNI وخدمات في المانيفست)
# (v1181b) تقليص كود التطبيق نفسه: R8 بيشيل الكلاسات/الدوال اللي مفيش حد بيستدعيها، من غير تغيير أسماء (-dontobfuscate) عشان
# اللوج وأسماء الكلاسات (SharedPreferences/Intent/JNI/Reflection) تفضل زي ما هي. لو حاجة وقعت: ارجع السطرين القديمين
#   -keep class com.tttt.subtitler.** { *; }   و   -keepclassmembers class com.tttt.subtitler.** { *; }
# (v2058 — طلب علي) تغيير أسماء الكلاسات/الدوال (R8 obfuscation) لكود التطبيق بس (com.tttt.subtitler + com.jhaiian.clint) — بيصغّر الـdex.
#   كل المكتبات التانية بتفضل بأسماءها زي ما هي (انعكاس بالاسم في NewPipe/ML Kit/Rhino/dnsjava/bouncycastle…).
#   للرجوع للقديم: joyObf=false في gradle.properties (بيضيف -dontobfuscate من proguard-noobf.pro).
# (v2262 — طلب علي: تصغير الحجم) Compose ومشغّل Lite اتشالوا من الحفظ. لو حاجة وقعت فيهم: امسح !androidx.compose.**, !com.devson.**,
-keepnames class !com.tttt.subtitler.**, !com.jhaiian.clint.**, !androidx.compose.**, !com.devson.**, ** { *; }
-keepattributes SourceFile,LineNumberTable
-keepclasseswithmembers class com.tttt.subtitler.** { native <methods>; }
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
-keepclassmembers enum com.tttt.subtitler.** { *; }
-keep class * extends android.view.View { <init>(...); }
-keep class * extends android.app.Fragment { <init>(); }
-keep class * extends androidx.fragment.app.Fragment { <init>(); }
-keepclassmembers class * implements java.io.Serializable {
    private static final long serialVersionUID;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# JNI / native
-keepclasseswithmembernames class * { native <methods>; }


# Media3  (v1181: اتشال -keep الكامل — المكتبات جاية بقواعدها؛ لو الـHLS/DASH وقف: ارجع -keep class androidx.media3.exoplayer.** { *; })
-dontwarn androidx.media3.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**

# Glide
-dontwarn com.bumptech.glide.**

# انعكاس عام شائع
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keep class * implements android.os.Parcelable { *; }

# (v466) Rhino (org.mozilla.javascript) بيشاور على كلاسات مش موجودة على أندرويد — R8 كان بيوقع البناء
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn org.mozilla.javascript.**

-dontwarn org.mozilla.**

# (v878) MeeTube — انعكاس على media3 والـpreferences؛ ومحرك JS (J2V8) و InnerTube
-keep class com.liskovsoft.** { *; }
-keep class com.tttt.subtitler.mtui.** { *; }   # (v1108 Y6a) الجلاس المنقول من :mobile — بيتعمل inflate من layout/joy_nav_glass.xml
-keep class com.github.vkay94.** { *; }
-keep class com.eclipsesource.v8.** { *; }
-dontwarn com.liskovsoft.**
-dontwarn org.chromium.net.**
-dontwarn org.conscrypt.**

# (v1029) dnsjava (جاي من MeeTube/sharedutils) بيشاور على JNA وWindows وJNDI وlombok — مش موجودين على أندرويد وفرع Windows عمره ما بيتنفّذ هنا.
# ده اللي كان موقّع R8 في v1028 (missing_rules.txt). dontwarn كفاية؛ مفيش حاجة منهم بتتنادى فعليًا.
-dontwarn com.sun.jna.**
-dontwarn javax.naming.**
-dontwarn lombok.**
-dontwarn org.xbill.DNS.config.**
-dontwarn org.slf4j.impl.**

# (v1103 Y2) NewPipeExtractor (رجع مع يوتيوب القديم) — بيشاور على Rhino/jsoup/protobuf اختياريين؛ timeago patterns بتتحمّل بالاسم
-dontwarn org.schabi.newpipe.extractor.**
-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }
-keep class org.schabi.newpipe.extractor.services.youtube.** { *; }
-dontwarn org.jsoup.**
-dontwarn com.google.protobuf.**
-dontwarn jdk.dynalink.**
-dontwarn javax.annotation.**
# (v1103 Y1) RxJava3 — مستعمل من شاشة دخول الكود
-dontwarn io.reactivex.rxjava3.**

# (v1289) yt-dlp
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.apache.commons.**
-dontwarn com.fasterxml.jackson.**

# v1532: JNI (whisper.cpp) + Moonshine AAR — لازم الأسماء تفضل زي ما هي
-keep class com.tttt.subtitler.WhisperLib { *; }
-keepclasseswithmembernames class * { native <methods>; }
-keep class ai.moonshine.** { *; }
-dontwarn ai.moonshine.**

# (v1543) مكتبة ai.moonshine جاية من غير قواعد حفظ — نحفظ الأسماء عشان JNI يلاقي الكلاسات
-keep class ai.moonshine.** { *; }
-keepclasseswithmembernames class ai.moonshine.** { *; }

# ML Kit (v1705 — تنزيل حزم الترجمة فشل بـ«Attempt to invoke virtual method … Task com.google.mlkit.commo…»: R8 شال/قصّ كلاسات تسجيل مكوّنات ML Kit فالـ RemoteModelManager اتبنى ناقص)
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrarProcessor { *; }
-keep class * extends com.google.android.gms.common.internal.safeparcel.AbstractSafeParcelable { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# ONNX Runtime (v1768 قراءة PP-OCR): الجسر JNI بينادي كلاسات ai.onnxruntime بالاسم
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

-dontwarn com.google.android.play.core.**
