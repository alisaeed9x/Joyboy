# قالب: إضافة مشغّل فيديو جديد لـJoyboy (v2128)

المشغّل = شاشة تشغيل الفيديو (Activity). الأساسي هو `PlayerActivity`. مشغّل جديد بيتسجّل من غير ما نلمس الأماكن اللي بتفتحه أو بتتحكم فيه.

## الخطوات
1. **الـActivity:** `Ply<Name>Activity.kt` — واجهة التشغيل بشكلها وإيماءاتها. ما تذكرش `PlayerActivity` (بوابة `check_player_hub.sh`).
2. **العقد:** `Ply<Name>Plug.kt` فيه `object <Name>PlayerPlug : PlayerPlug` بيعلن `id` (حروف صغيرة) · `nameAr` · `icon` · `activityClass` · `caps` (من `PlayerCaps`) · `slots` (من `PlayerSlots`) · `control`.
3. **التحكم الحيّ:** `object <Name>PlayerControl : PlayerControl` — كل دوال الواجهة (`hasLive` · `isMine` · الريموت · الطوارئ · حارس الداتا · الإشعار · `brain`...). الخارج بيكلّمها عن طريق `PlayerHub` بس.
4. **التسجيل:** سطر في `PlayerList.BASE` (بعد الأساسي)، والـActivity في `AndroidManifest.xml`، وكل `.kt` في `app/kt_manifest.txt`.
5. **القدرات:** اعلن بس اللي بيشتغل فعلًا. اللي مش معلن (مثلًا `youtube` أو `tv_remote`) بيتحوّل تلقائي للأساسي عن طريق `PlayerRegistry.chosenFor(cap)`.
6. **أزرار Joyboy:** مكان كل زرار من `JoyKit.slotOf(<id المشغّل>, زرار)` (أو `hidden`). أزرار JoyKit نفسها (ترجمة، محرك، إعدادات...) بتتبني من `PlayCtx` في المرحلة 6 — لحد ما تتبني، المشغّل الجديد مش هيقدر يركّبها.
7. **الطوارئ والمحتوى المحمي:** أي قايمة أو اسم فيديو يعدّي على `Protected.hide`، وأي بيانات مشغّل تتسجّل في `dev-tests/panic_registry.txt` (`docs/PANIC_RULES.md`).
8. **البوابات:** `check_player_door.sh` · `check_player_hub.sh` · `check_player_matrix.sh` (لو أضفت دوال لـ`PlayerActivity`، سجّلها في `docs/PLAYER_FEATURE_MATRIX.md`).

## ممنوع
- فتح المشغّل مباشرة (`PlayerLauncher.intent` هو الباب).
- نسخة تانية من لقطة الإعدادات (`PlaySession`) أو من قرار بدء الترجمة (`Player.startTranslation`).
