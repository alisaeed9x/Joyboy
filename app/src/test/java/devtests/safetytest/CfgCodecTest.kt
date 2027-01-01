package devtests.safetytest

import com.tttt.subtitler.CfgCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * (v1871) اختبارات على [CfgCodec] — تحويل قيم الإعدادات. السلوك الحالي كما هو.
 * KI-19 (`typed` لمفتاح INTS بقيمة مش رقم بيرجّع String) مسجّل ومثبَّت هنا بالسلوك الحالي.
 */
class CfgCodecTest {

    @Test fun بول_بقيمة_فاضية_بيرجع_الافتراضي() {
        assertTrue(CfgCodec.bool(null, true))
        assertFalse(CfgCodec.bool(null, false))
    }

    @Test fun بول_من_نص_واحد_صح() {
        assertTrue(CfgCodec.bool("1", false))
        assertTrue(CfgCodec.bool("true", false))
        assertTrue(CfgCodec.bool("TRUE", false))
    }

    @Test fun بول_من_نص_تاني_غلط() {
        assertFalse(CfgCodec.bool("0", true))
        assertFalse(CfgCodec.bool("yes", true))
    }

    @Test fun بول_من_رقم_أي_قيمة_غير_الصفر_صح() {
        assertTrue(CfgCodec.bool(2, false))
        assertTrue(CfgCodec.bool(-1, false))
        assertFalse(CfgCodec.bool(0, true))
    }

    @Test fun نص_من_بول_بيطلع_واحد_أو_صفر() {
        assertEquals("1", CfgCodec.str(true, ""))
        assertEquals("0", CfgCodec.str(false, ""))
    }

    @Test fun نص_من_نص_بيرجع_زي_ما_هو() {
        assertEquals("abc", CfgCodec.str("abc", "x"))
        assertEquals("x", CfgCodec.str(null, "x"))
    }

    @Test fun انت_من_نص_رقم_وغير_رقم() {
        assertEquals(60, CfgCodec.int("60", 0))
        assertEquals(0, CfgCodec.int("abc", 0))
        assertEquals(7, CfgCodec.int(null, 7))
    }

    @Test fun typed_بيرجع_النوع_حسب_المفتاح_والسلوك_الحالي_للقيمة_الغلط() {
        assertEquals(true, CfgCodec.typed("autochars", "1"))
        assertEquals(60, CfgCodec.typed("chunk", "60"))
        // KI-19: قيمة مش رقم لمفتاح رقمي بترجع نص (مش الافتراضي) — السلوك الحالي، مش المفضّل
        assertEquals("abc", CfgCodec.typed("chunk", "abc"))
    }
}
