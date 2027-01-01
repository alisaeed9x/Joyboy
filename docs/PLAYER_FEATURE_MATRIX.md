# مصفوفة ميزات المشغّل (v2128)

> كل دالة member في `PlayerActivity` (ملف `Player.kt`) مسجّلة هنا بمرحلتها ومالكها الجديد. **التصنيف مبدئي بالاسم** وبيتراجع مع كل مرحلة. اللي بيتفحص بالبوابة `dev-tests/check_player_matrix.sh` هو إن كل دالة مسجّلة، مش دقة التصنيف.
> دالة جديدة في `PlayerActivity` لازم تتضاف هنا في نفس الـpatch، وإلا البوابة تفشل.

| الدالة | المرحلة / المالك |
|---|---|
| `neoPick` | Classic-only (يتصنّف في مرحلته) |
| `abClear` | Classic-only (يتصنّف في مرحلته) |
| `abSet` | Classic-only (يتصنّف في مرحلته) |
| `abTick` | Classic-only (يتصنّف في مرحلته) |
| `addBuf` | Classic-only (يتصنّف في مرحلته) |
| `allSentSegs` | Classic-only (يتصنّف في مرحلته) |
| `applyAiOptions` | Classic-only (يتصنّف في مرحلته) |
| `applyBadgeAlpha` | Classic-only (يتصنّف في مرحلته) |
| `applyBoost` | 5 · ControlsKit |
| `applyCard` | Classic-only (يتصنّف في مرحلته) |
| `applyFit` | Classic-only (يتصنّف في مرحلته) |
| `applyFull` | Classic-only (يتصنّف في مرحلته) |
| `applyKeyMode` | Classic-only (يتصنّف في مرحلته) |
| `applyModeCaps` | Classic-only (يتصنّف في مرحلته) |
| `applyNewLink` | 4 · PlaybackFactory |
| `applyPageChrome` | Classic-only (يتصنّف في مرحلته) |
| `applyPreset` | Classic-only (يتصنّف في مرحلته) |
| `applyRemoteSize` | Classic-only (يتصنّف في مرحلته) |
| `applyVolumeP` | 5 · ControlsKit |
| `archiveNow` | 3 · Session |
| `archiveRotate` | 3 · Session |
| `askBgOnExit` | 9 · Continuity |
| `askPhoneRefresh` | Classic-only (يتصنّف في مرحلته) |
| `askVisualExit` | 9 · Continuity |
| `attachBaseContext` | Classic-only (يتصنّف في مرحلته) |
| `audioOnly` | Classic-only (يتصنّف في مرحلته) |
| `audioOnlyOn` | Classic-only (يتصنّف في مرحلته) |
| `audLocalMode` | Classic-only (يتصنّف في مرحلته) |
| `auroraPill` | Classic-only (يتصنّف في مرحلته) |
| `autoEng` | Classic-only (يتصنّف في مرحلته) |
| `badgeHot` | Classic-only (يتصنّف في مرحلته) |
| `balancedPath` | Classic-only (يتصنّف في مرحلته) |
| `balancedWanted` | Classic-only (يتصنّف في مرحلته) |
| `batchDialog` | 3 · Session |
| `batchStyled` | 3 · Session |
| `beginTranslate` | 6 · JoyKit-translation |
| `boostDbText` | 5 · ControlsKit |
| `brainTick` | 2 · Hub |
| `buildPlayer` | Classic-only (يتصنّف في مرحلته) |
| `buildRemotePlayer` | Classic-only (يتصنّف في مرحلته) |
| `buildYtPage` | Classic-only (يتصنّف في مرحلته) |
| `busyShown` | Classic-only (يتصنّف في مرحلته) |
| `cachedDsf` | 4 · PlaybackFactory |
| `cancelNextUp` | Classic-only (يتصنّف في مرحلته) |
| `cancelTranslate` | 6 · JoyKit-translation |
| `canOverlay` | Classic-only (يتصنّف في مرحلته) |
| `caps` | Classic-only (يتصنّف في مرحلته) |
| `castRecoverOnce` | 4 · PlaybackFactory |
| `castWaitPhone` | 4 · PlaybackFactory |
| `changed` | Classic-only (يتصنّف في مرحلته) |
| `chaptersSheet` | 5 · ControlsKit |
| `checkIdentityDuration` | Classic-only (يتصنّف في مرحلته) |
| `checkStartResult` | Classic-only (يتصنّف في مرحلته) |
| `clearSavedPos` | Classic-only (يتصنّف في مرحلته) |
| `closeAfterPip` | 5 · ControlsKit |
| `closeBatchPanel` | 3 · Session |
| `closeMiniLog` | Classic-only (يتصنّف في مرحلته) |
| `closeNoBg` | Classic-only (يتصنّف في مرحلته) |
| `closeSide` | Classic-only (يتصنّف في مرحلته) |
| `clozeSheet` | 6 · JoyKit-translation |
| `compareVersionsDialog` | Classic-only (يتصنّف في مرحلته) |
| `copyLineText` | Classic-only (يتصنّف في مرحلته) |
| `copySentences` | 3 · Session |
| `copyWholeTranscript` | Classic-only (يتصنّف في مرحلته) |
| `covPct` | Classic-only (يتصنّف في مرحلته) |
| `curEngDia` | Classic-only (يتصنّف في مرحلته) |
| `curFit` | Classic-only (يتصنّف في مرحلته) |
| `curModeKey` | Classic-only (يتصنّف في مرحلته) |
| `cycleFitNow` | Classic-only (يتصنّف في مرحلته) |
| `dailyGoalSheet` | 6 · JoyKit-translation |
| `dataMgmtSheet` | 6 · JoyKit-translation |
| `diagLog` | Classic-only (يتصنّف في مرحلته) |
| `dialectBtn` | 3 · Session |
| `dialectPick` | 3 · Session |
| `dictationSheet` | 8 · JoyKit-study |
| `dismissStrip` | Classic-only (يتصنّف في مرحلته) |
| `dispatchKeyEvent` | Classic-only (يتصنّف في مرحلته) |
| `dispatchTouchEvent` | 5 · ControlsKit |
| `dispRot` | Classic-only (يتصنّف في مرحلته) |
| `dispTr` | Classic-only (يتصنّف في مرحلته) |
| `dlInfo` | Classic-only (يتصنّف في مرحلته) |
| `dlName` | Classic-only (يتصنّف في مرحلته) |
| `dlStart` | Classic-only (يتصنّف في مرحلته) |
| `doExport` | 7 · JoyKit-files |
| `doImport` | 7 · JoyKit-files |
| `doOpen` | Classic-only (يتصنّف في مرحلته) |
| `dotsNow` | Classic-only (يتصنّف في مرحلته) |
| `downloadPopup` | 4 · PlaybackFactory |
| `drawRemoteFrame` | Classic-only (يتصنّف في مرحلته) |
| `dueCardsSheet` | 6 · JoyKit-translation |
| `endButtons` | Classic-only (يتصنّف في مرحلته) |
| `engineAsk` | 3 · Session |
| `engineKick` | 3 · Session |
| `engineStart` | 3 · Session |
| `engineTranscribeStart` | 3 · Session |
| `engSync` | Classic-only (يتصنّف في مرحلته) |
| `enterPageFull` | Classic-only (يتصنّف في مرحلته) |
| `enterPip` | 5 · ControlsKit |
| `episodeSheet` | 9 · Continuity |
| `exitAll` | Classic-only (يتصنّف في مرحلته) |
| `exitPageFull` | Classic-only (يتصنّف في مرحلته) |
| `exitRotateThen` | 5 · ControlsKit |
| `exportLogZip` | 7 · JoyKit-files |
| `exportOriginalSrt` | 7 · JoyKit-files |
| `fadeTo` | Classic-only (يتصنّف في مرحلته) |
| `failWhy` | Classic-only (يتصنّف في مرحلته) |
| `findSidecar` | Classic-only (يتصنّف في مرحلته) |
| `finish` | Classic-only (يتصنّف في مرحلته) |
| `fitNameOf` | 5 · ControlsKit |
| `nextFit` | 5 · ControlsKit |
| `flashCardShow` | 8 · JoyKit-study |
| `flashcardsSheet` | 8 · JoyKit-study |
| `flashFloat` | 8 · JoyKit-study |
| `fmtMS` | Classic-only (يتصنّف في مرحلته) |
| `fmtMs` | Classic-only (يتصنّف في مرحلته) |
| `fmtT` | Classic-only (يتصنّف في مرحلته) |
| `frameJpeg` | 2 · Hub |
| `frameStep` | Classic-only (يتصنّف في مرحلته) |
| `fsPlayDp` | Classic-only (يتصنّف في مرحلته) |
| `fullStop` | Classic-only (يتصنّف في مرحلته) |
| `gateWantOf` | Classic-only (يتصنّف في مرحلته) |
| `ghUpload` | Classic-only (يتصنّف في مرحلته) |
| `glassPanelBg` | 6 · JoyKit-translation |
| `glassPanelOld` | 6 · JoyKit-translation |
| `tvPanelBg` | 6 · JoyKit-translation |
| `grabSurface` | Classic-only (يتصنّف في مرحلته) |
| `gTrTranscript` | Classic-only (يتصنّف في مرحلته) |
| `handoffInfo` | 2 · Hub |
| `hasNextEpisode` | 9 · Continuity |
| `hasSoftSubNow` | 7 · JoyKit-files |
| `hasSubsNow` | Classic-only (يتصنّف في مرحلته) |
| `hiddenReasons` | Classic-only (يتصنّف في مرحلته) |
| `hlsAuto` | 4 · PlaybackFactory |
| `hlsAwareItem` | 4 · PlaybackFactory |
| `hlsForced` | 4 · PlaybackFactory |
| `hlsPick` | 4 · PlaybackFactory |
| `hlsSniffRetryOnce` | 4 · PlaybackFactory |
| `hookRotAnim` | Classic-only (يتصنّف في مرحلته) |
| `initEngine` | 3 · Session |
| `initRemoteEngine` | 3 · Session |
| `isCastSrc` | Classic-only (يتصنّف في مرحلته) |
| `isHlsUrl` | 4 · PlaybackFactory |
| `isLandNow` | Classic-only (يتصنّف في مرحلته) |
| `karaokeMenu` | 6 · JoyKit-translation |
| `killForNewVideo` | Classic-only (يتصنّف في مرحلته) |
| `kindLabel` | Classic-only (يتصنّف في مرحلته) |
| `laneChangedLive` | 3 · Session |
| `laneEngine` | 3 · Session |
| `laneEngines` | 3 · Session |
| `laneEnsureAudio` | 3 · Session |
| `laneEnsureVisual` | 3 · Session |
| `laneHasOld` | 3 · Session |
| `laneLogStart` | 3 · Session |
| `laneModeLine` | 3 · Session |
| `lanePause` | 3 · Session |
| `lanePaused` | 3 · Session |
| `laneRefreshTitle` | 3 · Session |
| `laneRunning` | 3 · Session |
| `laneStart` | 3 · Session |
| `laneStartFlow` | 3 · Session |
| `laneStop` | 3 · Session |
| `laneStopAll` | 3 · Session |
| `laneToggle` | 3 · Session |
| `langPopup` | Classic-only (يتصنّف في مرحلته) |
| `learnBackupExport` | 7 · JoyKit-files |
| `learnSheet` | 6 · JoyKit-translation |
| `learnStatsSheet` | 8 · JoyKit-study |
| `leaveController` | Classic-only (يتصنّف في مرحلته) |
| `libSibs` | Classic-only (يتصنّف في مرحلته) |
| `lineRepeatToggle` | Classic-only (يتصنّف في مرحلته) |
| `listeningSheet` | 6 · JoyKit-translation |
| `liveConf` | 3 · Session |
| `liveFailed` | Classic-only (يتصنّف في مرحلته) |
| `loadChapters` | 5 · ControlsKit |
| `loadEng` | Classic-only (يتصنّف في مرحلته) |
| `localAud` | Classic-only (يتصنّف في مرحلته) |
| `localShapeIsLand` | Classic-only (يتصنّف في مرحلته) |
| `log` | Classic-only (يتصنّف في مرحلته) |
| `logNewSubs` | 3 · Session |
| `loopAllToggle` | 9 · Continuity |
| `loopCycle` | 9 · Continuity |
| `loopLnTick` | 9 · Continuity |
| `loopMode` | 9 · Continuity |
| `loopPlaylistNext` | 9 · Continuity |
| `loopPlaylistStart` | 9 · Continuity |
| `loopPlaylistStop` | 9 · Continuity |
| `loopSave` | 9 · Continuity |
| `loopSet` | 9 · Continuity |
| `loopsSheet` | 9 · Continuity |
| `lyricsSheet` | 6 · JoyKit-translation |
| `makeRetriever` | Classic-only (يتصنّف في مرحلته) |
| `makeSource` | 4 · PlaybackFactory |
| `makeTrRow` | Classic-only (يتصنّف في مرحلته) |
| `marathonSheet` | 6 · JoyKit-translation |
| `markFinished` | Classic-only (يتصنّف في مرحلته) |
| `markNoteSheet` | 6 · JoyKit-translation |
| `maybeAskQuality` | 5 · ControlsKit |
| `maybeEndCheck` | Classic-only (يتصنّف في مرحلته) |
| `maybePrompt` | Classic-only (يتصنّف في مرحلته) |
| `mediaItemFor` | 4 · PlaybackFactory |
| `mlkitTrTranscript` | Classic-only (يتصنّف في مرحلته) |
| `modeLabelNow` | Classic-only (يتصنّف في مرحلته) |
| `modelsPick` | Classic-only (يتصنّف في مرحلته) |
| `modeName` | Classic-only (يتصنّف في مرحلته) |
| `modeSettings` | 6 · JoyKit-translation |
| `modeShort` | Classic-only (يتصنّف في مرحلته) |
| `morphText` | Classic-only (يتصنّف في مرحلته) |
| `mtParityAttach` | Classic-only (يتصنّف في مرحلته) |
| `mtParityDetach` | Classic-only (يتصنّف في مرحلته) |
| `natStyle` | Classic-only (يتصنّف في مرحلته) |
| `natSub` | Classic-only (يتصنّف في مرحلته) |
| `netBase` | 4 · PlaybackFactory |
| `netDialog` | Classic-only (يتصنّف في مرحلته) |
| `netEntries` | Classic-only (يتصنّف في مرحلته) |
| `netStallWatch` | Classic-only (يتصنّف في مرحلته) |
| `nextUpTick` | 9 · Continuity |
| `notice` | Classic-only (يتصنّف في مرحلته) |
| `noticePopup` | Classic-only (يتصنّف في مرحلته) |
| `notifTitle` | Classic-only (يتصنّف في مرحلته) |
| `offerLinkRefresh` | 4 · PlaybackFactory |
| `oldKindName` | Classic-only (يتصنّف في مرحلته) |
| `onActivityResult` | Classic-only (يتصنّف في مرحلته) |
| `onBackPressed` | Classic-only (يتصنّف في مرحلته) |
| `onBytesTransferred` | Classic-only (يتصنّف في مرحلته) |
| `onChaptersReady` | 5 · ControlsKit |
| `onConfigurationChanged` | 3 · Session |
| `onCreate` | Classic-only (يتصنّف في مرحلته) |
| `onDestroy` | Classic-only (يتصنّف في مرحلته) |
| `onDraw` | Classic-only (يتصنّف في مرحلته) |
| `onLowMemory` | Classic-only (يتصنّف في مرحلته) |
| `onNewIntent` | Classic-only (يتصنّف في مرحلته) |
| `onPause` | Classic-only (يتصنّف في مرحلته) |
| `onPictureInPictureModeChanged` | Classic-only (يتصنّف في مرحلته) |
| `onRemoteChange` | Classic-only (يتصنّف في مرحلته) |
| `onResume` | 9 · Continuity |
| `onStart` | Classic-only (يتصنّف في مرحلته) |
| `onStop` | Classic-only (يتصنّف في مرحلته) |
| `onTransferEnd` | Classic-only (يتصنّف في مرحلته) |
| `onTransferInitializing` | Classic-only (يتصنّف في مرحلته) |
| `onTransferStart` | Classic-only (يتصنّف في مرحلته) |
| `onTrimMemory` | Classic-only (يتصنّف في مرحلته) |
| `onUserLeaveHint` | Classic-only (يتصنّف في مرحلته) |
| `openNextSheet` | 6 · JoyKit-translation |
| `openRailRecent` | 6 · JoyKit-translation |
| `openSettings` | 6 · JoyKit-translation |
| `openYtChannelInMain` | 6 · JoyKit-translation |
| `openYtPageVideo` | 6 · JoyKit-translation |
| `paintAud` | Classic-only (يتصنّف في مرحلته) |
| `paintModePill` | Classic-only (يتصنّف في مرحلته) |
| `paintNotices` | Classic-only (يتصنّف في مرحلته) |
| `paintQual` | Classic-only (يتصنّف في مرحلته) |
| `paintSpeedBar` | 5 · ControlsKit |
| `parseATracks` | Classic-only (يتصنّف في مرحلته) |
| `parseChapters` | 5 · ControlsKit |
| `parseClockMs` | 5 · ControlsKit |
| `partFrac` | 4 · PlaybackFactory |
| `partReprepare` | 4 · PlaybackFactory |
| `partTick` | 4 · PlaybackFactory |
| `pauseTranslate` | 6 · JoyKit-translation |
| `pickQualityOnce` | 5 · ControlsKit |
| `pinPickedQ` | Classic-only (يتصنّف في مرحلته) |
| `pipNow` | 5 · ControlsKit |
| `pipRect` | 5 · ControlsKit |
| `placeCard` | Classic-only (يتصنّف في مرحلته) |
| `planSig` | Classic-only (يتصنّف في مرحلته) |
| `playerDuration` | Classic-only (يتصنّف في مرحلته) |
| `playNextYt` | Classic-only (يتصنّف في مرحلته) |
| `position` | Classic-only (يتصنّف في مرحلته) |
| `probeBody` | 4 · PlaybackFactory |
| `pushNotif` | Classic-only (يتصنّف في مرحلته) |
| `qualCount` | Classic-only (يتصنّف في مرحلته) |
| `queueAdd` | 9 · Continuity |
| `queueCurrent` | 9 · Continuity |
| `queueInfo` | 2 · Hub |
| `queueSheet` | 9 · Continuity |
| `rAct` | 2 · Hub |
| `railCustom` | Classic-only (يتصنّف في مرحلته) |
| `railShouldSeeAlso` | Classic-only (يتصنّف في مرحلته) |
| `railShouldShowChan` | Classic-only (يتصنّف في مرحلته) |
| `railToggle` | Classic-only (يتصنّف في مرحلته) |
| `rateSheet` | 6 · JoyKit-translation |
| `rcClick` | 2 · Hub |
| `rcPmCol` | 2 · Hub |
| `rcPmList` | 2 · Hub |
| `rcPmOpen` | 2 · Hub |
| `rcPmPick` | 2 · Hub |
| `rcPmRun` | 2 · Hub |
| `readerSearchResults` | Classic-only (يتصنّف في مرحلته) |
| `readerSearchSheet` | 6 · JoyKit-translation |
| `readerSheet` | 6 · JoyKit-translation |
| `readyDlgGuard` | 6 · JoyKit-translation |
| `recapDialog` | Classic-only (يتصنّف في مرحلته) |
| `redoExecute` | 3 · Session |
| `redrawLastRemoteFrame` | Classic-only (يتصنّف في مرحلته) |
| `refreshConf` | 3 · Session |
| `refreshList` | Classic-only (يتصنّف في مرحلته) |
| `refreshRail` | Classic-only (يتصنّف في مرحلته) |
| `refreshSize` | Classic-only (يتصنّف في مرحلته) |
| `refRetryOnce` | 4 · PlaybackFactory |
| `remote` | 2 · Hub |
| `remoteBegin` | 2 · Hub |
| `remoteMset` | 2 · Hub |
| `remoteTrGuarded` | 2 · Hub |
| `remoteWatch` | 2 · Hub |
| `repairInBrowser` | Classic-only (يتصنّف في مرحلته) |
| `restoreVersion` | Classic-only (يتصنّف في مرحلته) |
| `resumeSeek` | 5 · ControlsKit |
| `retireEngine` | 3 · Session |
| `returnToOrigin` | Classic-only (يتصنّف في مرحلته) |
| `reverseQuizSheet` | 8 · JoyKit-study |
| `rHls` | 4 · PlaybackFactory |
| `rmChoose` | Classic-only (يتصنّف في مرحلته) |
| `rmSendVolume` | 5 · ControlsKit |
| `rmVolumeKey` | 5 · ControlsKit |
| `rotateVideoNow` | 5 · ControlsKit |
| `rpc` | Classic-only (يتصنّف في مرحلته) |
| `rpcBg` | Classic-only (يتصنّف في مرحلته) |
| `rQuals` | Classic-only (يتصنّف في مرحلته) |
| `rSetQ` | Classic-only (يتصنّف في مرحلته) |
| `rState` | 2 · Hub |
| `runningKinds` | Classic-only (يتصنّف في مرحلته) |
| `runPlan` | Classic-only (يتصنّف في مرحلته) |
| `runPlanCore` | Classic-only (يتصنّف في مرحلته) |
| `runTool` | Classic-only (يتصنّف في مرحلته) |
| `runVisualOnly` | 6 · JoyKit-translation |
| `saveCurrentLine` | Classic-only (يتصنّف في مرحلته) |
| `savedLinesSheet` | 6 · JoyKit-translation |
| `saveLineAudio` | Classic-only (يتصنّف في مرحلته) |
| `saveRangeAudio` | Classic-only (يتصنّف في مرحلته) |
| `saveRecent` | Classic-only (يتصنّف في مرحلته) |
| `saveRecentForce` | Classic-only (يتصنّف في مرحلته) |
| `saveShot` | Classic-only (يتصنّف في مرحلته) |
| `saveYtProg` | Classic-only (يتصنّف في مرحلته) |
| `say` | 6 · JoyKit-translation |
| `seedLoggedSubs` | 3 · Session |
| `seekFirstLine` | 5 · ControlsKit |
| `sendToTv` | Classic-only (يتصنّف في مرحلته) |
| `sentencesReport` | 3 · Session |
| `sentKey` | Classic-only (يتصنّف في مرحلته) |
| `sentSearch` | Classic-only (يتصنّف في مرحلته) |
| `setBoostPct` | 5 · ControlsKit |
| `setBuffering` | 4 · PlaybackFactory |
| `setLock` | 5 · ControlsKit |
| `setQualLabel` | Classic-only (يتصنّف في مرحلته) |
| `setSleepTimer` | 5 · ControlsKit |
| `applyRepeat` | 5 · ControlsKit |
| `setSpeedFull` | 5 · ControlsKit |
| `setSpeedSt` | 5 · ControlsKit |
| `setStopAt` | Classic-only (يتصنّف في مرحلته) |
| `setTouchLock` | 5 · ControlsKit |
| `sfApply` | Classic-only (يتصنّف في مرحلته) |
| `sfChip` | Classic-only (يتصنّف في مرحلته) |
| `sfEngId` | Classic-only (يتصنّف في مرحلته) |
| `sfEngineChoice` | 3 · Session |
| `sfEngName` | Classic-only (يتصنّف في مرحلته) |
| `sfGo` | Classic-only (يتصنّف في مرحلته) |
| `sfHard` | Classic-only (يتصنّف في مرحلته) |
| `sfKillNative` | Classic-only (يتصنّف في مرحلته) |
| `sfLiveText` | Classic-only (يتصنّف في مرحلته) |
| `sfNativeCount` | Classic-only (يتصنّف في مرحلته) |
| `sfNativeCountNow` | Classic-only (يتصنّف في مرحلته) |
| `sfNote` | Classic-only (يتصنّف في مرحلته) |
| `sfPct` | Classic-only (يتصنّف في مرحلته) |
| `sfPickFile` | Classic-only (يتصنّف في مرحلته) |
| `sfPlanNote` | Classic-only (يتصنّف في مرحلته) |
| `sfRun` | Classic-only (يتصنّف في مرحلته) |
| `sfSidecar` | Classic-only (يتصنّف في مرحلته) |
| `sfSideName` | Classic-only (يتصنّف في مرحلته) |
| `sfStartLive` | Classic-only (يتصنّف في مرحلته) |
| `sfStopLive` | Classic-only (يتصنّف في مرحلته) |
| `sfTranslationsDialog` | 6 · JoyKit-translation |
| `shadowTick` | Classic-only (يتصنّف في مرحلته) |
| `shadowToggle` | Classic-only (يتصنّف في مرحلته) |
| `shareFullAudio` | Classic-only (يتصنّف في مرحلته) |
| `shareQuoteCard` | Classic-only (يتصنّف في مرحلته) |
| `shBtn` | Classic-only (يتصنّف في مرحلته) |
| `shChip` | Classic-only (يتصنّف في مرحلته) |
| `shChipLp` | Classic-only (يتصنّف في مرحلته) |
| `shConfirm` | 3 · Session |
| `shDialog` | Classic-only (يتصنّف في مرحلته) |
| `shDuo` | Classic-only (يتصنّف في مرحلته) |
| `shField` | Classic-only (يتصنّف في مرحلته) |
| `shFlow` | Classic-only (يتصنّف في مرحلته) |
| `shHead` | Classic-only (يتصنّف في مرحلته) |
| `shNote` | Classic-only (يتصنّف في مرحلته) |
| `shouldAskResume` | 9 · Continuity |
| `showChannelSheet` | 6 · JoyKit-translation |
| `showChars` | 6 · JoyKit-translation |
| `showChrome` | 6 · JoyKit-translation |
| `showCompare` | 6 · JoyKit-translation |
| `showContinueSheet` | 6 · JoyKit-translation |
| `showNextUp` | 6 · JoyKit-translation |
| `shownKinds` | 6 · JoyKit-translation |
| `showSeeAlso` | 6 · JoyKit-translation |
| `showSheet` | 6 · JoyKit-translation |
| `showSubsSheet` | 6 · JoyKit-translation |
| `showTermCard` | 8 · JoyKit-study |
| `shRow` | Classic-only (يتصنّف في مرحلته) |
| `shSection` | Classic-only (يتصنّف في مرحلته) |
| `silenceSkipEnsureScan` | Classic-only (يتصنّف في مرحلته) |
| `silenceSkipToggle` | Classic-only (يتصنّف في مرحلته) |
| `silentRecapture` | 4 · PlaybackFactory |
| `silSkipTick` | Classic-only (يتصنّف في مرحلته) |
| `sleepDialog` | 5 · ControlsKit |
| `sleepFire` | 5 · ControlsKit |
| `slowReplayLine` | Classic-only (يتصنّف في مرحلته) |
| `setRequestedOrientation` | Classic-only (يتصنّف في مرحلته) |
| `localTryDock` | 9 · Continuity |
| `smoothRotation` | Classic-only (يتصنّف في مرحلته) |
| `snapFrame` | Classic-only (يتصنّف في مرحلته) |
| `softSubBust` | 7 · JoyKit-files |
| `songSkipTick` | Classic-only (يتصنّف في مرحلته) |
| `speedNow` | 5 · ControlsKit |
| `speedPanel` | 5 · ControlsKit |
| `srtCheck` | 7 · JoyKit-files |
| `srtSoon` | 7 · JoyKit-files |
| `stallWho` | Classic-only (يتصنّف في مرحلته) |
| `startActivity` | Classic-only (يتصنّف في مرحلته) |
| `startActivityForResult` | Classic-only (يتصنّف في مرحلته) |
| `startBalanced` | Classic-only (يتصنّف في مرحلته) |
| `startBoth` | Classic-only (يتصنّف في مرحلته) |
| `startDownload` | 4 · PlaybackFactory |
| `startEngine` | 3 · Session |
| `startFresh` | Classic-only (يتصنّف في مرحلته) |
| `startGateAsk` | 3 · Session |
| `startGateAskCore` | 3 · Session |
| `startKara` | Classic-only (يتصنّف في مرحلته) |
| `startKaraJob` | Classic-only (يتصنّف في مرحلته) |
| `startLinkRefresh` | 4 · PlaybackFactory |
| `startRemoteFrames` | Classic-only (يتصنّف في مرحلته) |
| `startTranslation` | 3 · Session |
| `startVisualCore` | 6 · JoyKit-translation |
| `startVisualNow` | 6 · JoyKit-translation |
| `startVoice` | Classic-only (يتصنّف في مرحلته) |
| `startVoiceJob` | Classic-only (يتصنّف في مرحلته) |
| `startYtPend` | Classic-only (يتصنّف في مرحلته) |
| `statTick` | Classic-only (يتصنّف في مرحلته) |
| `status` | Classic-only (يتصنّف في مرحلته) |
| `stepEpisode` | 9 · Continuity |
| `stepOrSeek` | 5 · ControlsKit |
| `stopBtn` | Classic-only (يتصنّف في مرحلته) |
| `stopTask` | Classic-only (يتصنّف في مرحلته) |
| `stopVoice` | Classic-only (يتصنّف في مرحلته) |
| `stripLoad` | Classic-only (يتصنّف في مرحلته) |
| `studioAsk` | Classic-only (يتصنّف في مرحلته) |
| `subAddGot` | 6 · JoyKit-translation |
| `subAlignRun` | 6 · JoyKit-translation |
| `subApplied` | 6 · JoyKit-translation |
| `subCands` | 6 · JoyKit-translation |
| `subCountNow` | 6 · JoyKit-translation |
| `subDiag` | 6 · JoyKit-translation |
| `subFromPhone` | 2 · Hub |
| `subHunt` | 6 · JoyKit-translation |
| `subImport` | 7 · JoyKit-files |
| `subImported` | 2 · Hub |
| `subLogKey` | 6 · JoyKit-translation |
| `subNet` | 6 · JoyKit-translation |
| `subPosExtra` | 6 · JoyKit-translation |
| `subSafeTick` | 6 · JoyKit-translation |
| `subStudio` | 6 · JoyKit-translation |
| `swapVideo` | Classic-only (يتصنّف في مرحلته) |
| `switchAlt` | Classic-only (يتصنّف في مرحلته) |
| `switchAudio` | Classic-only (يتصنّف في مرحلته) |
| `switchLocalAudio` | Classic-only (يتصنّف في مرحلته) |
| `switchToAudio` | Classic-only (يتصنّف في مرحلته) |
| `switchYt` | Classic-only (يتصنّف في مرحلته) |
| `syncSessionToEngine` | 3 · Session |
| `syncStep` | 7 · JoyKit-files |
| `syncTxFlag` | 7 · JoyKit-files |
| `sysAsrTest` | 7 · JoyKit-files |
| `taskCount` | Classic-only (يتصنّف في مرحلته) |
| `termName` | 8 · JoyKit-study |
| `titleWithSummary` | Classic-only (يتصنّف في مرحلته) |
| `toggleFs` | Classic-only (يتصنّف في مرحلته) |
| `toggleFsLocal` | Classic-only (يتصنّف في مرحلته) |
| `toggleLog` | Classic-only (يتصنّف في مرحلته) |
| `toggleMiniLog` | Classic-only (يتصنّف في مرحلته) |
| `togglePlay` | 5 · ControlsKit |
| `toggleSyncStrip` | Classic-only (يتصنّف في مرحلته) |
| `toggleYtMode` | Classic-only (يتصنّف في مرحلته) |
| `toneInstrOf` | Classic-only (يتصنّف في مرحلته) |
| `touchSubs` | 3 · Session |
| `translateInBackground` | 6 · JoyKit-translation |
| `transQuizSheet` | 8 · JoyKit-study |
| `trBuild` | 6 · JoyKit-translation |
| `trDp` | 6 · JoyKit-translation |
| `trEnsureBtn` | 6 · JoyKit-translation |
| `trIsTx` | 6 · JoyKit-translation |
| `trLaneSheet` | 3 · Session |
| `trLiveApply` | 6 · JoyKit-translation |
| `trLiveApplyNow` | 6 · JoyKit-translation |
| `trMarkParens` | 6 · JoyKit-translation |
| `trRefresh` | 6 · JoyKit-translation |
| `trSection` | 6 · JoyKit-translation |
| `trSectionEnforce` | 6 · JoyKit-translation |
| `trSettings` | 6 · JoyKit-translation |
| `trSettingsDefaultsSheet` | 6 · JoyKit-translation |
| `trSettingsV2` | 6 · JoyKit-translation |
| `trShortTr` | 6 · JoyKit-translation |
| `trToggle` | 6 · JoyKit-translation |
| `trToolsSheet` | 6 · JoyKit-translation |
| `trTranslatorSheet` | 6 · JoyKit-translation |
| `trWizard` | 6 · JoyKit-translation |
| `tvChromeGate` | Classic-only (يتصنّف في مرحلته) |
| `tvCycleSpeed` | 5 · ControlsKit |
| `tvDigit` | Classic-only (يتصنّف في مرحلته) |
| `tvEngineGuard` | 3 · Session |
| `tvGateClosed` | Classic-only (يتصنّف في مرحلته) |
| `tvHasSentences` | 3 · Session |
| `tvHasVersions` | Classic-only (يتصنّف في مرحلته) |
| `tvInBadges` | Classic-only (يتصنّف في مرحلته) |
| `tvInitBar` | Classic-only (يتصنّف في مرحلته) |
| `tvInside` | Classic-only (يتصنّف في مرحلته) |
| `tvIsChrome` | Classic-only (يتصنّف في مرحلته) |
| `tvJump` | Classic-only (يتصنّف في مرحلته) |
| `tvMoreDialog` | Classic-only (يتصنّف في مرحلته) |
| `tvTrPanel` | Classic-only (يتصنّف في مرحلته) |
| `tvGrid` | Classic-only (يتصنّف في مرحلته) |
| `tvTabRows` | Classic-only (يتصنّف في مرحلته) |
| `tvNativeTexts` | Classic-only (يتصنّف في مرحلته) |
| `tvOverlayFocused` | Classic-only (يتصنّف في مرحلته) |
| `tvProgTr` | Classic-only (يتصنّف في مرحلته) |
| `tvRing` | Classic-only (يتصنّف في مرحلته) |
| `tvScrubDone` | Classic-only (يتصنّف في مرحلته) |
| `tvSeek` | 5 · ControlsKit |
| `tvSetSpeed` | 5 · ControlsKit |
| `tvSfShort` | Classic-only (يتصنّف في مرحلته) |
| `tvSleepDialog` | 5 · ControlsKit |
| `tvSleepLabel` | 5 · ControlsKit |
| `tvSleepLeftMin` | 5 · ControlsKit |
| `tvSnapChrome` | Classic-only (يتصنّف في مرحلته) |
| `tvSpeedDialog` | 5 · ControlsKit |
| `tvSrcIsNet` | Classic-only (يتصنّف في مرحلته) |
| `tvSubDialog` | Classic-only (يتصنّف في مرحلته) |
| `tvSubPage` | Classic-only (يتصنّف في مرحلته) |
| `tvSubsAvailable` | Classic-only (يتصنّف في مرحلته) |
| `tvSubScale` | Classic-only (يتصنّف في مرحلته) |
| `tvSubShift` | Classic-only (يتصنّف في مرحلته) |
| `tvSubSourcesMulti` | 4 · PlaybackFactory |
| `tvSubTracksDialog` | Classic-only (يتصنّف في مرحلته) |
| `tvTrColor` | Classic-only (يتصنّف في مرحلته) |
| `tvTrLabel` | Classic-only (يتصنّف في مرحلته) |
| `tvUpTick` | Classic-only (يتصنّف في مرحلته) |
| `tvVolume` | 5 · ControlsKit |
| `tvWarmApply` | Classic-only (يتصنّف في مرحلته) |
| `updateTr` | Classic-only (يتصنّف في مرحلته) |
| `updateTrChip` | Classic-only (يتصنّف في مرحلته) |
| `updVis` | Classic-only (يتصنّف في مرحلته) |
| `v469AutoNext` | Classic-only (يتصنّف في مرحلته) |
| `v469Tick` | Classic-only (يتصنّف في مرحلته) |
| `versionsDialog` | Classic-only (يتصنّف في مرحلته) |
| `versionsPopup` | Classic-only (يتصنّف في مرحلته) |
| `videoId` | Classic-only (يتصنّف في مرحلته) |
| `videoWordsSheet` | 8 · JoyKit-study |
| `videoWordsShow` | 8 · JoyKit-study |
| `vidInfoSheet` | 6 · JoyKit-translation |
| `vidMarkAdd` | Classic-only (يتصنّف في مرحلته) |
| `vidMarksSheet` | 6 · JoyKit-translation |
| `vidNames` | Classic-only (يتصنّف في مرحلته) |
| `vidNamesCached` | 4 · PlaybackFactory |
| `vidStatsSheet` | 8 · JoyKit-study |
| `visConfNow` | 3 · Session |
| `visLog` | Classic-only (يتصنّف في مرحلته) |
| `visLogBody` | Classic-only (يتصنّف في مرحلته) |
| `visualBegin` | 6 · JoyKit-translation |
| `visualDialog` | 6 · JoyKit-translation |
| `visualKeysOk` | 6 · JoyKit-translation |
| `visualLogDialog` | 6 · JoyKit-translation |
| `visualModelPick` | 6 · JoyKit-translation |
| `visualOptionsDialog` | 6 · JoyKit-translation |
| `visualRedoClear` | 3 · Session |
| `visualScopeChanged` | 6 · JoyKit-translation |
| `visualSentencesReport` | 3 · Session |
| `visualSnap` | 6 · JoyKit-translation |
| `visualSnapBack` | 6 · JoyKit-translation |
| `visualStart` | 6 · JoyKit-translation |
| `voiceMenu` | Classic-only (يتصنّف في مرحلته) |
| `volTotal` | Classic-only (يتصنّف في مرحلته) |
| `wantFull` | Classic-only (يتصنّف في مرحلته) |
| `warmRailCache` | 4 · PlaybackFactory |
| `webId` | Classic-only (يتصنّف في مرحلته) |
| `webReadyNote` | Classic-only (يتصنّف في مرحلته) |
| `webRegister` | Classic-only (يتصنّف في مرحلته) |
| `webSnap` | Classic-only (يتصنّف في مرحلته) |
| `weeklyCardShare` | Classic-only (يتصنّف في مرحلته) |
| `wipeVisualReal` | 6 · JoyKit-translation |
| `wordBookSheet` | 8 · JoyKit-study |
| `wordGapSheet` | 8 · JoyKit-study |
| `wordLookup` | 8 · JoyKit-study |
| `wordOrderSheet` | 8 · JoyKit-study |
| `wordPickSheet` | 8 · JoyKit-study |
| `wordSentenceSheet` | 3 · Session |
| `wrapOn` | Classic-only (يتصنّف في مرحلته) |
| `ytAnimTo` | 4 · PlaybackFactory |
| `ytApplyDrag` | 4 · PlaybackFactory |
| `ytAudioUrl` | 4 · PlaybackFactory |
| `ytBusy` | 4 · PlaybackFactory |
| `ytCanScrollUp` | 4 · PlaybackFactory |
| `ytCommitMini` | 4 · PlaybackFactory |
| `ytDragDown` | 4 · PlaybackFactory |
| `ytDragEnd` | 4 · PlaybackFactory |
| `ytDragMove` | 4 · PlaybackFactory |
| `ytDragReset` | 4 · PlaybackFactory |
| `ytDragStart` | 4 · PlaybackFactory |
| `ytHost` | 4 · PlaybackFactory |
| `ytItemFromIntent` | 4 · PlaybackFactory |
| `ytMiniScale` | 4 · PlaybackFactory |
| `ytMiniTy` | 4 · PlaybackFactory |
| `ytPageH` | 4 · PlaybackFactory |
| `ytPageTouch` | 4 · PlaybackFactory |
| `ytRotAnimOn` | 4 · PlaybackFactory |
| `ytSilentRetryOnce` | 4 · PlaybackFactory |
| `ytTryDock` | 4 · PlaybackFactory |
| `ytVideoTrackOn` | 4 · PlaybackFactory |
| `compactPanel` | Classic-only (يتصنّف في مرحلته) |
| `dubArmed` | Classic-only (يتصنّف في مرحلته) |
| `dubToggle` | Classic-only (يتصنّف في مرحلته) |
| `dubBtnMode` | Classic-only (يتصنّف في مرحلته) |
| `dubLabel` | Classic-only (يتصنّف في مرحلته) |
| `dubNewVideo` | Classic-only (يتصنّف في مرحلته) |
| `dubForceMsa` | Classic-only (يتصنّف في مرحلته) |
| `dubStartNow` | Classic-only (يتصنّف في مرحلته) |
| `dubStopAll` | Classic-only (يتصنّف في مرحلته) |
| `dubFreshAsk` | Classic-only (يتصنّف في مرحلته) |
| `dubFreshGo` | Classic-only (يتصنّف في مرحلته) |
