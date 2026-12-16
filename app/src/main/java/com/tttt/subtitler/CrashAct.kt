package com.tttt.subtitler

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** (v1543) شاشة كراش مستقلة وخفيفة جدًا (من غير أي مكتبات التطبيق): بتتفتح بعد موتة قبل الواجهة — السبب كنص قابل للتحديد + نسخ + مشاركة + زرار يفتح التطبيق. ما اتجرّبش على جهاز. */
class CrashAct : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val f = java.io.File(filesDir, "last_crash.txt")
        val txt = try { if (f.exists()) f.readText() else "" } catch (_: Throwable) { "" }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK); setPadding(32, 64, 32, 32); layoutDirection = com.tttt.subtitler.I18n.pageDir }
        val title = TextView(this).apply { text = "⚠ Joyboy قفل المرة اللي فاتت — السبب تحت: انسخه وابعته"; setTextColor(Color.WHITE); textSize = 17f; gravity = Gravity.CENTER }
        val body = TextView(this).apply {
            text = if (txt.isBlank()) "مفيش تتبّع اتسجّل — الموتة غالبًا أصلية (native) قبل ما صيّاد الكراش يلحق، بص على joyboy-crash.txt في التنزيلات لو موجود" else txt
            setTextColor(0xFFDDDDDD.toInt()); textSize = 12f; setTextIsSelectable(true); layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        fun btn(t: String, fn: () -> Unit) = Button(this).apply { text = t; setOnClickListener { try { fn() } catch (_: Throwable) {} } }
        row.addView(btn("📋 نسخ") { (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", txt)) })
        row.addView(btn("📤 مشاركة") { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, txt) }, "ابعت اللوج")) })
        row.addView(btn("▶ فتح التطبيق") { try { f.delete() } catch (_: Throwable) {}; try { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) } catch (_: Throwable) {}; finish() })
        root.addView(title, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 })
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 })
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }
}
