package ir.romanism.reader.network

import android.content.Context
import ir.romanism.reader.model.Post
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val CACHE_FILE = "posts_cache.json"

// بک‌اند آمار و بنر رمانیسم (ورکر Cloudflare): پینگ باز شدن برنامه و
// پیکربندی بنر کمپین. هر دو عمومی‌اند و به سکرت ادمین نیاز ندارند.
private const val STATS_BASE_URL = "https://stats.romanism.ir"
private const val STATS_PREFS = "romanism_stats"
private const val DEVICE_ID_KEY = "device_id"

/** بنر کمپین لایک که ادمین از ربات سروش تنظیم می‌کند. */
data class BannerConfig(
    val postUrl: String,
    val target: Int,
    val title: String,
)

/** تازه‌ترین ریلیز گیت‌هاب؛ تگ «v{versionCode}» است (مثلاً v18). */
data class ReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    // حجم فایل APK به بایت (از ریلیز)؛ برای اینکه بفهمیم فایل دانلودشده
    // کامل است یا نه. صفر یعنی نامشخص.
    val apkSize: Long = 0L,
)

/** ریلیزهای عمومی گیت‌هاب؛ نسخه‌ی تازه از اینجا خوانده می‌شود. */
/** بک‌اند پشتیبانی رمانیسم (همان ربات سروش/بله): لینک‌ها، سوالات متداول، درخواست رمان و سوال آنلاین. */
private const val SUPPORT_BASE_URL = "https://bot.romanism.ir"

data class SupportLink(val label: String, val value: String)
data class FaqItem(val question: String, val answer: String)
data class MyRequest(val title: String, val author: String, val status: String)
data class MyTicket(val id: Int, val question: String, val status: String, val answer: String)
data class RequestResult(val ok: Boolean, val exists: Boolean, val message: String)

private const val GITHUB_LATEST_RELEASE_URL =
    "https://api.github.com/repos/mio0amd-oss/romanlAm/releases/latest"

/**
 * منبع فهرست رمان‌ها:
 * ۱) آدرس خود سایت romanism.ir (اگر posts.json را روی دامنه‌ی خودش بگذارد)
 * ۲) همان آدرسی که خود سایت امروز از آن می‌خواند، تا اپ همیشه با سایت هم‌خوان بماند.
 */
private val POSTS_URLS = listOf(
    "https://romanism.ir/posts.json",
    "https://raw.githubusercontent.com/binerri/chanel-files/main/posts.json",
)

object PostsRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun fetchPosts(context: Context): List<Post> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null

        for (url in POSTS_URLS) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("Cache-Control", "no-cache")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw Exception("پاسخ ناموفق از $url: ${response.code}")
                    }

                    val body = response.body?.string() ?: "[]"

                    // آخرین فهرست موفق را برای حالت آفلاین نگه می‌داریم.
                    File(context.filesDir, CACHE_FILE).writeText(body)

                    return@withContext parsePosts(body)
                }
            } catch (e: Exception) {
                // سراغ منبع بعدی می‌رویم؛ مثلاً وقتی فایل هنوز روی دامنه‌ی سایت نگذاشته است.
                lastError = e
            }
        }

        throw lastError ?: Exception("خطا در دریافت اطلاعات")
    }

    fun loadCachedPosts(context: Context): List<Post> {
        val file = File(context.filesDir, CACHE_FILE)
        if (!file.exists()) return emptyList()

        return try {
            parsePosts(file.readText())
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parsePosts(body: String): List<Post> {
        val arr = JSONArray(body)
        val list = mutableListOf<Post>()

        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                Post(
                    fileName = obj.optString("file_name", ""),
                    description = obj.optString(
                        "description",
                        obj.optString("text", "")
                    ),
                    fileUrl = obj.optString("file_url", ""),
                    code = obj.optInt("code", 0),
                )
            )
        }

        return list.reversed()
    }

    /**
     * حجم فایل را بدون دانلودش می‌خواند (برای نمایش «حجم فایل» قبل از
     * دانلود): اول HEAD می‌زند؛ اگر سرور HEAD را قبول نکرد، با GET
     * بازه‌ای (Range: bytes=0-0) حجم را از Content-Range می‌خواند.
     * null یعنی حجم معلوم نشد.
     */
    suspend fun fetchFileSize(url: String): Long? = withContext(Dispatchers.IO) {
        try {
            val head = Request.Builder().url(url).head().build()
            client.newCall(head).execute().use { response ->
                if (response.isSuccessful) {
                    val length = response.header("Content-Length")?.toLongOrNull()
                    if (length != null && length > 0) return@withContext length
                }
            }
        } catch (_: Exception) {
        }
        try {
            val ranged = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-0")
                .build()
            client.newCall(ranged).execute().use { response ->
                val range = response.header("Content-Range") ?: return@withContext null
                // «bytes 0-0/12345678» -> 12345678
                val total = range.substringAfterLast('/', "").toLongOrNull()
                if (total != null && total > 0) total else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * دانلود استریم با گزارش پیشرفت: فایل تکه‌تکه خوانده و نوشته می‌شود تا
     * هم حافظه پر نشود و هم درصد واقعی دانلود (۰ تا ۱، یا null وقتی حجم
     * نامشخص است) به رابط کاربری برسد. گزارش حداکثر هر ۱۲۰ میلی‌ثانیه
     * فرستاده می‌شود تا بازرسم‌های بی‌مورد کم شود.
     */
    suspend fun downloadPdf(
        url: String,
        destPath: String,
        onProgress: (downloaded: Long, total: Long?) -> Unit = { _, _ -> }
    ): String =
        withContext(Dispatchers.IO) {
            val request = Request.Builder().url(url).build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception("خطا در دانلود فایل: ${response.code}")
                }

                val body = response.body ?: throw Exception("فایل خالی است")
                val total = body.contentLength().takeIf { it > 0 }

                val destination = File(destPath)
                destination.parentFile?.mkdirs()

                // دانلود را اتمیک‌تر می‌کنیم تا فایل ناقص به عنوان فایل آفلاین شناخته نشود.
                val temporary = File(destination.parentFile, "${destination.name}.part")
                var downloaded = 0L
                var lastReport = 0L

                body.byteStream().use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 120 ||
                                (total != null && downloaded >= total)
                            ) {
                                onProgress(downloaded, total)
                                lastReport = now
                            }
                        }
                    }
                }
                onProgress(downloaded, total)

                if (destination.exists()) destination.delete()
                if (!temporary.renameTo(destination)) {
                    temporary.copyTo(destination, overwrite = true)
                    temporary.delete()
                }
            }

            destPath
        }

    /**
     * پینگ باز شدن برنامه: یک شناسه‌ی تصادفی دستگاه را یک بار می‌سازد و
     * نگه می‌دارد و هر بار باز شدن برنامه آن را به بک‌اند می‌فرستد. بک‌اند
     * هر دستگاه را در هر روز فقط یک بار می‌شمرد. خطا هیچ‌وقت به کاربر
     * نشان داده نمی‌شود و برنامه را اذیت نمی‌کند.
     */
    /** شناسه‌ی ناشناس دستگاه؛ همان شناسه‌ی پینگ آمار، برای پشتیبانی هم استفاده می‌شود. */
    fun deviceId(context: Context): String {
        val prefs = context.getSharedPreferences(STATS_PREFS, Context.MODE_PRIVATE)
        var id = prefs.getString(DEVICE_ID_KEY, null)
        if (id.isNullOrBlank()) {
            id = UUID.randomUUID().toString()
            prefs.edit().putString(DEVICE_ID_KEY, id).apply()
        }
        return id
    }

    suspend fun sendAppPing(context: Context) = withContext(Dispatchers.IO) {
        try {
            val deviceId = deviceId(context)
            val body = "{\"device_id\":\"$deviceId\"}"
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("$STATS_BASE_URL/ping")
                .post(body)
                .build()
            client.newCall(request).execute().use { }
        } catch (_: Exception) {
        }
    }

    /**
     * بنر فعلی کمپین را می‌خواند؛ null یعنی بنری فعال نیست یا دریافت نشد.
     * تعداد واکنش‌های زنده‌ی پست از سروش قابل خواندن نیست، پس فقط لینک
     * پست و هدف نمایش داده می‌شود.
     */
    suspend fun fetchBanner(): BannerConfig? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$STATS_BASE_URL/banner")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body?.string() ?: return@withContext null)
                if (!json.optBoolean("enabled", false)) return@withContext null
                val postUrl = json.optString("post_url", "")
                if (postUrl.isBlank()) return@withContext null
                BannerConfig(
                    postUrl = postUrl,
                    target = json.optInt("target", 0),
                    title = json.optString("title", ""),
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * تازه‌ترین ریلیز گیت‌هاب را می‌خواند؛ null یعنی هنوز ریلیزی نیست یا
     * دریافت نشد (مثلاً اینترنت نیست یا گیت‌هاب در دسترس نیست).
     */
    suspend fun fetchLatestRelease(): ReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(GITHUB_LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body?.string() ?: return@withContext null)
                val tag = json.optString("tag_name", "")
                val versionCode = tag.removePrefix("v").trim().toIntOrNull()
                    ?: return@withContext null
                val assets = json.optJSONArray("assets") ?: return@withContext null
                var apkUrl: String? = null
                var apkSize = 0L
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        apkUrl = url
                        apkSize = asset.optLong("size", 0)
                        break
                    }
                }
                if (apkUrl.isNullOrBlank()) return@withContext null
                val versionName = json.optString("name", "")
                    .removePrefix("RomanismReader").trim()
                    .ifBlank { tag.removePrefix("v") }
                ReleaseInfo(
                    versionCode = versionCode,
                    versionName = versionName,
                    apkUrl = apkUrl,
                    apkSize = apkSize,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * دانلود APK آپدیت با همان روش استریم دانلود PDF، ولی قابل ادامه:
     * - تایم‌اوت کل تماس (callTimeout) روی کلاینت مشترک ۲۵ ثانیه است؛
     *   دانلود ۵۶ مگابایتی از ایران بیشتر از این طول می‌کشد و وسط راه
     *   قطع می‌شد. اینجا کلاینت جدا با تایم‌اوت بلند ساخته می‌شود.
     * - اگر فایل نیمه‌کاره (.part) هست، با هدر Range از همان‌جا ادامه
     *   می‌دهد؛ دانلود از اول شروع نمی‌شود. تا ۳ بار تلاش می‌کند.
     * - فایل ناقص با پسوند .part می‌ماند تا نصب نشود.
     */
    suspend fun downloadApk(
        url: String,
        destPath: String,
        expectedTotal: Long? = null,
        onProgress: (downloaded: Long, total: Long?) -> Unit = { _, _ -> }
    ): String =
        withContext(Dispatchers.IO) {
            val downloadClient = client.newBuilder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .callTimeout(10, TimeUnit.MINUTES)
                .build()

            val destination = File(destPath)
            destination.parentFile?.mkdirs()
            val temporary = File(destination.parentFile, "${destination.name}.part")

            // اگر فایل نیمه‌کاره دقیقاً کامل است، فقط جابه‌جا می‌شود.
            var already = if (temporary.exists()) temporary.length() else 0L
            if (expectedTotal != null && expectedTotal > 0) {
                if (already == expectedTotal) {
                    if (destination.exists()) destination.delete()
                    if (!temporary.renameTo(destination)) {
                        temporary.copyTo(destination, overwrite = true)
                        temporary.delete()
                    }
                    onProgress(already, expectedTotal)
                    return@withContext destPath
                }
                if (already > expectedTotal) {
                    temporary.delete()
                    already = 0L
                }
            }

            var lastError: Exception? = null
            var attempt = 0
            while (attempt < 3) {
                attempt++
                // هر تلاش از جایی که فایل نیمه‌کاره مانده ادامه می‌دهد.
                val resumeFrom = if (temporary.exists()) temporary.length() else 0L
                val requestBuilder = Request.Builder().url(url)
                if (resumeFrom > 0) {
                    requestBuilder.header("Range", "bytes=$resumeFrom-")
                }
                try {
                    downloadClient.newCall(requestBuilder.build()).execute().use { response ->
                        if (response.code == 416) {
                            // بازه نامعتبر؛ فایل نیمه‌کاره خراب است.
                            temporary.delete()
                        } else {
                            if (!response.isSuccessful) {
                                throw Exception("خطا در دانلود آپدیت: ${response.code}")
                            }
                            val resumed = response.code == 206
                            if (!resumed && temporary.exists()) temporary.delete()
                            val body = response.body ?: throw Exception("فایل خالی است")
                            // در 206 حجم باقی‌مانده است؛ در 200 حجم کامل.
                            val total = body.contentLength().takeIf { it > 0 }?.let {
                                if (resumed) it + resumeFrom else it
                            } ?: expectedTotal
                            var downloaded = if (resumed) resumeFrom else 0L
                            var lastReport = 0L

                            body.byteStream().use { input ->
                                FileOutputStream(temporary, resumed).use { output ->
                                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                    var read: Int
                                    while (input.read(buffer).also { read = it } != -1) {
                                        output.write(buffer, 0, read)
                                        downloaded += read
                                        val now = System.currentTimeMillis()
                                        if (now - lastReport >= 120 ||
                                            (total != null && downloaded >= total)
                                        ) {
                                            onProgress(downloaded, total)
                                            lastReport = now
                                        }
                                    }
                                }
                            }
                            onProgress(downloaded, total)

                            if (destination.exists()) destination.delete()
                            if (!temporary.renameTo(destination)) {
                                temporary.copyTo(destination, overwrite = true)
                                temporary.delete()
                            }
                            return@withContext destPath
                        }
                    }
                } catch (e: Exception) {
                    // خطای شبکه/تایم‌اوت: فایل نیمه‌کاره می‌ماند تا تلاش
                    // بعدی (یا دفعه‌ی بعد که کاربر بزند) ادامه بدهد.
                    lastError = e
                }
            }
            throw lastError ?: Exception("دانلود آپدیت ناموفق بود")
        }

    // ---------- پشتیبانی (bot.romanism.ir/app/*) ----------

    private fun getJson(url: String): JSONObject {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("خطای سرور: ${response.code}")
            return JSONObject(response.body?.string() ?: "{}")
        }
    }

    private fun postJson(url: String, payload: JSONObject): JSONObject {
        val body = payload.toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(url).post(body).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("خطای سرور: ${response.code}")
            return JSONObject(response.body?.string() ?: "{}")
        }
    }

    /** تمام لینک‌های رمانیسم، با برچسب فارسی و به همان ترتیب ربات. */
    suspend fun fetchSupportLinks(): List<SupportLink> = withContext(Dispatchers.IO) {
        val links = getJson("$SUPPORT_BASE_URL/app/links").optJSONObject("links")
            ?: return@withContext emptyList()
        val labels = listOf(
            "tab" to "تب",
            "support" to "پشتیبانی",
            "channel1" to "چنل اول",
            "channel2" to "چنل دوم🃏",
            "group" to "گروه",
            "anonymous_soroush" to "ناشناس سروش",
            "anonymous_bale" to "ناشناس بله",
            "education" to "اموزش",
            "website1" to "وبسایت ۱",
            "website2" to "وبسایت ۲",
            "telegram" to "چنل تلگرام",
            "bale_channel" to "چنل بله",
            "app" to "اپلیکیشن",
        )
        labels.mapNotNull { (key, label) ->
            val value = links.optString(key, "").trim()
            if (value.isBlank()) null else SupportLink(label, value)
        }
    }

    /** لینک مایکت از لینک‌های ربات؛ خالی یعنی هنوز تنظیم نشده. */
    suspend fun fetchMyketLink(): String = withContext(Dispatchers.IO) {
        try {
            val links = getJson("$SUPPORT_BASE_URL/app/links").optJSONObject("links")
            links?.optString("myket", "")?.trim() ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun fetchFaqs(): List<FaqItem> = withContext(Dispatchers.IO) {
        val arr = getJson("$SUPPORT_BASE_URL/app/faqs").optJSONArray("faqs")
            ?: return@withContext emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val obj = arr.optJSONObject(i) ?: return@mapNotNull null
            val q = obj.optString("q", "")
            val a = obj.optString("a", "")
            if (q.isBlank()) null else FaqItem(q, a)
        }
    }

    /** درخواست رمان؛ اگر رمان تو سایت باشد exists=true برمی‌گردد. */
    suspend fun sendNovelRequest(context: Context, title: String, author: String): RequestResult =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("device", deviceId(context))
                .put("title", title)
                .put("author", author)
            val json = postJson("$SUPPORT_BASE_URL/app/request", payload)
            val exists = json.optBoolean("exists", false)
            val names = mutableListOf<String>()
            json.optJSONArray("novels")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val n = arr.optJSONObject(i) ?: continue
                    val name = n.optString("title", n.optString("file_name", ""))
                    if (name.isNotBlank()) names.add(name)
                }
            }
            RequestResult(
                ok = json.optBoolean("ok", false),
                exists = exists,
                message = when {
                    exists && names.isNotEmpty() ->
                        "این رمان تو سایت هست ✅\n" + names.joinToString("\n") { "• $it" }
                    exists -> "این رمان تو سایت هست ✅ تو جستجو پیداش کن."
                    json.optBoolean("ok", false) ->
                        "درخواستت ثبت شد ✅ وقتی رمان اضافه بشه تو «وضعیت من» می‌بینی."
                    else -> json.optString("error", "ثبت درخواست نشد؛ دوباره امتحان کن.")
                }
            )
        }

    /** سوال آنلاین برای ادمین‌ها؛ جوابش در «وضعیت من» می‌آید. */
    suspend fun sendQuestion(context: Context, question: String): Boolean =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("device", deviceId(context))
                .put("question", question)
            postJson("$SUPPORT_BASE_URL/app/ask", payload).optBoolean("ok", false)
        }

    suspend fun fetchMyStatus(context: Context): Pair<List<MyRequest>, List<MyTicket>> =
        withContext(Dispatchers.IO) {
            val json = getJson("$SUPPORT_BASE_URL/app/my?device=" + deviceId(context))
            val requests = mutableListOf<MyRequest>()
            json.optJSONArray("requests")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    requests.add(
                        MyRequest(
                            o.optString("title", ""),
                            o.optString("author", ""),
                            o.optString("status", "")
                        )
                    )
                }
            }
            val tickets = mutableListOf<MyTicket>()
            json.optJSONArray("tickets")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    tickets.add(
                        MyTicket(
                            o.optInt("id", 0),
                            o.optString("question", ""),
                            o.optString("status", ""),
                            o.optString("answer", "")
                        )
                    )
                }
            }
            requests to tickets
        }
}
