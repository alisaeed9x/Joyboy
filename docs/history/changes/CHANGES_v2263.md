# Joyboy v2263 — تصغير: ويدجتس المتصفح وحزم الأيقونات (فوق v2262)

> **ما اتعملش compile ولا اتجرّب على جهاز.**

## 🗑️ اتشال
- ويدجتس المتصفح من الشاشة الرئيسية (البحث، المفضلة، التحميلات، الأخيرة، الاختصارات).
- حزم الأيقونات الأربعة. فاضل الشكل الأساسي، واللي كان مختار حزمة منهم هيرجع له لوحده.
- عارض المستندات المنسقة: سياسة الخصوصية وسجل المتصفح بقوا يفتحوا كصفحة عادية.

## ⚠️ خد بالك
- ويدجت الصلاة والترجمة الحية والأغاني، ومحرر السكربتات، زي ما هم.
- جرّب اختصارات المواقع، وإضافة مفضلة، وشاشة «حول» في المتصفح.

<details><summary>التفاصيل التقنية</summary>
اتشال glance و markwon، و clint/widget، و assets/iconpacks. IconPackReader.BUILTIN بقت فاضية.
</details>


## 🗂️ الملفات اللي اتغيّرت (أوتوماتيك)
```
➕ أضاف:  CHANGES_v2263.md
✏️ عدّل:   STATUS.txt
🗑️ حذف:   app/src/main/assets/iconpacks/duotone.zip
🗑️ حذف:   app/src/main/assets/iconpacks/filled.zip
🗑️ حذف:   app/src/main/assets/iconpacks/outline.zip
🗑️ حذف:   app/src/main/assets/iconpacks/rounded.zip
✏️ عدّل:   app/src/main/java/com/tttt/subtitler/IconPackCore.kt
✏️ عدّل:   clint/build.gradle.kts
✏️ عدّل:   clint/src/main/AndroidManifest.xml
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/app/ClintHost.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/bookmarks/BookmarkManager.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/browser/home/HomeTiles.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/history/SearchHistoryManager.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/settings/about/AboutScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/settings/supportclint/SupportClintScreen.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/shortcuts/ShortcutSurfaces.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/shortcuts/widget/ShortcutsWidget.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/ui/DocumentViewer.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/ui/DocumentViewerDialog.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/ui/DocumentViewerUiState.kt
✏️ عدّل:   clint/src/main/java/com/jhaiian/clint/update/UpdateFlowDialogs.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/BookmarksWidget.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/BookmarksWidgetConfig.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/BookmarksWidgetConfigActivity.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/BookmarksWidgetUpdater.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/DownloadsWidget.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/DownloadsWidgetUpdater.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/QuickActionsWidget.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/RecentWidget.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/RecentWidgetUpdater.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/SearchWidget.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/SearchWidgetUpdater.kt
🗑️ حذف:   clint/src/main/java/com/jhaiian/clint/widget/WidgetPalette.kt
🗑️ حذف:   clint/src/main/res/xml/bookmarks_widget_info.xml
🗑️ حذف:   clint/src/main/res/xml/downloads_widget_info.xml
🗑️ حذف:   clint/src/main/res/xml/quick_actions_widget_info.xml
🗑️ حذف:   clint/src/main/res/xml/recent_widget_info.xml
🗑️ حذف:   clint/src/main/res/xml/search_wide_widget_info.xml
🗑️ حذف:   clint/src/main/res/xml/search_widget_info.xml
🗑️ حذف:   clint/src/main/res/xml/shortcuts_widget_info.xml
```
🔙 نسخة احتياطية قبل التعديل: `backup-v2262-run706` (للرجوع: Actions ← Rollback)
