package devtests.pairtest

import com.tttt.subtitler.MinimalPairs

/** (v1665) pairtest — منطق الأزواج المتشابهة: البنية والعشوائية الحتمية والملخص. */
class MinimalPairsJUnit {

    @org.junit.Test
    fun itemsWellFormed() {
        val qs = MinimalPairs.items(10, 7L)
        org.junit.Assert.assertEquals(10, qs.size)
        val usedPairs = HashSet<Set<String>>()
        for (q in qs) {
            org.junit.Assert.assertEquals(2, q.choices.size)
            org.junit.Assert.assertTrue(q.answer in q.choices)
            org.junit.Assert.assertTrue(MinimalPairs.PAIRS.any { setOf(it.first, it.second) == setOf(q.choices[0], q.choices[1]) })   // الاختياران زوج حقيقي
            org.junit.Assert.assertTrue(usedPairs.add(setOf(q.choices[0], q.choices[1])))   // من غير تكرار زوج
        }
    }

    @org.junit.Test
    fun deterministicSeed() {
        org.junit.Assert.assertEquals(MinimalPairs.items(5, 99L), MinimalPairs.items(5, 99L))
        org.junit.Assert.assertEquals(MinimalPairs.PAIRS.size, MinimalPairs.items(50, 1L).size)   // الحد الأقصى = عدد الأزواج
    }

    @org.junit.Test
    fun summaryContent() {
        org.junit.Assert.assertTrue(MinimalPairs.summary(9, 10).contains("9 من 10"))
        org.junit.Assert.assertTrue(MinimalPairs.summary(9, 10).contains("🎧"))
        org.junit.Assert.assertTrue(MinimalPairs.summary(3, 10).contains("💪"))
    }
}
