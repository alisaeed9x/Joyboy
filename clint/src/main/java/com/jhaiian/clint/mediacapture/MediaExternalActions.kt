package com.jhaiian.clint.mediacapture

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import com.jhaiian.clint.R

/** (v2063) فتح روابط الميديا بتطبيقات برّه. مفيش أمر بيظهر إلا لو فيه تطبيق فعلي يستقبله. */

private val KNOWN_DOWNLOAD_MANAGERS = listOf(
    "idm.internet.download.manager.plus" to "1DM+",
    "idm.internet.download.manager" to "1DM",
    "idm.internet.download.manager.adm.lite" to "1DM Lite",
    "com.dv.adm.pay" to "ADM Pro",
    "com.dv.adm" to "ADM",
    "org.freedownloadmanager.fdm" to "FDM"
)

internal fun isWebUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

private fun headerValue(media: DetectedMedia, name: String): String =
    media.requestHeaders.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value.orEmpty()

private fun videoMime(media: DetectedMedia): String = when {
    media.format.equals("HLS", true) -> "application/x-mpegURL"
    media.format.equals("DASH", true) -> "application/dash+xml"
    media.mimeType?.startsWith("video/") == true -> media.mimeType
    else -> "video/*"
}

/** نية المشغّل الخارجي. الكوكيز مابتتبعتش لتطبيق تاني عمدًا — Referer و User-Agent بس. */
internal fun externalPlayerIntent(media: DetectedMedia, title: String): Intent {
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(media.url), videoMime(media))
    intent.putExtra("title", title)
    val headers = mutableListOf<String>()
    headerValue(media, "User-Agent").takeIf { it.isNotBlank() }?.let { headers += "User-Agent"; headers += it }
    headerValue(media, "Referer").ifBlank { media.pageUrl }.takeIf { it.isNotBlank() }?.let { headers += "Referer"; headers += it }
    if (headers.isNotEmpty()) intent.putExtra("headers", headers.toTypedArray())
    return intent
}

internal fun externalPlayerCount(context: Context, intent: Intent): Int = runCatching {
    context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        .map { it.activityInfo.packageName }.filter { it != context.packageName }.distinct().size
}.getOrDefault(0)

private fun browserPackages(context: Context): List<String> = runCatching {
    val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    context.packageManager.queryIntentActivities(probe, PackageManager.MATCH_ALL)
        .map { it.activityInfo.packageName }.filter { it != context.packageName }.distinct()
}.getOrDefault(emptyList())

internal fun hasExternalBrowser(context: Context): Boolean = browserPackages(context).isNotEmpty()

/** المتصفح الافتراضي لو مش إحنا، وإلا أول متصفح خارجي موجود. */
internal fun openInExternalBrowser(context: Context, url: String) {
    val packages = browserPackages(context)
    val default = runCatching {
        context.packageManager.resolveActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName
    }.getOrNull()
    val target = if (default != null && default in packages) default else packages.firstOrNull()
    if (target == null) { toastFailed(context); return }
    safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(target))
}

internal fun installedDownloadManagers(context: Context, url: String): List<Pair<String, Intent>> =
    KNOWN_DOWNLOAD_MANAGERS.mapNotNull { (pkg, name) ->
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*").setPackage(pkg)
        if (runCatching { view.resolveActivity(context.packageManager) }.getOrNull() != null) name to view else null
    }

internal fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    safeStart(context, Intent.createChooser(send, context.getString(R.string.link_share)))
}

internal fun openUrlWithChooser(context: Context, url: String) {
    val view = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    safeStart(context, Intent.createChooser(view, context.getString(R.string.mv_open_url)))
}

internal fun safeStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        toastFailed(context)
    }
}

private fun toastFailed(context: Context) {
    Toast.makeText(context, R.string.mv_open_failed, Toast.LENGTH_SHORT).show()
}
