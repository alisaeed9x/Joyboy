package com.tttt.subtitler

/**
 * (v2032) مصدر مفاتيح مشترك بين المحركات من غير ما محرك يعرف التاني:
 * EngineList بتحقن قايمة مفاتيح محرك في محرك تاني، وملفات Eng*.kt مابتذكرش اسم أي محرك تاني
 * (بوابة فصل المحركات v1519 — القاعدة ب: ملف محرك مايذكرش محرك تاني).
 */
object KeysSource {
    private val map = HashMap<String, EngineKeys>()

    fun put(id: String, k: EngineKeys) { map[id] = k }

    fun get(id: String): EngineKeys? = map[id]
}
