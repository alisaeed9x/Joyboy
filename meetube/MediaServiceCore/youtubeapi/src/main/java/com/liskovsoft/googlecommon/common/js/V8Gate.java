package com.liskovsoft.googlecommon.common.js;

import com.eclipsesource.v8.V8;

/**
 * (v2006) بوابة واحدة لإنشاء V8: لو مكتبة J2V8 النيتف اتشالت من الـAPK وبتتنزّل بعد التثبيت، التطبيق بيسجّل Loader بيتأكد إنها اتحمّلت
 * (System.load بالمسار + ظبط nativeLibraryLoaded) قبل أول V8.createV8Runtime. من غير Loader أو والمكتبة مدمجة = نفس السلوك القديم.
 */
public final class V8Gate {
    public interface Loader { boolean ensure(); }

    public static volatile Loader loader;

    private V8Gate() {}

    public static V8 create() {
        Loader l = loader;
        if (l != null && !l.ensure()) {
            throw new IllegalStateException("J2V8 native library is not downloaded yet");
        }
        return V8.createV8Runtime();
    }

    /** للـspike: ينشئ runtime وينفّذ 1+1 ويرجع النتيجة */
    public static int selfTest() {
        V8 v8 = create();
        try {
            return v8.executeIntegerScript("1+1");
        } finally {
            v8.release(true);
        }
    }
}
