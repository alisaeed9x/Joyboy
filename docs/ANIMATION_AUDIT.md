# حصر الأنيميشن (1/1/2027) — من الكود بس، من غير تشغيل

## الخلاصة
- الموديولات اللي بتتبني: app (301) · clint المتصفح (177) · nvplayer المشغّل (74). ‏skipii (168) مش مربوط في البيلد.
- clint و nvplayer فيهم Compose: ‏Motion.kt (Views) مايتحكمش فيهم، محتاجين نفس القيم في ملف مقابل.
- «من غير حركة دوسة» اتنفّذت في app بس. لسه فيه في clint (TabMenuComponents, SetupScreen) و nvplayer (أزرار المشغّل وشيتات الإعدادات).
- فيه مركز جزئي موجود: Skin.kt ‏dur() + «تقليل الحركة» (JT.reduce). مستخدم 57 مرة، وفيه 147 مدة مكتوبة بإيد.
- حلقات لا نهائية (تتراجع واحدة واحدة: بتقف لما الشاشة تختفي؟): تحت في LOOPS.

## الأرقام الخام (بحث نصي، تقريبية)
```
TOTAL 723 files 164
[('Compose', 407), ('ViewPropertyAnimator', 148), ('ValueAnimator', 41), ('Activity transition', 32), ('Draw loop', 24), ('Window anim style', 17), ('View Animation', 12), ('Smooth scroll', 8), ('Layout transition', 8), ('ObjectAnimator', 7), ('Ripple', 7), ('Spring', 7), ('XML load', 3), ('AnimatedDrawable', 2)]
[('app', 301), ('clint', 177), ('skipii', 168), ('nvplayer', 74), ('meetube', 3)]
TOP [('VideoView.kt', 27), ('Player.kt', 23), ('Motion.kt', 23), ('SetupScreen.kt', 20), ('GestureOverlay.kt', 19), ('SetupPages.kt', 19), ('TvHome.kt', 18), ('MusicUi.kt', 15), ('MainActivity.kt', 14), ('PlayerUi.kt', 14), ('NavBar.kt', 13), ('BottomNav.kt', 11), ('UpdNeo.kt', 11), ('YtProUi.kt', 11), ('Settings.kt', 11)]
LOOPS 42
('TransferUi.kt', 949, 'duration = 2200L; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()')
('VisualMode.kt', 1425, 'if (animating) postInvalidateOnAnimation()')
('VisualMode.kt', 1475, 'if (animating) postInvalidateOnAnimation()   // (v1813) نكمّل الفيدينج بسلاسة')
('UpdPage.kt', 115, 'if (!done && !old) line.getChildAt(0).startAnimation(android.view.animation.AlphaAnimation(1f, 0.2f).apply { duration = 700L; repeatCount = -1; repeat')
('UpdPage.kt', 127, 'again.startAnimation(android.view.animation.RotateAnimation(0f, 360f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.')
('LibraryUi.kt', 789, 'duration = 700; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator(); start()')
('MobileDataGuard.kt', 365, 'duration = 700L; repeatCount = ObjectAnimator.INFINITE; repeatMode = ObjectAnimator.REVERSE; start()')
('UpdNeo.kt', 332, 'private val pulse = ValueAnimator.ofFloat(0f, 1f).apply { duration = 1400L; repeatCount = -1; addUpdateListener { wave = it.animatedValue as Float; in')
('TvModeFab.kt', 349, 'if (prompting && !on) { if (l.btn.animation == null) l.btn.startAnimation(ScaleAnimation(1f, 1.2f, 1f, 1.2f, Animation.RELATIVE_TO_SELF, 0.5f, Animati')
('SubtitleView.kt', 39, 'duration = 700; repeatCount = ValueAnimator.INFINITE')
('SubtitleView.kt', 126, 'invalidate(); postInvalidateOnAnimation()')
('TvSkinGlass.kt', 386, 'anims.add(ObjectAnimator.ofFloat(box, "alpha", 1f, 0.45f).apply { duration = 800L + i * 140L; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueA')
('ModelCenterUi.kt', 462, 'duration = 900; repeatCount = ValueAnimator.INFINITE; interpolator = android.view.animation.LinearInterpolator()')
('ModelCenterUi.kt', 853, 'duration = 2400; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE')
('Spinner.kt', 34, 'duration = 1000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()')
('YtTopBar.kt', 26, 'duration = 1100L; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()')
('NetStatsUiClassic.kt', 200, 'duration = 2400; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE')
('TvHome.kt', 2981, 'ch.postFrameCallback { ch.postFrameCallback { h.post { step(0) } } }')
('CodeTrace.kt', 68, 'ch.postFrameCallback(object : android.view.Choreographer.FrameCallback {')
('CodeTrace.kt', 80, 'ch.postFrameCallback(this)')
('Motion.kt', 238, 'a.duration = if (Design.isNew()) 1200L else 900L; a.repeatCount = ValueAnimator.INFINITE; a.repeatMode = ValueAnimator.REVERSE; a.interpolator = Accel')
('NavSnap.kt', 174, 'Choreographer.getInstance().postFrameCallback {')
('NavSnap.kt', 175, 'Choreographer.getInstance().postFrameCallback {')
('FtViews.kt', 82, 'duration = 2600L; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()')
('FtViews.kt', 201, 'if (animating) postInvalidateOnAnimation()')
('FtViews.kt', 225, 'val a = ValueAnimator.ofFloat(0f, 360f).apply { duration = 1100L; repeatCount = ValueAnimator.INFINITE; interpolator = android.view.animation.LinearIn')
('PlayingIndicator.kt', 22, 'val transition = rememberInfiniteTransition(label = "PlayingIndicatorTransition")')
('GestureOverlay.kt', 11, 'import androidx.compose.animation.core.rememberInfiniteTransition')
('GestureOverlay.kt', 875, 'val infiniteTransition = rememberInfiniteTransition(label = "speedPulse")')
('ComposeSubtitleOverlay.kt', 347, 'val infiniteTransition = rememberInfiniteTransition(label = "arrowPulse")')
('DownloadVisuals.kt', 8, 'import androidx.compose.animation.core.rememberInfiniteTransition')
('DownloadVisuals.kt', 174, 'val transition = rememberInfiniteTransition(label = "ring")')
('SquigglyProgress.kt', 6, 'import androidx.compose.animation.core.rememberInfiniteTransition')
('SquigglyProgress.kt', 24, 'val phase by rememberInfiniteTransition(label = "squiggle").animateFloat(')
('CanvasSeekBar.kt', 7, 'import androidx.compose.animation.core.rememberInfiniteTransition')
('CanvasSeekBar.kt', 42, 'val phase by rememberInfiniteTransition(label = "seek").animateFloat(')
('SetupVisuals.kt', 8, 'import androidx.compose.animation.core.rememberInfiniteTransition')
('SetupVisuals.kt', 40, 'val transition = rememberInfiniteTransition(label = label)')
('SetupSwatches.kt', 11, 'import androidx.compose.animation.core.rememberInfiniteTransition')
('SetupSwatches.kt', 274, 'val transition = rememberInfiniteTransition(label = "scrollHide")')
('PlayerTrace.java', 248, 'Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() {')
('PlayerTrace.java', 252, 'Choreographer.getInstance().postFrameCallback(this);')
== press scale/state (kt) 64 / 20 [('skipii:NavBar.kt', 8), ('skipii:Settings.kt', 8), ('clint:TabMenuComponents.kt', 6), ('skipii:Motion.kt', 5), ('nvplayer:CapsulePlayerControls.kt', 4), ('skipii:Channel.kt', 4), ('nvplayer:SubtitleSettingsSideSheet.kt', 3), ('skipii:PlayerUi.kt', 3)]
== xml stateListAnimator 0 / 0 []
== xml ripple 1 / 1 [('meetube:styles.xml', 1)]
== xml window/activity anim 11 / 6 [('app:themes_splash.xml', 2), ('app:themes_splash.xml', 2), ('app:styles_ytpage.xml', 2), ('app:mt_res_v1074.xml', 2), ('app:joy_popup.xml', 2), ('app:joy_anims.xml', 1)]
== xml animate attrs 0 / 0 []
== Skins.dur users 57 / 18 [('app:Motion.kt', 13), ('app:JoyFx.kt', 7), ('app:TvHome.kt', 7), ('app:YtProUi.kt', 5), ('app:Glass.kt', 4), ('app:TvFocus.kt', 4), ('app:Player.kt', 3), ('app:TvPointer.kt', 2)]
== hardcoded setDuration 147 / 49 [('app:MusicUi.kt', 13), ('app:UpdNeo.kt', 11), ('app:TvMiniCard.kt', 10), ('app:LibraryUi.kt', 9), ('app:BottomNav.kt', 8), ('app:Player.kt', 6), ('app:LinkBubble.kt', 5), ('app:ModelCenterUi.kt', 5)]
== compose nav transitions 38 / 17 [('nvplayer:GestureOverlay.kt', 6), ('clint:SetupScreen.kt', 4), ('skipii:MainActivity.kt', 4), ('clint:AddressBarComposables.kt', 3), ('clint:TabMenuComponents.kt', 3), ('nvplayer:SideSheet.kt', 2), ('nvplayer:AudioSettingsSideSheet.kt', 2), ('nvplayer:SubtitleSettingsSideSheet.kt', 2)]
```
