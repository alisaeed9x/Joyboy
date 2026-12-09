# Joyboy v17.97 — كنس الكود الميت: الدفعة الكبيرة (٤٧ دالة في ٣١ ملف)

## بسم الله الرحمن الرحيم

---

تكملة دفعة المحلّل — كل دالة اتأكدنا إن مرجعها الوحيد هو تعريفها (ولا تست ولا إنتاج)، واتفحصت overrides الفريم وورك قبل الحذف:

1. يوتيوب: YtNp (takeOverride · commentsX · repliesOf · pickAudio · appIds) · YtProUi (showInbox · showExplore) · YtAccount.syncDue · YtMtFeed.awaitNextPage · YtWatch.isFull.
2. ترجمة/إعدادات: TrState (settingsSnapshot · hyV) · TrWizard (startNotices · stepDialect) · TrProfile (forcesTone · setDegree · styleIsLiteral) · TrRouter.isOffline · TrLibUi.openLines · SourceMode.visualOn · SubSelect.needsChoice.
3. محركات: EngGemApi.generateChat · EngGemEngine (promptText · decEnter · decExit · diaDirect) · SimpleEngine.stopping · AudioEnc.packM4a.
4. واجهة: AppWall (secLabel · secOf · ownedBy) · BottomNav.moreCell · Browser.coTab · BrowserSaver.preloadAllowed · Core.strOld · IrTv (irMode · pressKind) · ModelCenterUi.secView · MtEnhance.fakeName · NetLedger (timeOf · transportLabel) · NetUse.badgeLine · Notice.tvCapsuleBg · PageScan (needsDispatcher · probeReal) · PermAsk.systemSettings · PlayerPad.sheetSet · ResumeAsk.savedMs · Skin.radF · SongId (saveToken · saveAlt · latinize) · TermNotes.wiki · Theme.partner · TvHome (cyc · tog · ytRowLoad) · Karaoke.cachedSegments · Sniffer.cachedPick · UpdateSheet.checkOnLaunch.
5. ⚠️ تصحيحات للمحلّل: MtEnhance.toGlShaderProgram وdrawFrame مش ميتين — overrides بيتنادوا من فريم وورك Media3 (نفس فخ TvHome اللي حذّر منه). AudioIO.readAt كمان override. اتسابوا. وTvHome.computeScrollDeltaToGetChildRectOnScreen اتساب زي ما التحذير قال.
6. قرار معماري (موثق في DECISIONS.md): دوال قرار TrPure العشر وgrantedSensitiveCount وunbundle — لا توصيل ولا حذف الليلة: جزء من إعادة هيكلة مرحلية شغالة (Stages 0-5)، والتوصيل يعني إعادة كتابة startTranslation من غير اختبار جهاز. PlayerLogic وCoverage اتأكد إنهم أحياء.

ما اتجرّبتش على جهاز.
