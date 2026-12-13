package com.jhaiian.clint.profiles

import android.content.Context
import androidx.compose.runtime.Composable

/**
 * (الدمج مع Joyboy) نظام البروفايلات اتشال من الواجهة — البروفايل بقى واحد ضمني.
 * الحقل ده بقى مخفي دايمًا، والدالة باقية بنفس التوقيع عشان نداءات شاشات الاختصارات تفضل شغّالة
 * لحد ما تتشال هي كمان في نفس المسح.
 */
fun shortcutProfileFieldVisible(context: Context, profileId: String): Boolean = false

@Composable
fun ShortcutProfileField(
    profileId: String,
    onPick: (String) -> Unit
) {
    // لا شيء: مفيش بروفايلات تختار منها
}
