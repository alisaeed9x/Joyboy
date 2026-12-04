package devtests.vidqueuetest

import com.tttt.subtitler.VidQueue

/** (v1648) vidqueuetest — منطق قايمة «شوفها بعدين» النقي: الإضافة والتحديث والترتيب والجولة JSON الكاملة. */
class VidQueueJUnit {

    @org.junit.Test
    fun putAddsUpdatesAndRejects() {
        val l = ArrayList<VidQueue.Item>()
        org.junit.Assert.assertTrue(VidQueue.put(l, VidQueue.Item("content://a", "الأول", 1L)))
        org.junit.Assert.assertTrue(VidQueue.put(l, VidQueue.Item("content://b", "التاني", 2L)))
        org.junit.Assert.assertEquals(2, l.size)
        org.junit.Assert.assertFalse(VidQueue.put(l, VidQueue.Item("content://a", "الأول — متعدل", 9L)))   // نفس URI ← تحديث مش تكرار
        org.junit.Assert.assertEquals(2, l.size)
        org.junit.Assert.assertEquals("الأول — متعدل", l[0].title)
        org.junit.Assert.assertEquals(9L, l[0].ts)
        org.junit.Assert.assertEquals("التاني", l[1].title)   // الترتيب محفوظ
        org.junit.Assert.assertFalse(VidQueue.put(l, VidQueue.Item("", "فاضي", 3L)))   // URI فاضي مرفوض
        org.junit.Assert.assertEquals(2, l.size)
    }

    @org.junit.Test
    fun jsonRoundTripWithArabicAndQuotes() {
        val src = arrayListOf(
            VidQueue.Item("content://media/x/1", "فيلم «الرسالة» نسخة 1080p", 111L),
            VidQueue.Item("file:///sdcard/Movies/a b.mp4", "clip \"quoted\" & <tagged>", 222L)
        )
        val txt = VidQueue.toJson(src)
        val back = VidQueue.fromJson(txt)
        org.junit.Assert.assertEquals(src, back)   // data class equality على الحقول كلها
    }

    @org.junit.Test
    fun fromJsonSkipsBroken() {
        val arr = org.json.JSONArray()
        arr.put(org.json.JSONObject().put("title", "مفيهوش URI"))   // ناقص
        arr.put("مش أوبجكت")
        arr.put(org.json.JSONObject().put("uri", "content://ok").put("title", "سليم"))
        val out = VidQueue.fromJson(arr.toString())
        org.junit.Assert.assertEquals(1, out.size)
        org.junit.Assert.assertEquals("سليم", out[0].title)
    }
}
