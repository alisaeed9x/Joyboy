package com.tttt.subtitler

import android.content.Context
import android.content.Intent

/**
 * (v2124) الباب الوحيد لفتح مشغّل فيديو. أي مكان بيفتح فيديو بيعمل PlayerLauncher.intent(ctx) ويحط الـextras زي ما كان.
 * ممنوع فتح المشغّل مباشرة من أي مكان تاني — البوابة dev-tests/check_player_door.sh بتكشفه.
 */
object PlayerLauncher {
    fun intent(ctx: Context): Intent = Intent(ctx, PlayerRegistry.chosen().activityClass)
}
