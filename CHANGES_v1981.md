# Joyboy v1981 — تقليل وقت البناء

## ⏱ من فين الوقت (قياس من الـCI)
- run #1495: الـjob كله **9 دقايق**، منها **474 ثانية في خطوة `:app:assembleDebug`** وحدها. الباقي كله (setup-gradle 12s · detekt 37s · بوابات ~25s · رفع 6s · نشر 8s) = ~35 ثانية.
- يعني أي توفير لازم ييجي من الـ474 ثانية.

## 🔍 السبب اللي اتحدد
- كاش `gradle/actions/setup-gradle` مفتاحه فيه **رقم الكوميت** (`gradle-home-v1|…|build[hash]-<sha>` في لوج CI)، فكل ران بيبدأ بمخزن Gradle جديد → الموديولات اللي **ما اتغيّرتش** (clint · youtubeapi · skippii · mediaserviceinterfaces) بتتكومبايل من الأول كل مرة.
- `org.gradle.parallel=false` و`workers.max=2` على رانر بـ4 أنوية → البناء شبه متسلسل.

## 🔧 اللي اتغيّر
- `.github/workflows/build.yml`: خطوة `Gradle build cache (v1981)` — `actions/cache` على `~/.gradle/caches/build-cache-1` بمفتاح **ثابت** مربوط بملفات البناء بس (`**/*.gradle.kts`, `**/build.gradle`, `gradle.properties`, wrapper) مع `restore-keys` → مخرجات الموديولات اللي ما اتغيّرتش بتيجي من الكاش.
- `gradle.properties`: `org.gradle.parallel=true` و`workers.max=4` (الرانر 4 أنوية — `nproc` بيطبعها في خطوة Swap).

## ✅ مش اتغيّر
- مفيش أي تغيير في الـAPK نفسه: نفس الـABIs · نفس R8 · نفس التصغير · نفس الحجم. التوفير كله من الكاش والتوازي.
