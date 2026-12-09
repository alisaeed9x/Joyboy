# DECISIONS.md (المرحلة 0: سجل القرارات، بدون أي تغيير كود)
Base: v1725 / 774cc8b0. Paths under app/src/main/java/com/tttt/subtitler/. Extracted by grep/python scripts, line numbers are from that commit. Not run on a device.
Reading rule for Stage 1-5: a row's "owner" column is the ONLY place the decision may be computed after the stage named in 0D.

## 0A. Decision ledger
Columns: decision | computed at | stored at (key / runtime field) | read at | where they disagree | single owner.

1. Active section (audio / visual / hardsub-OCR): computed Player.trSection 4126 (from SourceMode), trSectionEnforce 4132 (called 4272, 4292, 4631, 4662 only); stored tr_section (writers Player 290, 4182, 4278, 4616, EngGemPlug 92), tr_src via SourceMode; read Player 4064, 4103, 4174. Disagree: tr_section is a preference copy; portrait setTab 4274, landscape setMode 4614, defaults row 4182 and visualStart 290 each switch it differently (F03/F04). Owner: TrState.section (derived from source, never stored separately).
2. Source plan (what a start runs): SourceMode.startPlan (SourceMode.kt), SourceMode.get; stored tr_src (writers SourceMode.kt:24, TrWizard 23, Presets 27, EngineCfg 45-47, EngGemPlug 80/89); read Player 3192 (beginTranslate), 8674/8675/9112/9114 (autoTr), 285 (visualStart), 10784. Disagree: legacy HARDSUB member still written by TrWizard.commitSource and migrations; TrProfile.restore writes tr_src with Cfg.put (bypasses SourceMode.set) (F14). Owner: SourceMode (keep), written only through TrState.
3. Active engine: EngineRegistry.current/select (EngineRegistry.kt, key engine_id); writers: EngineRegistry.select, Player 4180/4262/4429/4880 (each plus mt_tr_mode), TrProfile.restore 135, engineStart 4775, engineTranscribeStart 4800, applyPreset; per-source memory tr_audio_engine_id (writers 4265, 4283, 4290, 4432, 4623, 4629; read only 4289, 4628) and visual_engine_id (writers 4288, 4627, 4652; read EngineRegistry 61/76, Player 4649). Disagree: remote "eng" 4880 does not clear tr_audio_engine_id (F05); defaults row 4180 does not clear either memory (F03). Owner: EngineSelect.set(id, origin).
4. Engine allowed on this device (TV rule): EnginePlug.tvOk, EngineRegistry.tvPlug 96, enginesFor 97, Player.tvEngineGuard 3154; applied at 3166 (beginTranslate), 4769 (engineStart), 4796 (engineTranscribeStart), 3960. NOT applied: hardSubStart 1407, visualStart 285, applyPreset 10826 (fresh and HARD_ID), BgTranslate 311, TrProfile.restore 135 (F02). Owner: EngineSelect.allowed(device) used inside the door and inside select.
5. Model / language choice: per-engine cfg (EngineRegistry.cfg().key("model"), setChoice, choiceValue), localModelAskIfNeeded 3228, startBlockReason EngineRegistry 133 (called from beginTranslate and BgTranslate 311 only; visual uses conf.visKeys 10792 and VisualMode 483/569). Disagree: three different "missing key" messages (F25). Owner: StartGuard.blockReason(plan).
6. Speed (fastmode / tr_bal / tr_one): writers Core 76, EngGemPlug 135-138 (presets), Player 4180, 4250-4252 (portrait), 4409-4411 (landscape), 4862 (rSetSpeed remote), TrProfile.restore 135; readers EngGemEngine 60/98/111/909, Player 197, 3358, 3944, 4247, 4406, TrProfile 103. Plus per-engine memory eng_<id>_spd. Four setters (F06). Owner: EngineSpeed.set(engine, level) writing the memory and the live keys together.
7. Dialect / MSA: writers conv_dialect (Main 362, Player 1129, 1130, 1715, 10932, 10933, TrProfile 80/81/135, TrWizard 151) and lang (Main 196, Player 3124, TrProfile 79, TrWizard 151); tr_dia_last (TrProfile 78 only, read only by profile); eng_<id>_dia memory; readers 33 sites for conv_dialect. Two keys (lang, conv_dialect) mirror one decision, TrProfile.dialect uses conv_dialect.ifBlank(lang). Owner: TrProfile.applyDialect (already exists, make it the only writer; callers above call it).
8. Transcribe-only: three stores: tr_kind (writers Player 1410, 4800, TrProfile 86-88; reader TrProfile.kind 41, Player.trIsTx 4004, syncTxFlag 3076), TrWizard.savedPlan().only / tr_s_only (writers TrProfile 91, TrWizard 156/169; readers TrWizard 109/168, curModeKey ~4830, engineStart prevOnly 4781), tr_mode_id=modeTxOnly (writers LegacyMigrations 10, Player 4780, 4802, 4874, 4915, 4919, TrWizard 194/298; readers Strict.kt 8, Player 3300), runtime engine.transOnly (set 3079, 10803, 10827). VisualMode never reads any of them (F17/F18). Owner: TrState.kind, others derived.
9. Visual scope / hardsub language: EnginePlug.visualScope(), EngineRegistry.visionScope 66, visionHardLang 70 (plug textVal hlang, EngGemPlug 128-133); changed via visualScopeChanged (Player ~300). No Cfg key of its own at top level. Owner: stays in plug, read only through EngineRegistry.visionScope().
10. Translator for transcripts (hardsub/OCR/subtitle file): translatorChooser (Player ~1400), TrRouter.translateAs, hardSubStart(translator); stored nowhere (asked every time). Owner: StartReq.translator.
11. Ask pre-start questions: flags trAsked (3069, set 674, 677-678, 745, 3169-3185 and many dialog callbacks), offboardJustPicked (1552, set 4272, 4662, 4896, 3170-3183), startWhere (3260), keepAsked local 3169; plus softAskedFor 4115, askSaved 7310. Cleared at 3185 / 3170 / timer trAskedClear 3070 only (F24). Owner: StartReq(asked: AskState) created per start, no fields.
12. Start armed / changed: planSig 3300 + appliedSig 10802; TrProfile.dirty 119; sk signature lists 4064 and 4103 (copy-pasted, contain dead tr_method). Owner: TrState.signature() single list.
13. Effective config snapshot for the engine: Cfg.snapshot into conf at 7287, liveConf 4852 (also engine.applyConf + fastTr.applyConf; called 3197, 4945), inline copies runPlanCore 10815, applyPreset 10834, runVisualOnly 10785, startVisualNow 10791, BgTranslate 301. Only liveConf refreshes fastTr (F20). Owner: ConfSnapshot.refresh().
14. Saved-profile apply: TrProfile.save (callers 4180, 4189, 4244, 4401, 4866, 4888, 4891) / restore (7287 onCreate, 9174 initEngine unless engineSwitchRebuild); keys list TrProfile 30 includes tr_src and tr_section; hardSubStart writes tr_kind that a later save() persists (F12). Owner: ProfileSnapshot with a write whitelist and a "touched after snapshot" rule.
15. Per-video overrides: TrLib.meta ovModel/ovDialect applied in BgTranslate 301-310 only; foreground path ignores them. Owner: ConfSnapshot.forVideo(vid) used by both.
16. Remote-vs-local execution: Player.remote flag; beginTranslate 3165 -> remoteBegin 468 (engine.resume to TV); TV side rAct 674-747 and rpc engine.* 529-555 call beginTranslate/pauseTranslate; RemoteEngine proxies. Disagree: pause/resume chips and remote tr_pause/engine.pause are audio-only (F11). Owner: StartReq.origin + one stop/pause door.
17. Preset (name vs behavior): TrPresets.all / apply (Presets.kt); preset "full" named audio+visual writes tr_src=visual (F13). OPEN DECISION, proposer: parent relaying Ali's question, owner of decision: Ali. Nothing changed until answered. Options: (a) rename/describe as visual, (b) make it really run audio+visual (new behavior, needs Ali's spec).
18. Pause / resume / stop: pauseTranslate 3309 (audio only; callers 547, 743, 1313, 1890, 2878, 3462, 3511, 3967, 10728, 10784, 11330), cancelTranslate 3665 (handles visual; callers 744, 3695, 4707), visual.stop at 19 sites. Owner: TrState.pause/stop covering audio+visual.

## 0B. Actions and entry points (caller lists from grep, second pass included)
Start doors and their callers (line numbers, Player.kt):
- beginTranslate: 548 (rpc engine.resume), 677-678, 745 (remote tr_*), 1528, 2878 (menu "tr"), 3098/3114/3124/3129/3181/3202/3211/3254/3255 (internal dialog callbacks), 3170, 3462/3511/3967/4048/4093 (chips), 3596, 3659, 4272, 4662 (sheets), 4896 (remote begin), 8674, 9113 (autoTr), 9130, 9289 (pendingBegin), 9865, 10817 (runPlanCore), 10840 (applyPreset). 33 sites.
- startVisualNow: 302, 3295 (dead), 8675, 9114, 10786. visualStart: 291, 9235, 9237, 10795, 11150, 11221, 11228, 11234. runVisualOnly: 3194, 4046, 4091, 10683, 10703, 10783, 10832. hardSubStart: 1402, 1404, 1408. engineStart: 675, 3944, 3960, 4020, 4763. engineTranscribeStart: 742, 3946, 4020. translateInBackground: 746, 1927, 3972, 7750, 7868, 8481, 9878, 10057, 10258. trFresh: 679. applyPreset: 1747 (sfHard), 10814. runPlan: 4785, 4804, 10688, 10692.
Gates and their callers: startGateAsk 291, 1408, 1753, 3170, 10783. syncTxFlag 3096, 3197, 3617, 4061, 4099. liveConf 3197, 4945. tvEngineGuard 3166, 4769, 4796. trSectionEnforce 4272, 4292, 4631, 4662. syncSessionToEngine 3161, 3189, 4180, 4266, 4433, 4886.
Stop/pause: pauseTranslate (list in 0A-18), cancelTranslate 744/3695/4707, visual.stop 19 sites.

Prerequisite matrix (Y done, N missing, own = private copy, via = inherited through beginTranslate):
| entry | conflict gate | key | model | offline | conf refresh | session sync | tx flag | section/source | asked flags | dialect | speed | plan/profile | log | UI |
| beginTranslate audio path | Y 3170 | Y | Y | Y | Y liveConf 3197 | Y 3161/3189 | Y | reads SourceMode | Y | n/a | n/a | n/a | Y | Y |
| beginTranslate visual-only (srcPlan.audio false, returns at 3194 BEFORE liveConf/syncTx/key/model/offline) | Y | N (own conf.visKeys) | N | N | own snapshot | Y 3189 | N | Y | partial | N | N | N | Y | Y |
| hardSubStart "vision" | own 1408 | N | N | N | via runVisualOnly | N | N (writes tr_kind) | N (SourceMode.set in applyPreset) | N | N | N | N | Y | Y |
| hardSubStart OCR ("task") | own | N | N | N | N | N | N | N | N | N | N | N | Y | Y |
| visualStart (menu buttons) | own 291 | N | N | N | N | N | N | writes tr_section+SourceMode | auto only | N | N | N | Y | Y |
| runVisualOnly / startVisualNow | own 10783 | conf.visKeys | N | N | own snapshot | N | engine.transOnly=false | via | N | N | N | N | Y | Y |
| applyPreset normal | via 10840 | via | via | via | inline (no fastTr) | via | via (F22) | N | N | N | N | TrPresets.apply | Y | Y |
| applyPreset fresh | N | N | N | N | inline | N | N | N | N | N | N | same | Y | Y |
| applyPreset HARD_ID | via runVisualOnly | via | N | N | own | N | N | SourceMode.set | N | N | N | same | Y | Y |
| engineStart / engineTranscribeStart | via runPlan->beginTranslate | needKey audio only | via | via | via | via | via | reads SourceMode | N | N | N | TrWizard.save BEFORE gates (F19) | Y | Y |
| remote begin (phone controlling TV) | n/a (TV side beginTranslate) | n/a | n/a | n/a | n/a | n/a | n/a | n/a | sets trAsked+offboardJustPicked | n/a | n/a | n/a | Y | Y |
| remote tr_* on TV | via | via | via | via | via | via | via | via | trAsked 1.5s timer | N | N | N | Y | Y |
| chips resume 3462/3511/3967 | via | via | via | via | via | via | via | via | N | N | N | N | Y | Y |
| chips pause | n/a | n/a | n/a | n/a | n/a | n/a | n/a | audio only | n/a | n/a | n/a | n/a | Y | Y |
| autoTr 8674/9113 | via beginTranslate(auto) | via | via | via | via | via | via | startPlan | auto | n/a | n/a | n/a | Y | Y |
| autoTr visual 8675/9114 | N | conf.visKeys | N | N | own | N | N | startPlan | N | n/a | n/a | n/a | Y | Y |
| pendingBegin 9289 | via | via | via | via | via | via | via | via | restores pendingAsked | n/a | n/a | n/a | Y | Y |
| trFresh | via | via | via | via | via | via | explicit syncTx 3096 | via | trAsked=true | n/a | n/a | n/a | Y | Y |
| sheet startNow 4264/4662 | via | via | via | via | via | via | via | trSectionEnforce | trAsked+picked | n/a | n/a | n/a | Y | Y |
| BgTranslate.startNow | N | Y 311 (current engine only) | Y | N | own snapshot | own session | N (F23) | audio only (Player guard, not BgTranslate) | N | per-video override | per-video | N | Y | notification |
| MusicUi:903 | music-specific path, not part of the translation ledger | | | | | | | | | | | | | |

## 0C. Key families
Raw writer/reader counts (script output, regex based, misses dynamic keys):
tr_src | W(7): EngGemPlug.kt:80, EngGemPlug.kt:89, EngineCfg.kt:45, EngineCfg.kt:46, EngineCfg.kt:47, SourceMode.kt:24, TrWizard.kt:23 | R(9): EngGemPlug.kt:79, EngGemPlug.kt:88, EngineCfg.kt:38, EngineCfg.kt:39, Player.kt:4064, Player.kt:4103, Presets.kt:27, SourceMode.kt:12, TrProfile.kt:30
tr_section | W(5): EngGemPlug.kt:92, Player.kt:290, Player.kt:4182, Player.kt:4278, Player.kt:4616 | R(5): EngGemPlug.kt:91, Player.kt:4064, Player.kt:4103, Player.kt:4174, TrProfile.kt:30
tr_kind | W(5): Player.kt:1410, Player.kt:4800, TrProfile.kt:86, TrProfile.kt:87, TrProfile.kt:88 | R(5): Player.kt:4064, Player.kt:4103, TrProfile.kt:30, TrProfile.kt:41, TrProfile.kt:101
engine_id | W(0):  | R(3): EngineRegistry.kt:8, TrProfile.kt:30, TrProfile.kt:102
visual_engine_id | W(3): Player.kt:4288, Player.kt:4627, Player.kt:4652 | R(3): EngineRegistry.kt:61, EngineRegistry.kt:76, Player.kt:4649
tr_audio_engine_id | W(6): Player.kt:4265, Player.kt:4283, Player.kt:4290, Player.kt:4432, Player.kt:4623, Player.kt:4629 | R(2): Player.kt:4289, Player.kt:4628
tr_mode_id | W(8): LegacyMigrations.kt:10, Player.kt:4780, Player.kt:4802, Player.kt:4874, Player.kt:4915, Player.kt:4919, TrWizard.kt:194, TrWizard.kt:298 | R(5): EngineCfg.kt:16, Player.kt:3300, Strict.kt:8, TrWizard.kt:120, TrWizard.kt:281
tr_s_only | W(3): TrProfile.kt:91, TrWizard.kt:156, TrWizard.kt:169 | R(2): TrWizard.kt:109, TrWizard.kt:168
fastmode | W(15): Core.kt:76, EngGemPlug.kt:135, EngGemPlug.kt:136, EngGemPlug.kt:137, EngGemPlug.kt:138, Player.kt:4180, Player.kt:4250, Player.kt:4251, Player.kt:4252, Player.kt:4409, Player.kt:4410, Player.kt:4411 … | R(17): EngGemEngine.kt:60, EngGemEngine.kt:98, EngGemEngine.kt:111, EngGemEngine.kt:909, EngineCfg.kt:16, Main.kt:180, Main.kt:181, Main.kt:185, Main.kt:379, Player.kt:197, Player.kt:3944, Player.kt:4064 …
tr_bal | W(14): EngGemPlug.kt:135, EngGemPlug.kt:136, EngGemPlug.kt:137, EngGemPlug.kt:138, Player.kt:4180, Player.kt:4250, Player.kt:4251, Player.kt:4252, Player.kt:4409, Player.kt:4410, Player.kt:4411, Player.kt:4862 … | R(12): EngGemEngine.kt:60, EngGemEngine.kt:111, EngineCfg.kt:16, Player.kt:197, Player.kt:3358, Player.kt:3944, Player.kt:4064, Player.kt:4103, Player.kt:4247, Player.kt:4406, TrProfile.kt:30, TrProfile.kt:103
tr_one | W(4): EngGemPlug.kt:135, EngGemPlug.kt:136, EngGemPlug.kt:137, EngGemPlug.kt:138 | R(3): EngineCfg.kt:16, TrProfile.kt:30, TrProfile.kt:103
conv_dialect | W(10): Main.kt:362, Player.kt:1129, Player.kt:1130, Player.kt:1715, Player.kt:10932, Player.kt:10933, TrProfile.kt:80, TrProfile.kt:81, TrProfile.kt:135, TrWizard.kt:151 | R(33): BgTranslate.kt:337, Player.kt:507, Player.kt:1071, Player.kt:1901, Player.kt:3368, Player.kt:4064, Player.kt:4103, Player.kt:4176, Player.kt:4180, Player.kt:4188, Player.kt:4246, Player.kt:4400 …
lang | W(4): Main.kt:196, Player.kt:3124, TrProfile.kt:79, TrWizard.kt:151 | R(30): Core.kt:164, Core.kt:194, EngSenseVoice.kt:63, EngSenseVoice.kt:77, GhAudio.kt:112, LiveCaption.kt:236, Main.kt:190, Player.kt:656, Player.kt:1237, Player.kt:3106, Player.kt:4064, Player.kt:4103 …
tone_strength | W(5): Main.kt:345, Player.kt:790, Player.kt:1716, TrProfile.kt:94, TrWizard.kt:295 | R(13): BgTranslate.kt:341, Player.kt:506, Player.kt:1901, Player.kt:4064, Player.kt:4103, Player.kt:9208, Player.kt:11307, SubFileTr.kt:194, TrProfile.kt:30, TrProfile.kt:74, TrProfile.kt:105, TrWizard.kt:131 …
tr_dia_last | W(1): TrProfile.kt:78 | R(2): TrProfile.kt:30, TrProfile.kt:107
visual_scope | W(0):  | R(0): 
vscope | W(0):  | R(0): 
hlang | W(0):  | R(5): EngGemPlug.kt:128, EngGemPlug.kt:131, EngGemPlug.kt:132, EngGemPlug.kt:133, EngineRegistry.kt:73
trstart | W(0):  | R(2): Player.kt:3275, Presets.kt:28
tr_method | W(3): LegacyMigrations.kt:10, Main.kt:389, TrWizard.kt:151 | R(2): Player.kt:4064, Player.kt:4103
mt_tr_mode | W(8): LegacyMigrations.kt:9, LegacyMigrations.kt:10, LegacyMigrations.kt:11, LegacyMigrations.kt:12, Player.kt:4180, Player.kt:4262, Player.kt:4429, Player.kt:4880 | R(0): 
preset_last | W(1): Presets.kt:49 | R(1): EngGemPlug.kt:51
trp_saved | W(0):  | R(1): TrProfile.kt:28
dual_listen | W(2): EngGemPlug.kt:135, EngGemPlug.kt:136 | R(5): EngGemEngine.kt:1931, EngGemPlug.kt:70, EngineCfg.kt:16, TrProfile.kt:30, TrProfile.kt:104
tx_then_tr | W(3): Player.kt:194, Player.kt:4464, Player.kt:4891 | R(2): EngGemEngine.kt:62, Player.kt:4463
start_where | W(0):  | R(0): 
base_lang | W(1): Main.kt:369 | R(3): BgTranslate.kt:331, Main.kt:69, Player.kt:3220
model | W(15): EngGroqApi.kt:154, EngGroqApi.kt:176, EngGroqPlug.kt:42, EngGroqPlug.kt:177, EngGroqPlug.kt:181, EngineApi.kt:149, LidDetect.kt:108, Player.kt:203, Player.kt:3114, Player.kt:4340, Player.kt:4552, Player.kt:4894 … | R(20): EngGemPlug.kt:58, EngGroqPlug.kt:23, EngGroqPlug.kt:41, EngGroqPlug.kt:158, EngMoon.kt:46, EngMoon.kt:67, EngineCfg.kt:16, EngineRegistry.kt:133, Player.kt:3108, Player.kt:3203, Player.kt:4064, Player.kt:4103 …

Families: source/section {tr_src, tr_section, visual_engine_id, tr_audio_engine_id, engine_id}; kind/dialect {tr_kind, tr_s_only, tr_mode_id, lang, conv_dialect, tone_strength, tr_dia_last}; speed {fastmode, tr_bal, tr_one, eng_<id>_spd, eng_<id>_dia}; profile {trp_<key>, trp_saved}; presets {preset_last, kmode, chunk, ahead, nmain, nback, prefine, hitiming, soundtags}.
Write-only: mt_tr_mode (8 writers, 0 readers), trp_saved read only by TrProfile, tr_dia_last (profile only), engine_id (accessed through EngineRegistry.KEY constant, so literal counts understate). Read-only: trstart (Presets 28 writes through a map; no UI writer), hlang (plug-owned). Dead: tr_method (written 3, read only inside the dirty-signature lists), visual_scope/vscope/start_where do not exist as keys. Mirrored: lang + conv_dialect; engine_id + tr_audio_engine_id + visual_engine_id + mt_tr_mode; tr_kind + tr_s_only + tr_mode_id; every profile key mirrored by trp_*; speed keys mirrored by eng_<id>_spd. Ambiguous encoding: fastmode/tr_bal/tr_one "0"/"1" strings vs Pipe.speedOf int 0/1/2 (rSetSpeed 4862); lang "فصحى" vs conv_dialect "" for MSA (TrProfile.modeOf 33).
Whole-repo scan: 278 Cfg keys, 15 write-only, 54 read-only (raw list in the report attachment; regex scan).

## 0D. Target design (names, per stage)
Stage 1 (tests, no behavior change): pure functions in a new file StartLogic.kt (also in app/kt_manifest.txt): effectiveSection(source), startPlan(source), engineAllowed(tvDevice, tvOk), startBlockReason(needsKey, keyCount, modelMissing), armChanged(sigNow, sigApplied), resolveTx(tr_kind, savedOnly, modeTxOnly); table test StartLogicTest covering section x engine x dialect x run state x device x online x origin, known-wrong cases as expected failures naming F-ids.
Stage 2: object TrState { section, source, engine, kind; setSection(), setEngine(origin), setKind(), pause(), stop() } and EngineSelect/EngineSpeed owners; deletes the 4 helper copies (engSync/setSpeedSt/loadEng/selectEng x2), mt_tr_mode writes, remote eng/spd/dia copies, defaults-row duplicate.
Stage 3: Player.startTranslation(req: StartReq(source, kind, translator, origin, asked)) as the only door; beginTranslate/hardSubStart/visualStart/runVisualOnly/applyPreset-fresh/engineStart/engineTranscribeStart/Bg become thin callers; fixed gate order: remote, TV, startGate, offline, offboard, sync, block, conf refresh, tx flag, start. Deletes dead 3295 and 3275 branches, second startGateAsk in visualStart.
Stage 4: ConfSnapshot.refresh() and ProfileSnapshot (whitelist + touched rule), one sync owner for remote/TV; deletes inline Cfg.snapshot copies, duplicate sk lists, tr_method reads.
Stage 5: delete write-only keys after migration flags; CI guard script check_decision_owners.sh (no direct Cfg.put of owned keys outside owners; no second startGateAsk caller); AI_GUIDE.md bug-fix protocol.
Rules kept: Arabic strings, persisted key names unchanged (idempotent flagged migrations only), no new libraries, Eng files never name other engines.

## Merge with the parallel ledger (Claude, relayed by Ali, WhatsApp wamid ...QTVDMEYxNDAz... at 6:46 PM) — v1727
Provenance tags: [J] found by this agent, [C] found by the parallel ledger, [J+C] both. [C] items marked "checked" were re-read by this agent in code after the merge; "relayed" items were not.
Added from [C] into this ledger:
- F26 [C, checked] D-TX: engineStart (4767) leaves tr_kind alone and TrWizard plan only=false; runPlanCore 10811 sets engine.transOnly=pl.only (false); then beginTranslate liveConf/syncTxFlag (3197) resets transOnly from trIsTx() = tr_kind. With tr_kind="transcribe" saved, "ترجم بـX" transcribes. Same mechanism as F22. Owner: TrState.kind (D8). Needs device confirmation.
- F27 [C, checked] Start-block check x3 in one audio chain: engineStart needKey 4771, beginTranslate startBlockReason 3203, startEngine 9125-9130 (own startBlockReason). Different messages possible. Owner: StartGuard.
- F28 [C, checked] autoTr condition duplicated at 8674-8675 and 9112-9114 (same predicates, drift risk). Owner: TrState.autoStartPlan().
- F29 [C, relayed] Hand-written key lists: sk x2 (4064/4103, [J+C]), TrProfile.keys 30, BrainRpc.allowed deny lists (BrainRpc.kt 195-201; sync of trp_*/eng_* to TV is not blocked by an explicit rule; this agent saw the deny lists but did not trace each key). Owner: SettingsRegistry (new, see 0D).
- F30 [C, checked] Resume branch 3291: if planSig(savedPlan) != appliedSig then runPlanCore(sp,false) re-applies the saved plan over what the sheet changed since pause. Confidence M (needs device).
- F23 widened [C, checked]: translateInBackground (4987) has no startGateAsk, no TV guard, no conf refresh and checks conf.keys/backup (possibly stale) at 4988. Owner: door.
- D12 flags: [C] lists 8 ask-flags (trAsked, offboardJustPicked, pendingAsked, startWhere, askSaved, softAskedFor, gateOldKey, readyDlg) vs 4 listed above; use the 8. D19 RunState: 11 runtime fields (engineStarted, engine.userPaused, trPct, visual.running, fastTr, handedOff, pendingBegin, freshOnce, sfBusy, alignBusy, netBusy) with no state object. D10: visual_engine_id decision is near dead (only one plug has imageIn) but writes/clears remain; candidate for deletion in Stage 5. Visual scope key is e.gemini.vscope (plug namespace) [C].
- D6 [C]: applySpeedPreset (EngineRegistry) and TrProfile.restore do not write eng_<id>_spd/dia memory, so a later engine switch can restore an older speed.
- Counts differ by scanner: [C] 306 literal keys, 17 write-only, 65 read-only; [J] 278 keys, 15 write-only, 54 read-only. Both regex-based; treat as lower bounds.
Found only by [J] (kept): F12 hardsub tr_kind persisted by save(); F13 preset "full" (open decision, Ali); F18 visual loop never reads kind; F19 plan saved before gates; F20 fastTr not refreshed by inline snapshots; F21 fresh preset bypasses all gates; F24 stale offboardJustPicked; F25 visualStart without key check; F22 preset vs tr_kind; matrix rows for BgTranslate/applyPreset variants.
Found only by [C] (now added): F26-F30 above, D-TX named explicitly.
Scope not covered by either ledger: Model Center downloads, subtitle editing, browser/YouTube, PiP/onPause/onDestroy details, remote RPC outside rAct/engine.*.
Stage 1 entry point stays: StartLogic.kt pure functions (0D), plus a case table that includes F26/D-TX as an expected failure.

## Findings appendix
# Joyboy v17.25 integration review (Part 1) - PARTIAL, read-only, nothing run on a device
Base: origin/main 774cc8b0. Paths under app/src/main/java/com/tttt/subtitler/. Confidence: H = both ends read, M = one end read / inferred, L = hypothesis.
Passes done: 1 (partial for 1b: regex key scan), 2 (traced by reading, not run), 3 (all classes touched, none exhaustive), 4 for each finding. Unread in depth: RemoteClient key sync internals, trSettings dialog bodies. 25 findings; confidence M/L ones are marked.

## Findings
F01 | high | H | Start doors drift. beginTranslate Player.kt:3164 runs remote, tvEngineGuard, startGateAsk, offline/offboard ask, syncSessionToEngine, softGate, liveConf, syncTxFlag, startBlockReason. hardSubStart Player.kt:1407 has only its own startGateAsk; no TV guard, no syncTxFlag, no liveConf, no block check. visualStart :285 has a 2nd startGateAsk. Repro: on TV/any device pick hardsub from the menu -> engine rules skipped. Fix: one door (Stage 3). Siblings: runVisualOnly 10782, startVisualNow 10789, applyPreset/runPlanCore 10800+, trFresh 3092, MusicUi:903, remote "begin".
F02 | high | H | tvEngineGuard (3154) is called only inside beginTranslate (TV rule "Gemini only"). Presets 10813-10828, hardSub, visual paths, TrProfile.restore (engine_id from saved trp_*) can leave a non-tvOk engine selected on TV. Fix: guard inside the single door + in select().
F03 | med | H | "Switch section" has 4 copies: portrait setTab ~4274, landscape setMode ~4614 (early return after selectEngine), defaults row 4182, visualStart 290. Defaults row does NOT switch engine, NOT clear tr_audio_engine_id, NOT clear visual_engine_id -> section label and engine disagree. Fix: TrState.setSection.
F04 | med | H | trSectionEnforce (4132) is called only from sheet startNow (4264) and 4662; not from beginTranslate nor main button. Repro: set section via defaults row, press main button -> runs previous source. Fix: enforce in door.
F05 | med | H | Remote "eng" case (4880-4893) does not clear tr_audio_engine_id, while sheets do (4265/4432). Stale audio-engine memory later overrides the user's choice. Siblings: remote "spd"/"dia" re-implement setSpeedSt/loadEng (rSetSpeed 4862).
F06 | med | H | Helpers engSync/setSpeedSt/loadEng/selectEng duplicated: portrait 4246-4262, landscape 4400-4428 (selectEngine), defaults row 4180, remote 4880. Already drifted (F05). Fix: one EngineSelect owner.
F07 | med | H | Dead code: after engine start in beginTranslate (~3295) startVisualNow is unreachable (srcPlan.audio==true implies visual==false). Fix: delete.
F08 | low | H | `trstart` is never written by a UI path (only Presets.kt:28 sets "1"); branch `else if (posNow > 2000L)` at 3275 is effectively unreachable. Fix: delete after characterization test.
F09 | low | H | tr_method written (Main.kt:389, TrWizard.kt:151, LegacyMigrations), never read; only in sk dirty lists Player 4064/4103. Fix: drop from lists, keep migration.
F10 | low | H | mt_tr_mode written 4x (Player 4180, 4262, 4429, 4880), read only by a one-time migration. Fix: stop writing.
F11 | med | H | Pause/resume chips (3462/3511/3967/4048/4093) call beginTranslate/pauseTranslate; pauseTranslate (3309) pauses only the audio engine. In visual-only source the pause chip does nothing to the visual loop. Fix: TrState.pause covers both.
F12 | med | H | hardSubStart writes Cfg tr_kind directly (1410). TrProfile.save() (called by paintSave on any later sheet change) snapshots it into trp_tr_kind, so a one-off hardsub "transcribe only" becomes the saved mode and is restored on every new video (Player 9174). Repro: hardsub -> transcribe only, then change speed chip, open next video. Fix: hardsub carries kind in the plan, not Cfg.
F13 | med | H | Preset "full" (Presets.kt:39) is named "شاملة (صوت + بصري)" but mk(...vis=true) writes tr_src=visual, i.e. audio off. Name/description and behavior disagree; also the hybrid mode is removed. Fix: rename/describe as visual (decision for Ali) or make vis=false. Also "fast" says no visual and writes audio, OK.
F14 | med | M | TrProfile.keys (30) include tr_src and tr_section; restore() writes them with Cfg.put, bypassing SourceMode.set (which also handles HARDSUB legacy). Restore runs in initEngine (9174) and onCreate (7287). Repro: save in visual, change in remote, new video -> source flips back. Fix: Stage 4 snapshot owner decides what restore may touch.
F15 | low | H | sk dirty-signature lists at 4064 and 4103 are copy-pasted (portrait/landscape); any new key must be added twice (tr_method already stale). Fix: one list.
F16 | low | M | 3 "asked" flags (trAsked, offboardJustPicked, keepAsked, 3169-3170) are per-call locals/fields guarding dialogs; interplay with startGateAsk in visualStart can double-prompt. Fix: single gate-state in TrState.
F17 | high | H | Two sources of truth for transcribe-only: Cfg tr_kind (TrProfile.kind, Player trIsTx 4004), TrWizard.savedPlan().only / tr_s_only (curModeKey ~4830), and tr_mode_id=modeTxOnly (Strict.id). engineStart (4767) copies prevOnly from savedPlan; engineTranscribeStart (4795) writes tr_kind only when audioPlan. Repro: transcribe via remote tr_gem_audio then translate from sheet -> UI label (trIsTx) and plan (savedPlan.only) can disagree. Fix: TrState.kind single owner, others derived.
F18 | high | M | VisualMode.kt has no read of tr_kind / transOnly (grep empty). hardSubStart(how="vision") writes tr_kind then sfHard -> applyPreset(HARD_ID) -> runVisualOnly; the "تفريغ بس" vs "تفريغ + ترجمة" choice therefore changes only a saved key, not what the visual loop does. Repro: hardsub-vision -> "تفريغ بس": visual still translates. Fix: pass kind to visual start (StartReq) or hide the choice. (M: relies on grep, device behavior not seen.)
F19 | med | H | engineStart (4767-4790) calls TrWizard.save(savePl) and cfg tr_mode_id before runPlan -> beginTranslate gates. If user cancels at startGateAsk/offline ask, the saved plan/mode already changed. Siblings: engineTranscribeStart 4803.
F20 | med | H | runPlanCore (10801+) and applyPreset (10826+) refresh conf with inline Cfg.snapshot + engine.applyConf, but not fastTr.applyConf; liveConf (4852) does both. Repro: change preset while the fast translator object is alive -> fastTr keeps old conf. Also startVisualNow/runVisualOnly snapshot conf only. Fix: one refreshConf().
F21 | high | H | applyPreset(fresh=true) (10838) goes to redoGo/engine.redoAll directly: no startGateAsk, no tvEngineGuard, no startBlockReason, no syncTxFlag. Repro: pick preset with "من الأول" with key missing -> redo starts without the block message. Fix: door.
F22 | med | M | applyPreset sets engine.transOnly=false (10827) but TrPresets.apply never touches tr_kind; beginTranslate->syncTxFlag (3076) sets transOnly back from tr_kind. Repro: tr_kind=transcribe, apply "fast" preset -> still transcribes. Fix: preset declares kind or door resets explicitly.
F23 | med | M | BgTranslate (301-311) builds conf from Cfg.snapshot and checks only startBlockReason of the current engine. It never sets transOnly and never checks audio caps/source. Player.translateInBackground guards (4992-4993: audio plan, engine.transOnly) but other callers of BgJobs/startNow (queue, library) do not. Repro: tr_kind=transcribe, queue a background job from library -> full translation. Fix: StartReq carries kind+source for bg too.
F24 | low | M | offboardJustPicked: "begin" RPC (4896) and startWhere dialogs set it true; it is cleared only at 3174/3183/3170. Any return before 3183 that is not the gate (e.g. remote early exits, logArcPlay at 3166) leaves it set -> next start skips the offboard question once. Fix: scoped token in StartReq.
F25 | low | M | visualStart (285) from the visual menu buttons has no key check (startVisualNow checks conf.visKeys at 10792); it relies on VisualMode.start vision()==null path (VisualMode 483/569). Different messages for the same missing key depending on button. Fix: door.
Siblings of F11 found in remote: rAct tr_pause (743) and engine.pause (547) call pauseTranslate (audio only); tr_cancel (744) is OK (cancelTranslate handles visual).
Mechanical scan: 278 Cfg keys, 15 write-only (ext_primary, tr_dia_last profile-only, sub_font, lib_last, tr_sheet_v2 ...), 54 read-only (regex scan, misses dynamic keys; raw /tmp/keys.json). Candidates for Stage 5 deletion only after manual check.

## Proposed invariants
I1 one start door; I2 TV rule enforced inside select()+door; I3 section+source+engine change only via TrState.setSection; I4 persisted keys written only by their owner; I5 restore never overrides a choice made after the snapshot; I6 pause/stop cover audio+visual.
## Patch plan
Stages 1-5 as in DECISIONS.md. Quick-fix candidates (F05, F12, F13) are folded into stages 2-4 so no extra build.

## 6ب. قرار ١٩: «فيه ترجمة قديمة» (v1742)
- القرار: `TrPure.oldRunPolicy(existing, wanted, wantedDone)`. المالك الوحيد للتنفيذ: `Player.startGateAsk` (+ `replaceOld`). أنواع المعروض: audio · visual · soft · file (`TrPure.shownKinds`).
- القاعدة: نفس النوع ناقص = يكمّل · نفس النوع كامل = شيت 100% · نوع تاني = سؤال واحد (بدّل / اعرض الجديدة وسيب القديمة مخفية / إلغاء). مفيش مسح من غير نسخة في 🗂 (`replaceSavesCopy`). البصري بيتخبّى بس.
- السوفت صب: `TrPure.softAct(sf_policy, hasSoft, alreadyChosen)`. `sf_policy` 0 اسأل (افتراضي بقرار علي) · 1 تلقائي · 2 تجاهل. مش بيتزامن مع التلفزيون (قاعدة device) ومش في البروفايل، قرار الأأمن، علي يقدر يعترض.
- ممنوع: سؤال أو مسح للترجمة القديمة برا `startGateAsk`/`replaceOld`.

## 6ج. قرار ٢٠: سؤال نقطة البدء واحد + تسجيل تغيير المصدر (v1744)
- القرار: «من هنا ولا من الأول» مالكه الوحيد سؤال الباب (v1717) جوه `Player.startTranslation`. دايالوج v1376 في `trMainClick` اتشال: كان بيسأل نفس السؤال مرتين ورا بعض، وبيظهر في الوضع البصري اللي مالوش السؤال ده، واختيار «من هنا» فيه كان بيغلّب إجابة الباب (`trHere`).
- `TrState.setSource(src, from)`: أي تغيير فعلي في `tr_src` بيتسجّل في اللوج بمصدره (تبديل القسم · بريست باسمه · معالج الترجمة · استرجاع بروفايل). تغيير خيار القراءة البصرية بيتسجّل من نقاط الواجهة (صف البورتريه + شيت اللاندسكيب + المعالج)، وخانات المحرك كمان.
- حارس OCR: أرضية `ocr_guard_floor` في Cfg (بتنجو من مسح الموديل) — بعد تعطيل سابق، أول تهيئة بعد إعادة التنزيل تبدأ بالوضع الآمن (خيط واحد) بدل الوضع العادي اللي كرّش.
- `KeyStatus`: ممنوع اختبار مفاتيح تلقائي عند بناء صف الإعدادات (كان ٧ طلبات شبكة عند فتح التطبيق) — الاختبار بإجراء المستخدم بس.
- ممنوع: سؤال «منين أبدأ» تاني في أي مدخل بدء؛ أي كاتب جديد لـ`tr_src` لازم يعدّي `from` واضح.

## 6د. قرار ٢١: مفيش استكمال لترجمات سابقة (v1745، قرار علي 12/6 1:00ص)
- القرار (حرفيًا): «امنع إن البرنامج يبقى فيه ترجمات سابقة — كل مرة أخش أترجم كأنها أول مرة. الاستثناء الوحيد: ترجمة أنا طلبتها في الخلفية، دي بس اللي تتحفظ وتكمل».
- المالك الوحيد: `useSaved` في `Player.initEngine` (خيط تحميل البيانات). المحفوظ بيتحمّل بس لو: (أ) مهمة خلفية للفيديو (`BgJobs.isActive` أو العلامة الدايمة `bg_req:<vid>` اللي `BgJobs.enqueue` بيكتبها) أو (ب) إعادة بناء جوه نفس الجلسة بعد ما الترجمة اشتغلت فيها (إلغاء/تبديل محرك — `sessTr`). غير كده المحرك بيبدأ فاضي ولوج «🆕 الترجمة بتبدأ نضيفة».
- اتشال: سطر «♻ مكملين/كمّلنا المحفوظة من غير سؤال» (كان بيتطبع حتى من غير استكمال فعلي) و`peekSaved` من المشغّل. استكمال موضع التشغيل (آخر مكان وقوف) مش جزء من القرار ده ولسه شغّال.
- ممنوع: تحميل ترجمة محفوظة عند فتح فيديو برا الاستثناءين. (نسخ 🗂 والمكتبة مالهاش علاقة بالقرار.)

## 6هـ. قرار ٢٢: الإلغاء ماينفعش يتخانق مع بدء جديد (v1745)
- `cancelTranslate` بيرفع `cancelling` لحد ما الخيط الخلفي يخلص؛ `startTranslation` بيرفض البدء أثناءه برسالة «لسه بيتلغي». السبب: لوج 17.44 00:59:00 → نهاية الإلغاء عملت initEngine فقتلت الترجمة اللي بدأت.
- سطر «▶ طلب بدء الترجمة» بقى فيه `باب=` (BUTTON/RUN_VISUAL/PANEL) و«تلقائي».

## 6و. قرار ٢٣: اختيار OCR من الوضع البصري بيدخل مباشرة (v1745، بطلب علي 1:02ص)
- `Player.ocrDirect`: شيب/كارت «OCR / هارد سب» في تاب البصري بيبدأ OCR على طول (تفريغ + ترجمة بمترجم التفريغ المختار `TrRouter.chosen`) من غير حوار «جوجل ولا OCR» ولا حوار تفريغ/مترجم. لو الموديل مش منزّل بيفتح مركز الموديلات. قوايم 🔤 التانية (الهارد صب من القايمة) لسه بالحوارين.

## 6ز. قرار ٢٤: السوفت صب (ملف الترجمة) اتشال نهائيًا (v1746، قرار علي 12/6 1:01ص)
- القرار (حرفيًا): «امسح الميزة دي من الكود» (بعد سكرينشوت شيت «ملف ترجمة للفيديو ده»). ده بيلغي قرار «اسألني» (12:05) وبند 6ب بتاع `sf_policy`/`softAct` — كلود كان على صح في v1743.
- v1746 (مرحلة أ، فك التوصيل): `mediaItemFor` ما بيلزقش ملف ترجمة جنب الفيديو تاني (كان السبب في ظهور «اتحدد: ….srt» وcue غريب فوق ترجمة الصوت) · `hasSoftSubNow()` = false دايمًا · شيل أوامر الريموت subnet/subhunt/subalign/subfile/sfgo + شيل أزرار ➕ و CC-badge من الشريط + شيل اختيار الاستيراد (طلبات 9/41).
- لسه (مرحلة ب): حذف الدوال/الملفات الميتة (`Sub*.kt` ما عدا SubStyle/SubtitleView اللي مالهمش علاقة، `SrtWriter` لو ملوش استخدام تاني، `sfRun`/`subFileDialog`/`subSelectSheet`…، فحص `SubSidecar` في CastServer، إعداد `auto_sub`) على دفعات بعد ما كل بيلد يخضر. «ترجمات الفيديو (قديم + جديد)» (النسخ) لسه موجودة — قرار نسخ 🗂 منفصل ومعلّق عند علي.
- ممنوع: أي مدخل يفتح/يختار/يترجم ملف ترجمة خارجي، أو يلزق ملف ترجمة جنب الفيديو في المشغّل.


## 6ح (v1747) — الوضع البصري: مفتاح لكل دقيقة
- القرار (علي 1:01ص): عنده ٦ مفاتيح؛ كل مفتاح ياخد دقيقة فيديو كاملة، يخلصها، وبعدين ياخد اللي بعدها (زي باتشات وضع الصوت).
- التنفيذ: الطابور بيتقسم بدقيقة الفيديو (`minuteOf`)؛ `doMinute` بيمسك مفتاح واحد للدقيقة ويبعت مجموعاتها (٦ فريمات للطلب) ورا بعض بنفس المفتاح (`doSub(pinMode)`)، وبعدين يحرّره. التوازي بين الدقايق = عدد المفاتيح (حد أقصى ٨). حماية 429 والـ pauseUntil والراحة بين الطلبات زي ما هي.
- هاردسب بس (OCR-شبكة): ما اتغيرش.

## 6ط (v1749) — كراش nLoad النيتف في OCR (Infinix X6885 / MediaTek / أندرويد 16)
- لوج علي (v17.47، 01:47:18): الوضع الآمن شغّال ومع ذلك CRASH_NATIVE بعد «nLoad بيبدأ». يعني العطل جوه تهيئة onnxruntime نفسها مش في إعدادات الخيوط.
- الإجراء: حارس إشارات (SIGSEGV/SIGILL/SIGBUS/SIGFPE) حوالين OcrLib.nLoad: لو العطل على نفس الخيط (الوضع الآمن = خيط واحد) بيرجع 0 والسبب في اللوج (إشارة + code + عنوان + المكتبة والإزاحة) بدل قفل التطبيق. الجذر الحقيقي هيبان في اللوج الجاي. ما اتجرّبش على جهاز.
- ممنوع: تغيير نسخة onnxruntime أو عملية منفصلة (مكتبات/Gradle/Manifest) من غير موافقة علي.

## 6ي (v1750) — عزل تهيئة OCR في عملية منفصلة
- القرار: وسيط علي أعلن (١:٥٠ص) «امشي في عزل OCR في عملية منفصلة (Manifest + AIDL)». نفّذته بدون AIDL (Messenger) عشان ما نلمسش Gradle (buildFeatures.aidl) — Manifest بس: خدمة OcrProbeService على android:process=":ocrprobe".
- المنطق: قبل أول فتح للموديل، العملية الجانبية بتجرّب نفس nLoad وتفرّغه وترد. لو ماتت (كراش نيتف) التطبيق الرئيسي سليم وOCR بيتعطّل برسالة. النجاح بيتحفظ (ocr_probe_ok) فمفيش اختبار تاني لنفس الملفات. nRun بيفضل في العملية الرئيسية.
- JoyApp بيتخطّى كل التهيئة في العملية الجانبية. onnxruntime ما اتغيّرتش (مفيش مكتبات جديدة).
- ما اتجرّبش على جهاز.

## 6ك (v1752) — تحليل لوج 17.51 (علي، ٣:٣٦م): شغلانة OCR بتقفل البدء
- القرار (علي: أي لصق تحليلي منه = تنفيذ): ١) سؤال البوابة لنوع «شغلانة» OCR فيه «⏹ أوقف الـOCR وابدأ» زي الصوتي والبصري (taskCancel بيوقف HardOcr والمقروء بيتطبّق). الشغلانات التانية (ترجمة نص) لسه «استنى تخلص» لأنها مش قابلة للإيقاف. ٢) engineStart مابيقولش «ترجمة…» لو بوابة البدء منعت (gateBlocked). ٣) تبديل المحرك والـOCR شغّال بيتأجّل (syncDeferred) ويتنفّذ لما الشغلانة تخلص؛ وضغطة شيب على نفس المحرك المختار مابتكتبش إعدادات ولا بتبني جلسة. ٤) لوج OCR كل ٥٪ بعدّاد: فريم · استدعاء OCR · نصوص مقروءة · آخر نص.
- ما اتجرّبش على جهاز. عدد الكتابات على تبديل محرك فعلي (محرك مختلف) لسه بيكتب إعدادات المحرك الجديد مرة واحدة من loadEng؛ ماتّغيّرتش.

## 6ل (v1759) — مسح OCR كامل + مترجم تفريغ لكل محرك (علي ١١:٣٥م)
- القرار: ١) OCR اتمسح بالكامل (HardOcr/MlOcr/OcrProbe + مكتبات ML Kit text-recognition + OcrLib النيتف في svbridge + الواجهة). ٢) ML Kit Translate فاضل. ٣) مترجم التفريغ بعد التفريغ بقى اختيار لكل محرك (مونشاين/سينس فويس): جوجل/جيميناي/ML Kit، المالك TrRouter (`tr.offboard_translator.<id>` والافتراضي العام `tr.offboard_translator` كاحتياطي). «ترجمة النص المفرغ» (تلقائي/تفريغ بس) محفوظ.
- هاردسب بصري فاضل. ما اتجرّبش على جهاز.

## 6م (v1761) — مونشاين اتشال + قراءة هاردسب بـ ML Kit + شاشة «قبل البدء» واحدة (علي ١٢:٣٠م)
- القرار: ١) مونشاين (EngMoon + مكتبة ai.moonshine + LidDetect) اتشال لأنه بطيء — الاعتماد على سينس فويس وجروك وجيميناي. ٢) OCR رجع بتصميم جديد غير القديم: محرك «قراءة الهاردسب» (EngFrameText.kt) بـ ML Kit Text Recognition (لاتيني/ياباني/كوري/صيني — العربي مش مطلوب) بيقرا شريط الترجمة بس ويتخطى الفريمات الثابتة، والترجمة عبر TrRouter زي سينس فويس. أسماء OCR القديمة المحذوفة (HardOcr/MlOcr/OcrProbe…) فاضلة ممنوعة. ٣) أسئلة البدء (مترجم · لغة/موديل · نقطة بدء) بقت شاشة واحدة `preStartSheet` والإجابة محمولة في `StartReq.pre` (مالك واحد) بدل علمين عامين.
- ما اتجرّبش على جهاز.


## 6م (v1763) — قراءة الهاردسب أوفلاين في القسم البصري (علي ١:٢٦ص)
- القرار: المحرك بصري (imageIn) مش صوتي. المالك الواحد للمواضع/الدمج/الفلتر: VisualMode (band + boxes). المحرك بيقرا الشبكة بس (هندسة VisualMode.buildGrid ثابتة: لو اتغيّرت لازم EngFrameText يتحدّث).
- ما اتجرّبش على جهاز.

## v1797 (2026-12-09) — قرار: تسريبات «دوال قرار بلا مُنادٍ» بتاعة المحلّل الليلي

المحلّل الليلي اقترح توصيل أو حذف: TrPure.startDecision + mayClearBeforeStart + transOnlyAfterExplicitStart + oldRunPolicy + sectionEnforce + tvVisionSwitch + engineHeld/canKeepHidden/replaceSavesCopy/replaceClears (١٠ دوال بلا مُنادٍ إنتاج، عليها تستات TrPureTable) + CareApps.grantedSensitiveCount + LearnBackup.unbundle. القرار: **لا توصيل ولا حذف الليلة** — الدوال دي جزء من إعادة الهيكلة المرحلية الموثقة في الملف ده (Stages 0-5، آخرها v1780)، وحذفها هيخبط في شغل معماري شغال عليه عامل موازٍ، وتوصيلها يعني إعادة كتابة Player.startTranslation (أكثر دالة عليها رقع من علي، وفيها مسارات hy/redo/pendingBegin/fullyDone مش مغطاة في نموذج startDecision) من غير اختبار جهاز وعلي نايم. التوصيل لصاحب المعمارية أو لما علي يصحى. PlayerLogic وCoverage مش ميتين أصلًا (مُناديين من BatchExport/ClipAudio وEngGemEngine). الكود الميت تمامًا (٦١ دالة + مفاتيح + موارد) اتمسح فعلًا في v1795-v1797.

---

# قرارات v1823 (تفويض مباشر من علي ٣:٠١م: «ما تاخدش مني قرارات، شوف إيه الأحسن واعمله»)
كل قرار هنا قراري أنا، ومكتوب معاه السبب والبديل اللي رفضته.

## D1 — NewPipeExtractor: ترقية لـ v0.27.1 في بيلد لوحدها
- **القرار:** الترقية من v0.26.5 لـ v0.27.1 في بيلد مستقل (v1823) قبل أي ميزة.
- **السبب:** النسخة الجديدة فيها إصلاحات `n-sig` (توقيع روابط يوتيوب) ودعم تبويبات بودكاست/كورسات وتعليقات لايف شات. لو سبناها، يوتيوب بيكسر لوحده مع أول تغيير من جوجل ومش هنعرف السبب. البيلد المستقل معناه إن الرجوع **سطر واحد** + بيلد واحد، مش تشخيص يوم كامل.
- **البديل المرفوض:** ترقيتها مع ميزات في نفس البيلد — لو كسرت، مش هعرف أميّز السبب بين الميزة والمكتبة.
- **البديل المرفوض ٢:** ما نرقّيش خالص — يعني نستنى يوتيوب يكسر عند المستخدم.
- **التحقق بعد البيلد:** بحث/قنوات/قوايم/تعليقات من مسارات `YtNp.kt` لسه شغالة. سحب الفيديو/الصوت **مش** من المكتبة دي (من `youtubeapi`/MediaServiceCore)، فمسار التشغيل مش متأثر.
- **مفيش دوال مشالة مستخدمة:** اتأكدت بـ `rg` إن `forceFetchIosClient`/`getIosUserAgent`/`isAndroidStreamingUrl`/`InnertubeClientRequestInfo`/`PoTokenProvider` مش موجودين في الكود.

## D2 — Preset «صوتي+بصري»: ينفّذ الاتنين فعلًا، والاسم يفضل زي ما هو
- **القرار:** يشتغل بصوت + بصري مع بعض فعليًا، مش يتغيّر اسمه.
- **السبب:** الاسم هو الوعد اللي المستخدم شايفه؛ تصحيح الوظيفة أرخص من تغيير اسم preset موجود عند الناس وبيتلخبطوا.
- **البديل المرفوض:** تسميته «صوتي بس» أو «بصري بس» — بيصلّح التسمية ويكسر التوقّع.

## D3 — TrPure: تتساب موثّقة، مش هتتلمس
- **القرار:** مفيش إعادة كتابة لـ `startTranslation` في TrPure.
- **السبب:** إعادة كتابة محرّك ترجمة من غير جهاز للاختبار = مخاطرة على مسار شغّال، ومكسبها نظري. القاعدة اللي اتقالت: مفيش ميزة تلمس مسار الترجمة الحالي.
- **البديل المرفوض:** «تنضيف» الكود بحجّة الجودة — تغيير بلا مكسب مرئي ومخاطرة حقيقية.

## D4 — Baseline Profiles / WorkManager: **مش مستاهلة** — مقفولة
- **القرار:** مفيش Baseline Profiles ومفيش WorkManager جديد.
- **السبب:** البديل موجود في أندرويد نفسه (`JobScheduler`/`AlarmManager`) والمشروع أصلاً بيستخدمهم؛ إضافة مكتبة جديدة = حجم + سطح أعطال + Gradle change، مقابل مكسب مش هيشاف. والأولوية دلوقتي ميزات يشوفها علي.
- **البديل المرفوض:** Baseline Profiles — مكسب بدء تشغيل بسيط، وتكلفة إعدادها ومتابعتها أعلى من قيمتها هنا.

## D5 — فجوة SHA-256: تتقفل كـ«مش مطلوبة حاليًا»
- **القرار:** مش هكمّل التحقق للملفات اللي hash بتاعها فاضي.
- **السبب:** مسار OCR اللي كان بيجيب موديلات من غير hash اتشال؛ اللي فاضي دلوقتي مش بيتحمّل أصلاً أو بيتحقق عادي. أي موديل جديد يدخل، يدخل بـ hash من أول يوم.
- **البديل المرفوض:** فرض التحقق على ملفات hash بتاعها فاضي — معناه توقف تحميلات شغالة عند ناس دلوقتي مقابل لا شيء.
