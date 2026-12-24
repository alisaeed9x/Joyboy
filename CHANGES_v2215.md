# Joyboy v2215 — الأغنية ترجع بعد مقاطعتين ورا بعض (فوق v2214)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🐞 اتصلح
- لو جت مقاطعتين مؤقتين ورا بعض (إشعار أثناء مكالمة مثلًا) الأغنية ما كانتش بترجع لوحدها → بقت ترجع.

<details><summary>التفاصيل التقنية</summary>
MusicEngine.focusListener: AUDIOFOCUS_LOSS_TRANSIENT بيحتفظ بـ resumeOnFocus.
</details>
