package devtests.safetytest

import com.tttt.subtitler.Recent
import com.tttt.subtitler.Recents
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * (v1871) اختبارات منطق نقي على [Recents.keyOf] — **السلوك الحالي كما هو**، مش السلوك المفضّل.
 * كل اختبار بيوصف اللي الكود بيعمله في الكوميت اللي اتكتب فيه. لو الكود اتغيّر، الاختبار بيفشل — وده المقصود.
 * KI-18 (normUrl مع '&' من غير '?') مسجّل في JOYBOY_KNOWN_ISSUES ومش بيتصلح هنا.
 */
class RecentsKeyTest {

    private fun rec(id: String, url: String = "", uri: String = "", ts: Long = 1L) =
        Recent(id, "عنوان", url, uri, 0.0, 0.0, 0, 0.0, ts)

    /** 1) لينك يوتيوب كامل → المفتاح معرّف الفيديو، مش اللينك */
    @Test fun يوتيوب_من_اللينك_بيطلع_مفتاح_معرف_الفيديو() {
        assertEquals("yt:dQw4w9WgXcQ", Recents.keyOf(rec("x1", url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10")))
    }

    /** 2) id جاي من yt: بطول 11 → نفس المفتاح من غير قراءة اللينك */
    @Test fun يوتيوب_من_ال_اي_دي_الموسوم_بيطلع_نفس_المفتاح() {
        assertEquals("yt:dQw4w9WgXcQ", Recents.keyOf(rec("yt:dQw4w9WgXcQ")))
    }

    /** 3) ملف محلي (content://) → مفتاح uri */
    @Test fun الملف_المحلي_بيطلع_مفتاح_يو_ار_اي() {
        assertEquals("uri:content://media/external/audio/media/42",
            Recents.keyOf(rec("x2", uri = "content://media/external/audio/media/42")))
    }

    /** 4) لينك عادي من غير معرّف يوتيوب → مفتاح url منظّف (الباراميترات المتغيّرة بتتشال) */
    @Test fun لينك_عادي_بيطلع_مفتاح_يو_ار_ال_منظف() {
        assertEquals("url:https://example.com/a.mp4", Recents.keyOf(rec("x3", url = "https://Example.com/a.mp4?token=abc&expire=123")))
    }

    /** 5) مفيش uri ولا url ولا معرّف يوتيوب → المفتاح = الـid الخام */
    @Test fun من_غير_مصدر_المفتاح_بيبقى_ال_اي_دي_الخام() {
        assertEquals("id:x4", Recents.keyOf(rec("x4")))
    }
}
