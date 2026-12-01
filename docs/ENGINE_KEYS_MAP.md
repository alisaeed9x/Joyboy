# خريطة مفاتيح المحركات (خطة الفصل W1)

## القاعدة
كل محرك بيملك مفاتيحه وإعداداته في مساحة `e.<id>.*` (R2). ممنوع أي ملف برّه ملفات المحرك يكتب مفتاح من مساحة محرك بالاسم — الوصول بيكون من عقد المحرك (`EnginePlug.keys` / `EngineRegistry.cfg()`).

## المحرك الحالي: جيميناي (`gemini`)
| سلك التلفزيون (R8) | المفتاح الفعلي |
|---|---|
| `keys` | `e.gemini.keys` |
| `backup` | `e.gemini.backup` |
| `extra` | `e.gemini.extra` |
| `viskeys` | `e.gemini.viskeys` |
| `keymodes` / `nmain` / `nback` | `e.gemini.keymodes` / `e.gemini.nmain` / `e.gemini.nback` |
| `model` | `e.gemini.model` |
| `kmode` | `e.gemini.kmode` |
| `vis_auto` | `e.gemini.visual_on` |
| `hard_mode` | `e.gemini.hardsub` |

إيكو (`echo`): السلك `keys` ← `e.echo.keys`.

## التوجيه
- `EnginePlug.syncKeyFields`: مخطط كل محرك (سلك ← مفتاح مملوك).
- `EngineRegistry.syncFieldMap()`: الخريطة المجمعة — اسم السلك المشترك بين محركين بيروح دايمًا للمالك القديم `EngineCfg.LEGACY_OWNER` (جيميناي) عشان التوافق مع الأجهزة القديمة.
- `EngineRegistry.putOwned(k, v)`: كتابة باسم قديم/سلك بتوصل للمساحة المالكة.

## حمولة التلفزيون (/keys)
- **جديدة (v1519):** الحمولة فيها `engine: "<id>"`. التلفزيون بيتحقق إن المحرك مسجّل (`EngineRegistry.byId`) وإلا بيرفض 403 `unknown_engine`، وكل حقل بيتكتب بمخطط المحرك المعلن بس (`p.syncKeyFields[f]`)؛ الحقل المملوك لمحرك تاني بيتجاهل خالص، والحقول العامة (مش في مخطط أي محرك) بتتكتب زي ما هي.
- **قديمة (legacy):** حمولة من غير `engine` بتتوجّه بالخريطة المجمعة = أسماء السلك المشتركة للمالك القديم (جيميناي).

## النسخ الاحتياطية
`BackupCodec.SECRET_FIELDS` محسوبة من `EngineList` (العامة القديمة + `keys/backup/extra/viskeys` لكل محرك مركّب) — ممنوع كتابة مساحة محرك فيها.
