# Joyboy v1982 — إصلاح بناء أحمر (v1981 كان بيفشل قبل ما يبدأ)

- في v1981 كتبت تعليق عربي **على نفس سطر** `org.gradle.workers.max=4` في `gradle.properties`. Gradle ما بيدعمش تعليق بعد القيمة — بياخد السطر كله كقيمة، فبيقع فورًا: `The process '/usr/bin/gradle' failed with exit code 1` في خطوة Provision Gradle (run #1499، ٣ ثواني وبس).
- التعليق اتنقل لسطر لوحده فوق المفتاح. كاش الـbuild-cache والتوازي زي ما هما.
