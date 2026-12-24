package ir.romanism.reader

import android.content.Context

/**
 * داده‌های شخصی کتابخانه‌ی کاربر که در SharedPreferences
 * «romanism_library» نگه داشته می‌شوند:
 * - نشان‌شده‌ها (علاقه‌مندی‌ها)
 * - پیشرفت مطالعه‌ی هر رمان (صفحه‌ای که خواندن آنجا مانده)
 * - فهرست رمان‌های شناخته‌شده (برای خبر رمان جدید)
 * - روز آخرین یادآوری رمان‌های نیمه‌کاره
 *
 * کلید هر رمان همان آدرس فایل (fileUrl) است؛ همین کلید در
 * PdfViewerActivity هم برای ذخیره و ادامه‌ی خواندن استفاده می‌شود.
 */
object LibraryStore {

    private const val PREFS = "romanism_library"
    private const val KEY_FAVORITES = "favorites"
    private const val KEY_READ = "read"
    private const val KEY_PROGRESS_PREFIX = "progress_"
    private const val KEY_KNOWN_POSTS = "known_posts"
    private const val KEY_LAST_REMINDER_DAY = "last_unfinished_reminder_day"

    data class ReadingProgress(
        val page: Int, // شماره‌ی صفحه، از ۰
        val totalPages: Int, // تعداد کل صفحات؛ ۰ یعنی نامشخص
        val updatedAt: Long, // زمان آخرین مطالعه (میلی‌ثانیه)
        val title: String,
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- نشان‌شده‌ها ----------

    fun getFavorites(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_FAVORITES, emptySet()) ?: emptySet()

    fun isFavorite(context: Context, fileUrl: String): Boolean =
        getFavorites(context).contains(fileUrl)

    fun setFavorite(context: Context, fileUrl: String, favorite: Boolean) {
        val current = getFavorites(context).toMutableSet()
        if (favorite) current.add(fileUrl) else current.remove(fileUrl)
        prefs(context).edit().putStringSet(KEY_FAVORITES, current).apply()
    }

    // ---------- خوانده شده‌ها ----------

    fun getRead(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_READ, emptySet()) ?: emptySet()

    fun isRead(context: Context, fileUrl: String): Boolean =
        getRead(context).contains(fileUrl)

    fun setRead(context: Context, fileUrl: String, read: Boolean) {
        val current = getRead(context).toMutableSet()
        if (read) current.add(fileUrl) else current.remove(fileUrl)
        prefs(context).edit().putStringSet(KEY_READ, current).apply()
    }

    /**
     * رمان را خوانده‌شده می‌کند و پیشرفت نیمه‌خوانده‌اش را پاک می‌کند تا
     * از بخش نیمه‌خوانده‌ها برود و فقط در خوانده‌شده‌ها بماند.
     */
    fun markAsRead(context: Context, fileUrl: String) {
        setRead(context, fileUrl, true)
        clearProgress(context, fileUrl)
    }

    fun unmarkAsRead(context: Context, fileUrl: String) {
        setRead(context, fileUrl, false)
    }

    // ---------- نشانک‌های داخل کتاب ----------

    data class Bookmark(val page: Int, val createdAt: Long)

    private fun bookmarkKey(docKey: String) = "bookmark_$docKey"

    fun getBookmarks(context: Context, docKey: String): List<Bookmark> {
        val raw = prefs(context).getStringSet(bookmarkKey(docKey), emptySet()) ?: emptySet()
        return raw.mapNotNull { entry ->
            val parts = entry.split("|")
            val page = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val createdAt = parts.getOrNull(1)?.toLongOrNull() ?: 0L
            Bookmark(page, createdAt)
        }.sortedBy { it.page }
    }

    fun isBookmarked(context: Context, docKey: String, page: Int): Boolean =
        getBookmarks(context, docKey).any { it.page == page }

    /** اگر این صفحه نشانک نشده بود، اضافه‌اش می‌کند؛ true یعنی اضافه شد. */
    fun addBookmark(context: Context, docKey: String, page: Int): Boolean {
        val current = getBookmarks(context, docKey)
        if (current.any { it.page == page }) return false
        val updated = (current + Bookmark(page, System.currentTimeMillis()))
            .map { "${it.page}|${it.createdAt}" }.toSet()
        prefs(context).edit().putStringSet(bookmarkKey(docKey), updated).apply()
        return true
    }

    fun removeBookmark(context: Context, docKey: String, page: Int) {
        val updated = getBookmarks(context, docKey)
            .filter { it.page != page }
            .map { "${it.page}|${it.createdAt}" }.toSet()
        prefs(context).edit().putStringSet(bookmarkKey(docKey), updated).apply()
    }

    // ---------- تنظیمات مطالعه ----------

    private const val KEY_READER_BRIGHTNESS = "reader_brightness"
    private const val KEY_KEEP_SCREEN_ON = "reader_keep_screen_on"

    /** روشنایی صفحه‌ی مطالعه، ۰ تا ۱؛ ‎-1 یعنی روشنایی سیستم. */
    fun getReaderBrightness(context: Context): Float =
        prefs(context).getFloat(KEY_READER_BRIGHTNESS, -1f)

    fun setReaderBrightness(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_READER_BRIGHTNESS, value).apply()
    }

    fun getKeepScreenOn(context: Context): Boolean =
        prefs(context).getBoolean(KEY_KEEP_SCREEN_ON, false)

    fun setKeepScreenOn(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_KEEP_SCREEN_ON, on).apply()
    }

    // ---------- تنظیم نمایش (مثل سایت: تم، پالت رنگ، چیدمان) ----------

    private const val KEY_DARK_THEME = "display_dark_theme"
    private const val KEY_PALETTE = "display_palette"
    private const val KEY_LAYOUT = "display_layout"
    private const val KEY_READER_ZOOM = "reader_zoom_percent"
    private const val KEY_READER_NIGHT_INVERT = "reader_night_invert"

    /** پیش‌فرض کاربر تازه مثل سایت: تیره + رز + شبکه‌ای. */
    fun getDarkTheme(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DARK_THEME, true)

    fun setDarkTheme(context: Context, dark: Boolean) {
        prefs(context).edit().putBoolean(KEY_DARK_THEME, dark).apply()
    }

    /** شاخص پالت در فهرست پالت‌ها؛ ۳ یعنی رز. */
    fun getPalette(context: Context): Int =
        prefs(context).getInt(KEY_PALETTE, 3)

    fun setPalette(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_PALETTE, index).apply()
    }

    /** چیدمان: grid شبکه‌ای، row ردیفی، full کارت کامل. */
    fun getLayoutMode(context: Context): String =
        prefs(context).getString(KEY_LAYOUT, "grid") ?: "grid"

    fun setLayoutMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_LAYOUT, mode).apply()
    }

    /** بزرگ‌نمایی صفحه‌ی مطالعه، ۷۰ تا ۱۷۰ درصد. */
    fun getReaderZoomPercent(context: Context): Int =
        prefs(context).getInt(KEY_READER_ZOOM, 100).coerceIn(70, 170)

    fun setReaderZoomPercent(context: Context, percent: Int) {
        prefs(context).edit().putInt(KEY_READER_ZOOM, percent.coerceIn(70, 170)).apply()
    }

    /** صفحه‌ی مشکی (متن سفید) در ریدر؛ پیش‌فرض روشن مثل سایت. */
    fun getReaderNightInvert(context: Context): Boolean =
        prefs(context).getBoolean(KEY_READER_NIGHT_INVERT, true)

    fun setReaderNightInvert(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_READER_NIGHT_INVERT, on).apply()
    }

    // ---------- پیشرفت مطالعه ----------

    private fun progressKey(fileUrl: String) = KEY_PROGRESS_PREFIX + fileUrl

    fun saveProgress(
        context: Context,
        fileUrl: String,
        page: Int,
        totalPages: Int,
        title: String,
    ) {
        // صفحه‌ی ۰ یعنی اول کتاب؛ ذخیره‌اش بی‌فایده است.
        if (page <= 0) return
        val value = "$page|$totalPages|${System.currentTimeMillis()}|$title"
        prefs(context).edit().putString(progressKey(fileUrl), value).apply()
    }

    fun getProgress(context: Context, fileUrl: String): ReadingProgress? {
        val raw = prefs(context).getString(progressKey(fileUrl), null) ?: return null
        val parts = raw.split("|", limit = 4)
        if (parts.size < 3) return null
        return ReadingProgress(
            page = parts[0].toIntOrNull() ?: return null,
            totalPages = parts[1].toIntOrNull() ?: 0,
            updatedAt = parts[2].toLongOrNull() ?: 0L,
            title = if (parts.size > 3) parts[3] else "",
        )
    }

    fun clearProgress(context: Context, fileUrl: String) {
        prefs(context).edit().remove(progressKey(fileUrl)).apply()
    }

    fun getAllProgress(context: Context): Map<String, ReadingProgress> {
        val out = mutableMapOf<String, ReadingProgress>()
        for (key in prefs(context).all.keys) {
            if (!key.startsWith(KEY_PROGRESS_PREFIX)) continue
            val fileUrl = key.removePrefix(KEY_PROGRESS_PREFIX)
            getProgress(context, fileUrl)?.let { out[fileUrl] = it }
        }
        return out
    }

    // ---------- رمان‌های شناخته‌شده (برای خبر رمان جدید) ----------

    fun getKnownPostUrls(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_KNOWN_POSTS, emptySet()) ?: emptySet()

    fun setKnownPostUrls(context: Context, urls: Set<String>) {
        prefs(context).edit().putStringSet(KEY_KNOWN_POSTS, urls).apply()
    }

    // ---------- یادآوری نیمه‌کاره‌ها (یک بار در روز) ----------

    fun getLastUnfinishedReminderDay(context: Context): String? =
        prefs(context).getString(KEY_LAST_REMINDER_DAY, null)

    fun setLastUnfinishedReminderDay(context: Context, day: String) {
        prefs(context).edit().putString(KEY_LAST_REMINDER_DAY, day).apply()
    }
}
