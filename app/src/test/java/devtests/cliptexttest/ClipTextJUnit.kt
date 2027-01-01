package devtests.cliptexttest

import com.tttt.subtitler.ClipText
import org.junit.Assert.assertEquals

/** (v1622) اختبار بناء نص الجملة للنسخ/المشاركة: تأكيدات محتوى قاطعة — مش عدّادات. */
class ClipTextJUnit {
    @org.junit.Test
    fun fullTextHasAllParts() {
        assertEquals("أهلا بالعالم\nHello world\n— فيلم ⏱ 01:05", ClipText.build("أهلا بالعالم", "Hello world", "فيلم", 65_000))
    }

    @org.junit.Test
    fun skipsDuplicateAndEmpty() {
        assertEquals("Hello only", ClipText.build("", "Hello only", "", 0))                    // مفيش ترجمة ولا عنوان
        assertEquals("نفس السطر", ClipText.build("نفس السطر", "نفس السطر", "", 0))             // الأصل = الترجمة → مرة واحدة
        assertEquals("ترجمة\n— فيلم ⏱ 00:07", ClipText.build("ترجمة", "", "فيلم", 7_000))    // أصل فاضي بيتشال
    }
}
