package com.jhaiian.clint.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jhaiian.clint.browser.MainActivity

object DocumentViewer {

    const val PRIVACY_POLICY_URL =
        "https://raw.githubusercontent.com/jhaiian/ClintBrowser/main/PRIVACY_POLICY.md"
    const val TERMS_URL =
        "https://raw.githubusercontent.com/jhaiian/ClintBrowser/main/TERMS_OF_SERVICE.md"
    const val CHANGELOG_URL =
        "https://raw.githubusercontent.com/jhaiian/ClintBrowser/main/CHANGELOG.md"
    const val ATTRIBUTION_URL =
        "https://raw.githubusercontent.com/jhaiian/ClintBrowser/main/Attribution.md"
    const val SUPPORTERS_URL =
        "https://raw.githubusercontent.com/jhaiian/ClintBrowser/main/Supporters.md"

    @Suppress("UNUSED_PARAMETER")
    fun show(context: Context, title: String, url: String) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setClass(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
