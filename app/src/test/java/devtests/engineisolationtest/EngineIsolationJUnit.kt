package devtests.engineisolationtest

/** (v1500) غلاف JUnit: gradle testDebugUnitTest بيشغّل اختبار العزل (الباقي devtests بـ main()). */
class EngineIsolationJUnit {
    @org.junit.Test
    fun isolation() { org.junit.Assert.assertEquals(0, runAll()) }
}
