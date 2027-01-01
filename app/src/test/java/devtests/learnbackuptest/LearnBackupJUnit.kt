package devtests.learnbackuptest

import com.tttt.subtitler.LearnBackup

/** (v1666) learnbackuptest — منطق الحزمة الاحتياطية: التجميع والفك والتحقق والفاضي. */
class LearnBackupJUnit {

    @org.junit.Test
    fun roundTrip() {
        val src = mapOf("wordbook.json" to "[{\"word\":\"مرحبا\"}]", "watch_stats.json" to "{\"days\":{}}", "empty.json" to "")
        val back = LearnBackup.unbundle(LearnBackup.bundle(src))
        org.junit.Assert.assertEquals(src["wordbook.json"], back["wordbook.json"])
        org.junit.Assert.assertEquals(src["watch_stats.json"], back["watch_stats.json"])
        org.junit.Assert.assertFalse(back.containsKey("empty.json"))   // الفاضي بيتخطى
    }

    @org.junit.Test
    fun rejectsForeign() {
        try {
            LearnBackup.unbundle("{\"format\":\"other-app\"}")
            org.junit.Assert.fail("كان لازم يرفض")
        } catch (e: IllegalArgumentException) { org.junit.Assert.assertTrue(e.message!!.contains("مش ملف")) }
        org.junit.Assert.assertTrue(LearnBackup.unbundle(LearnBackup.bundle(emptyMap())).isEmpty())
    }

    @org.junit.Test
    fun coversAllStores() {
        org.junit.Assert.assertEquals(7, LearnBackup.FILES.size)
        org.junit.Assert.assertTrue(LearnBackup.FILES.containsAll(listOf("wordbook.json", "srs_deck.json", "saved_lines.json", "watch_queue.json")))   // + التقييمات من الإعدادات
    }
}
