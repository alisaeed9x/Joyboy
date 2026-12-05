package devtests.trpuretest

/** (v1728) غلاف JUnit لجدول التوصيف. بيتشغّل في CI من خلال اختبار العزل (EngineIsolationTest.runAll) ويتشغّل لوحده لو اتضاف في --tests. */
class TrPureTableJUnit {
    @org.junit.Test
    fun table() { org.junit.Assert.assertEquals(0, TrPureTable.run()) }
}
