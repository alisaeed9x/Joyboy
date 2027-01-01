# الاختبارات

> الفحص ساكن على v2360/v2361 (31/12). مفيش compile ولا تجربة على جهاز. دي **جولة أولى** مش مراجعة كاملة.

- QA-01 · P2 · Confirmed: `check_decision_owners` (ومعاه `check_feature_wiring` و`run_tests`) بيقع على override عادي، وعلى `joy_acc_d/l` كإن محدش بيقراهم مع إنهم بيتقروا في [Theme.kt:221](../../app/src/main/java/com/tttt/subtitler/Theme.kt#L221). الإصلاح: السكريبت يتجاهل `override` ويفهم المفتاح اللي جوه `if`.
- QA-02 · P2: 66 ملف اختبار، 41 مدخل في CI، و28 في الـbaseline مش بيتشغّلوا. ومدخل ميت `MinimalPairsJUnit`.
- مفيش اختبار لاستبدال الملفات (BUG-01/02) ولا لرفض الاقتران (SEC-03) حسب أسماء الاختبارات؛ المحتوى ما اتقراش كله.
- ما اتشغّلش: اختبارات JUnit (مفيش Gradle). `i18n_pipeline_test` و`run-emutest` عدّوا مهلة 100 ثانية.
