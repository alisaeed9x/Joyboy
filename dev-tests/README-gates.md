# بوابات الحماية (dev-tests) — المرجع

| البوابة | الثابت اللي بتحميه | الوضع في CI | إمكانية الإلغاء |
|---|---|---|---|
| `check_feature_wiring.sh` | عقود الميزات (`feature_contracts.md`) | **blocking** (موجودة قبل v1871) | لا — عقد مشروع |
| `check_engine_boundaries.sh` | حدود محركات الترجمة | **blocking** | لا |
| `check_manifest.sh` | كل `.kt` مسجّل في `app/kt_manifest.txt` | **blocking** | لا |
| `check_deleted_features.sh` | الميزات المحذوفة ممنوع ترجع | **blocking** | لا |
| `check_decision_owners.sh` | مفتاح واحد مالك واحد | **blocking** | لا |
| **`check_test_registration.sh`** (v1871) | كل اختبار على القرص مسجّل في CI أو في baseline · كل مدخل `--tests` له ملف · بصمة الـbaseline | **blocking** | لا |
| **`check_logstore.sh`** (v1871) | كل تسجيل أخطاء عبر `LogStore` | **warning** لحد 3 تشغيلات نظيفة | آه — بقرار مكتوب |
| **`check_theme_owner.sh`** (v1871) | الثيم بيتولد في `Theme.kt` بس | **warning** | آه |
| **`check_remote_owner.sh`** (v1871) | تعريف أوامر الريموت في `Cmds` بس | **warning** | آه |
| **`check_glass_owner.sh`** (v1871) | ألوان الزجاج من `MtGlass`/`Glass`/`JT` (سقف ratchet = 63) | **warning** | آه |
| **`check_notice_owner.sh`** (v1871) | رسائل المستخدم من `Notice` (سقف 14) | **warning دائم** | **آه — موثّقة**: لو الإحصاء أثبت استخدامات شرعية كتير، البوابة بتتلغي |
| **`check_task_owner.sh`** (v1871) | مفيش خيوط تحميل بره `TaskCenter` (سقف 4) | **warning دائم** | **آه — موثّقة** |

## قواعد
- البوابات التحذيرية **ممنوع** تتحول blocking غير بعد: إحصاء كامل + صفر إيجاب كاذب في 3 تشغيلات + مراجعة بشرية.
- أي بوابة بتتلغي: السبب بيتكتب هنا بسطر مؤرخ.
- أرقام الـratchet (63 · 14 · 4) اتقاست على `7806330` — ممنوع تزيد، والهدف تنزل.

## الطفرات (Mutation)
`mutation-preflight.sh` · `mutation-plan.tsv` · `mutation_check.sh` · `mutation-log.tsv` — **مش في CI** (بتعدّل ملفات إنتاج). حالتها الحالية: **متوقفة** لعدم توفر Gradle + JDK 21، و`mutation-log.tsv` فاضي (مفيش أي PASS مسجّل).
