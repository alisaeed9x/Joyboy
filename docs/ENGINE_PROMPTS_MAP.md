# خريطة برومبتات المحركات (خطة الفصل W2)

## القاعدة
البرومبتات (بناءً وقوالب وبلوكات وكتالوج الشاشة) ملك المحرك وبتعيش في ملفاته `Eng<X>*.kt` بس. ممنوع `PromptBuilder` أو أي بنية برومبت محرك في المشغّل/الخدمات/الشاشات.

## جيميناي
كل حاجة في `EngGemPrompts.kt`:
- `PromptPack`: قوالب `prompts/*.txt` (حزمة `_pack.txt`).
- `PromptBuilder`: تركيب القالب + البلوكات.
- `ModePrompts`: برومبتات أوضاع المفاتيح 2–4 (english / fast / transcribe / translate / contextual) + قراءة الردود.
- `EnginePrompts.REFINE`: برومبت التنقيح بالسياق.
- `EngGemCatalog`: كتالوج شاشة البرومبتات (البلوكات + القوالب + المهام الجانبية + قوائم اللهجات والأساليب).

## العقد (EnginePlug)
- `promptLangs()` / `promptStyles()`: قوائم شرائح الشاشة.
- `promptTemplates(readAsset, lang, style)`: القوالب الأربعة حسب لغة الصوت.
- `promptGroups(readAsset)`: مجموعات الكتالوج.
- `readAsset`: المشغّل بيمرّر قارئ assets بس — المحرك بيبني بنفسه.

## الشاشة (Prompts.kt / PromptsUi.kt)
- `PromptCatalog` مفوَّض بالكامل للمحرك الحالي عبر العقد — مفيهوش أي نص برومبت.
- `PromptStore`: تخزين تعديلات المستخدم (محايد): مفاتيح `prompts/xxx.txt` (ملف assets) · `blk:NAME` (بلوك من كتالوج المحرك) · `mp:NAME` (قالب من كتالوج المحرك) · `eng:NAME` (برومبت جوه المحرك).
- صف «الوضع البصري التلقائي» في الإعدادات بيتبنى من عقد المحرك الحالي (`toggles`) ومفتاحه بيتكتب في مساحته.
