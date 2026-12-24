@file:OptIn(ExperimentalMaterial3Api::class)

package ir.romanism.reader

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import ir.romanism.reader.model.Post
import ir.romanism.reader.network.BannerConfig
import ir.romanism.reader.network.PostsRepository
import ir.romanism.reader.network.ReleaseInfo
import ir.romanism.reader.pdf.PdfFileUtils
import ir.romanism.reader.pdf.PdfViewerActivity
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.File
import java.security.MessageDigest
import kotlin.math.roundToInt

// ==================== طراحی و تم «شب رمانیسم» ====================

private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
)

// رنگ‌های تم «تنظیم نمایش» مثل سایت: روشن/تیره + ۶ پالت.
// var با mutableState هستند تا با عوض شدن تنظیم، همه‌ی صفحه بازرسم شود.
internal var Ink by mutableStateOf(Color(0xFFF4EEF5))
internal var InkSoft by mutableStateOf(Color(0xFFA89FB4))
internal var PlumNight by mutableStateOf(Color(0xFF0A0810))
internal var PlumSurface by mutableStateOf(Color(0xFF14101D))
internal var PlumSurfaceHigh by mutableStateOf(Color(0xFF1E1830))
internal var PlumSurfaceTop by mutableStateOf(Color(0xFF2A2140))
internal var RoseMain by mutableStateOf(Color(0xFFFF4D7E))
internal var RoseDeep by mutableStateOf(Color(0xFFB3124F))
internal val GoldSoft = Color(0xFFE8B44F)
internal var OutlineSoft by mutableStateOf(Color(0xFF3A3049))
internal var IsDarkTheme by mutableStateOf(true)

/** پالت‌های سایت: قهوه‌ای، بنفش، فیروزه‌ای، رز، آبی، سبز. */
internal data class AppPalette(val name: String, val main: Color, val deep: Color)

internal val AppPalettes = listOf(
    AppPalette("قهوه‌ای", Color(0xFFB07D4F), Color(0xFF6F4520)),
    AppPalette("بنفش", Color(0xFF9B6BFF), Color(0xFF5B2EE5)),
    AppPalette("فیروزه‌ای", Color(0xFF14C8C8), Color(0xFF0A7C86)),
    AppPalette("رز", Color(0xFFFF4D7E), Color(0xFFB3124F)),
    AppPalette("آبی", Color(0xFF4D8DFF), Color(0xFF1D4FB8)),
    AppPalette("سبز", Color(0xFF35C759), Color(0xFF147A34)),
)

/** چیدمان فهرست رمان‌ها مثل سایت. */
internal enum class LayoutMode(val key: String, val label: String) {
    GRID("grid", "شبکه‌ای"),
    ROW("row", "ردیفی"),
    FULL("full", "کارت کامل");

    companion object {
        fun fromKey(key: String): LayoutMode =
            values().firstOrNull { it.key == key } ?: GRID
    }
}

/** اعمال تم روشن/تیره و پالت انتخابی روی رنگ‌های سراسری برنامه. */
internal fun applyDisplaySettings(dark: Boolean, paletteIndex: Int) {
    val palette = AppPalettes[paletteIndex.coerceIn(0, AppPalettes.lastIndex)]
    IsDarkTheme = dark
    RoseMain = palette.main
    RoseDeep = palette.deep
    if (dark) {
        Ink = Color(0xFFF4EEF5)
        InkSoft = Color(0xFFA89FB4)
        PlumNight = Color(0xFF0A0810)
        PlumSurface = Color(0xFF14101D)
        PlumSurfaceHigh = Color(0xFF1E1830)
        PlumSurfaceTop = Color(0xFF2A2140)
        OutlineSoft = Color(0xFF3A3049)
    } else {
        Ink = Color(0xFF241B2E)
        InkSoft = Color(0xFF6E6280)
        PlumNight = Color(0xFFF7F2F8)
        PlumSurface = Color(0xFFFFFFFF)
        PlumSurfaceHigh = Color(0xFFF0E8F4)
        PlumSurfaceTop = Color(0xFFE4D8EE)
        OutlineSoft = Color(0xFFD8CCE4)
    }
}

private val RomanismTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 23.sp, lineHeight = 36.sp
    ),
    titleMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 16.5.sp, lineHeight = 27.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 27.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 24.sp
    ),
    bodySmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp, lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = Vazirmatn, fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp
    ),
)

@Composable
fun RomanismTheme(content: @Composable () -> Unit) {
    val scheme = if (IsDarkTheme) {
        darkColorScheme(
            primary = RoseMain,
            onPrimary = Color.White,
            primaryContainer = RoseDeep,
            onPrimaryContainer = Color.White,
            secondary = GoldSoft,
            onSecondary = Color(0xFF241A02),
            background = PlumNight,
            onBackground = Ink,
            surface = PlumSurface,
            onSurface = Ink,
            surfaceVariant = PlumSurfaceHigh,
            onSurfaceVariant = InkSoft,
            outline = OutlineSoft,
            error = Color(0xFFCF6679),
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = RoseMain,
            onPrimary = Color.White,
            primaryContainer = RoseDeep,
            onPrimaryContainer = Color.White,
            secondary = GoldSoft,
            onSecondary = Color(0xFF241A02),
            background = PlumNight,
            onBackground = Ink,
            surface = PlumSurface,
            onSurface = Ink,
            surfaceVariant = PlumSurfaceHigh,
            onSurfaceVariant = InkSoft,
            outline = OutlineSoft,
            error = Color(0xFFB3261E),
            onError = Color.White,
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = RomanismTypography,
    ) {
        // رابط فارسی است، همیشه راست‌به‌چپ می‌مانیم.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            content()
        }
    }
}

private val CoverPalettes = listOf(
    listOf(Color(0xFFFF6B8B), Color(0xFF8E0F3C)),
    listOf(Color(0xFFB388FF), Color(0xFF3B1A8F)),
    listOf(Color(0xFFFFC46B), Color(0xFF8A4B0E)),
    listOf(Color(0xFF6BE3FF), Color(0xFF0B4E70)),
    listOf(Color(0xFF8BF3A0), Color(0xFF0F5F35)),
    listOf(Color(0xFFFF9E9E), Color(0xFF7A1F2B)),
)

private fun coverPalette(seed: String): List<Color> {
    val index = (seed.hashCode().toLong() and 0xFFFFFFFL) % CoverPalettes.size
    return CoverPalettes[index.toInt()]
}

private val PersianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

internal fun toPersianDigits(value: Int): String =
    value.toString().map { ch -> if (ch.isDigit()) PersianDigits[ch - '0'] else ch }.joinToString("")

internal fun toPersianDigits(value: String): String =
    value.map { ch -> if (ch.isDigit()) PersianDigits[ch - '0'] else ch }.joinToString("")

private val TagRegex = Regex("#[\\p{L}\\p{N}_]+")

private fun extractTags(description: String): List<String> =
    TagRegex.findAll(description)
        .map { it.value.removePrefix("#") }
        .filter { it.length in 2..24 }
        .distinct()
        .take(4)
        .toList()

@Composable
private fun shimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing))
    )
    val base = PlumSurfaceHigh
    val span = 900f
    val start = progress * span * 2f - span
    return Brush.linearGradient(
        colors = listOf(base, PlumSurfaceTop, base),
        start = Offset(start, 0f),
        end = Offset(start + span, 0f)
    )
}

// ==================== اکتیویتی ====================

private const val CRASH_LOG_FILE = "crash_log.txt"
private const val DONATION_URL = "https://daramet.com/Romanismm"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashHandler(this)
        createUpdateNotificationChannel(this)
        createNovelNotificationChannel(this)
        UpdateCheckWorker.enqueue(this)
        UpdateCheckWorker.enqueueSoon(this)
        NovelCheckWorker.enqueue(this)
        NovelCheckWorker.enqueueSoon(this)
        val openUpdate = intent?.getBooleanExtra(EXTRA_OPEN_UPDATE, false) ?: false
        setContent {
            RomanismTheme {
                AppRoot(openUpdateInitially = openUpdate)
            }
        }
    }
}

private fun installCrashHandler(context: Context) {
    val appContext = context.applicationContext
    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
        try {
            File(appContext.filesDir, CRASH_LOG_FILE)
                .writeText(Log.getStackTraceString(throwable))
        } catch (_: Exception) {
        }
        previousHandler?.uncaughtException(Thread.currentThread(), throwable)
    }
}

private fun readAndClearCrashLog(context: Context): String? {
    val file = File(context.filesDir, CRASH_LOG_FILE)
    if (!file.exists()) return null
    val content = try {
        file.readText()
    } catch (_: Exception) {
        null
    }
    file.delete()
    return content
}

private fun openPdfViewer(context: Context, uri: Uri, title: String, docKey: String? = null) {
    val intent = Intent(context, PdfViewerActivity::class.java).apply {
        putExtra(PdfViewerActivity.EXTRA_URI, uri)
        putExtra(PdfViewerActivity.EXTRA_TITLE, title)
        if (docKey != null) putExtra(PdfViewerActivity.EXTRA_DOC_KEY, docKey)
    }
    context.startActivity(intent)
}

private fun openDonationPage(context: Context) {
    val uri = Uri.parse(DONATION_URL)
    val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.android.chrome")
    }
    try {
        context.startActivity(chromeIntent)
    } catch (_: Exception) {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}

internal fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
    }
}

// ==================== به‌روزرسانی برنامه ====================

/** اینتِنت نوتیفیکیشن «اپدیت جدید رسید» با این اضافه صفحه‌ی آپدیت را باز می‌کند. */
const val EXTRA_OPEN_UPDATE = "open_update"
const val UPDATE_CHANNEL_ID = "romanism_updates"
/** کانال نوتیفیکیشن‌های رمان: خبر رمان تازه و یادآوری نیمه‌کاره‌ها. */
const val NOVEL_CHANNEL_ID = "romanism_novels"

/** مرتب‌سازی فهرست رمان‌ها. «پیش‌فرض» همان ترتیب فهرست است (تازه‌ترین اول). */
enum class SortMode(val label: String) {
    DEFAULT("پیش‌فرض"),
    NEWEST("جدیدترین"),
    OLDEST("قدیمی‌ترین"),
    NAME("نام (الفبا)"),
}

/** بخش‌های کتابخانه‌ی شخصی: همه، نشان‌شده‌ها، دانلود شده‌ها، نیمه‌خوانده‌ها، خوانده‌شده‌ها. */
enum class LibraryFilter(val label: String) {
    ALL("همه"),
    FAVORITES("نشان‌شده‌ها"),
    DOWNLOADED("دانلود شده‌ها"),
    UNFINISHED("نیمه‌خوانده‌ها"),
    READ("خوانده شده‌ها"),
}

fun installedVersionCode(context: Context): Int {
    return try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
    } catch (_: Exception) {
        0
    }
}

fun installedVersionName(context: Context): String {
    return try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (_: Exception) {
        ""
    }
}

private fun updateApkFile(context: Context, release: ReleaseInfo): File {
    val dir = File(context.cacheDir, "updates").apply { mkdirs() }
    return File(dir, "RomanismReader-${release.versionName}.apk")
}

private fun installApk(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        android.widget.Toast.makeText(
            context,
            e.message ?: "نصب ممکن نشد",
            android.widget.Toast.LENGTH_LONG
        ).show()
    }
}

private fun createUpdateNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channel = NotificationChannel(
        UPDATE_CHANNEL_ID,
        "به‌روزرسانی‌ها",
        NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
        description = "وقتی نسخه‌ی تازه‌ی رمانیسم بیاید خبرت می‌کند"
    }
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)
}

private fun createNovelNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channel = NotificationChannel(
        NOVEL_CHANNEL_ID,
        "رمان‌ها",
        NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
        description = "خبر رمان تازه و یادآوری رمان‌های نیمه‌کاره"
    }
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)
}

/** اشتراک‌گذاری یک رمان: عنوان + لینک فایل، با برگه‌ی اشتراک‌گذاری سیستم. */
private fun sharePost(context: Context, post: Post) {
    val text = "${safeTitle(post.fileName)}\n${post.fileUrl}"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری رمان"))
}

/** حجم فایل به مگابایت با یک رقم اعشار و ارقام فارسی؛ null یعنی نامشخص. */
private fun formatFileSize(sizeBytes: Long?): String {
    if (sizeBytes == null || sizeBytes <= 0) return "نامشخص"
    val mb = sizeBytes / (1024.0 * 1024.0)
    val text = if (mb >= 10) {
        mb.roundToInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", mb)
    }
    return "${toPersianDigits(text)} مگابایت"
}

internal fun safeTitle(fileName: String): String {
    return fileName
        .substringBeforeLast('.', fileName)
        .replace("_", " ")
        .replace("@romanismm", "")
        .trim()
        .ifBlank { "رمان" }
}

private fun downloadDirectory(context: Context): File =
    File(context.filesDir, "downloads").apply { mkdirs() }

private fun urlHash(url: String): String {
    val bytes = MessageDigest.getInstance("SHA-256")
        .digest(url.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }.take(20)
}

private fun localFileFor(context: Context, post: Post): File {
    val original = post.fileName.ifBlank { "novel.pdf" }
    val clean = original.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
    return File(downloadDirectory(context), "${urlHash(post.fileUrl)}_$clean")
}

private fun findExistingLocalFile(context: Context, post: Post): File? {
    val preferred = localFileFor(context, post)
    if (preferred.exists() && preferred.length() > 0) return preferred

    val base = preferred.name.substringBeforeLast('.', preferred.name)
    val dir = downloadDirectory(context)
    return dir.listFiles()?.firstOrNull {
        it.name.startsWith("$base.") && it.length() > 0
    }
}

private fun formatCount(count: Int): String = "${toPersianDigits(count)} رمان"

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

// ==================== رابط کاربری ====================

private val BookTags = listOf("همه", "عاشقانه", "صحنه‌دار", "مافیایی", "درخواستی")

@Composable
fun AppRoot(openUpdateInitially: Boolean = false) {
    var allPosts by remember { mutableStateOf<List<Post>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var activeTag by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var downloadingUrl by remember { mutableStateOf<String?>(null) }
    // پیشرفت دانلود هر فایل: آدرس فایل -> ۰ تا ۱، یا null وقتی حجم فایل نامشخص است.
    var downloadProgress by remember { mutableStateOf<Map<String, Float?>>(emptyMap()) }
    var selectedPost by remember { mutableStateOf<Post?>(null) }
    var crashLog by remember { mutableStateOf<String?>(null) }
    // بنر کمپین لایک (از بک‌اند) و بستن موقتش برای همین نشست.
    var banner by remember { mutableStateOf<BannerConfig?>(null) }
    var bannerDismissed by remember { mutableStateOf(false) }

    // تنظیم نمایش مثل سایت: تم روشن/تیره، پالت رنگ و چیدمان؛ ذخیره می‌شود.
    val appContextForDisplay = LocalContext.current
    var darkTheme by remember { mutableStateOf(LibraryStore.getDarkTheme(appContextForDisplay)) }
    var paletteIndex by remember { mutableStateOf(LibraryStore.getPalette(appContextForDisplay)) }
    var layoutMode by remember {
        mutableStateOf(LayoutMode.fromKey(LibraryStore.getLayoutMode(appContextForDisplay)))
    }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var showSupportSheet by remember { mutableStateOf(false) }
    LaunchedEffect(darkTheme, paletteIndex) {
        applyDisplaySettings(darkTheme, paletteIndex)
    }

    // به‌روزرسانی برنامه: تازه‌ترین ریلیز گیت‌هاب، صفحه‌ی آپدیت و دانلودش.
    var latestRelease by remember { mutableStateOf<ReleaseInfo?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(openUpdateInitially) }
    var updateDownloading by remember { mutableStateOf(false) }
    var updateDownloadProgress by remember { mutableStateOf<Float?>(null) }
    // خطای دانلود آپدیت؛ جدا از خطای کلی فهرست است، چون آن خطا فقط وقتی
    // فهرست خالی است دیده می‌شود و خطای دانلود دیده نمی‌شد.
    var updateError by remember { mutableStateOf<String?>(null) }

    // کتابخانه‌ی شخصی: نشان‌شده‌ها، خوانده‌شده‌ها، مرتب‌سازی و بخش فعال.
    var favorites by remember { mutableStateOf<Set<String>>(emptySet()) }
    var readUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sortMode by remember { mutableStateOf(SortMode.DEFAULT) }
    var libraryFilter by remember { mutableStateOf(LibraryFilter.ALL) }
    // پیشرفت مطالعه‌ی هر رمان (صفحه‌ای که خواندن آنجا مانده)؛ با هر
    // بار بازگشت به برنامه تازه می‌شود.
    var readingProgress by remember {
        mutableStateOf<Map<String, LibraryStore.ReadingProgress>>(emptyMap())
    }
    // حجم فایل هر رمان (بایت) که در صفحه‌ی جزئیات نشان داده می‌شود؛
    // null در نقشه یعنی هنوز خوانده نشده، و مقدار null یعنی نامشخص.
    var fileSizes by remember { mutableStateOf<Map<String, Long?>>(emptyMap()) }
    // هر بار که فایلی دانلود یا حذف می‌شود، یک واحد بیشتر می‌شود تا
    // فهرست «دانلود شده‌ها» دوباره حساب شود.
    var downloadsVersion by remember { mutableStateOf(0) }
    // دانلود همه‌ی رمان‌ها: در حال انجام، چند تا از چند تا، و کارش برای لغو.
    var downloadAllRunning by remember { mutableStateOf(false) }
    var downloadAllDone by remember { mutableStateOf(0) }
    var downloadAllTotal by remember { mutableStateOf(0) }
    var downloadAllJob by remember { mutableStateOf<Job?>(null) }

    // پنجره‌ی رمان‌ها (مثل بازی‌های سنگین): همه‌ی رمان‌ها از اول در گرید
    // نیستند؛ اول ۶۰ رمان هست و با اسکرول به انتهای پنجره، ۶۰ تای بعدی
    // اضافه می‌شوند. LazyVerticalGrid خودش هم فقط آیتم‌های دیده‌شده را
    // می‌سازد؛ این صفحه‌بندی جلوی ساختن یک‌باره‌ی کل فهرست را می‌گیرد و
    // فِلینگ تند هم با آن می‌سازد، چون فِلینگ ما وقتی یک فریم نتواند
    // اسکرول را مصرف کند لغو نمی‌شود.
    var novelLimit by remember { mutableStateOf(60) }

    // فِلینگ با اصطکاک کم و بدون قطع زودهنگام: مثل تلگرام، بعد از رها کردن
    // انگشت هم لیست با مومنتوم به حرکتش ادامه می‌دهد. رفتار پیش‌فرض وقتی
    // یک فریم نتواند اسکرول را مصرف کند فِلینگ را لغو می‌کند؛ اینجا لغو
    // نمی‌کنیم تا روی گوشی ضعیف وسط فِلینگ سریع نایستد.
    val flingBehavior = remember {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                var velocityLeft = initialVelocity
                var lastValue = 0f
                AnimationState(initialValue = 0f, initialVelocity = initialVelocity)
                    .animateDecay(exponentialDecay(frictionMultiplier = 0.3f)) {
                        val delta = value - lastValue
                        scrollBy(delta)
                        lastValue = value
                        velocityLeft = velocity
                    }
                return velocityLeft
            }
        }
    }

    // وضعیت گرید برای نوار اسکرول کناری.
    val gridState = rememberLazyGridState()
    // جمع‌شدن بخش بالا هنگام اسکرول رو به پایین تا رمان‌های بیشتری دیده
    // شوند؛ نزدیک بالای لیست که برگردی دوباره باز می‌شود. فقط بولین
    // مشتق‌شده خوانده می‌شود تا هر فریم اسکرول بازرسم نسازد.
    val topCollapsed by remember {
        derivedStateOf {
            gridState.firstVisibleItemIndex > 1 ||
                (gridState.firstVisibleItemIndex == 1 &&
                    gridState.firstVisibleItemScrollOffset > 160)
        }
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // رمان‌هایی که فایلشان دانلود شده؛ با یک بار خواندن پوشه‌ی دانلودها
    // حساب می‌شود، نه با چک کردن تک‌تک فایل‌ها موقع هر بازرسم.
    val downloadedUrls = remember(allPosts, downloadsVersion) {
        val dir = downloadDirectory(context)
        val names = dir.listFiles()?.map { it.name }?.toSet() ?: emptySet()
        allPosts.filter { post ->
            val preferred = localFileFor(context, post).name
            if (preferred in names) {
                true
            } else {
                val base = preferred.substringBeforeLast('.', preferred)
                names.any { it.startsWith("$base.") }
            }
        }.map { it.fileUrl }.toSet()
    }

    // نسخه‌ی نصب‌شده؛ مبنای مقایسه با ریلیز تازه.
    val installedCode = remember(context) { installedVersionCode(context) }
    val updateAvailable = latestRelease != null &&
        latestRelease!!.versionCode > installedCode

    LaunchedEffect(Unit) {
        crashLog = readAndClearCrashLog(context)
    }

    // پینگ باز شدن برنامه، یک بار با هر بار باز شدن؛ بک‌اند هر دستگاه را
    // در هر روز فقط یک بار می‌شمرد و خطایش هیچ‌وقت دیده نمی‌شود.
    LaunchedEffect(Unit) {
        PostsRepository.sendAppPing(context)
    }

    // اجازه‌ی نوتیفیکیشن (اندروید ۱۳ به بالا) برای خبر «اپدیت جدید رسید»؛
    // اگر ندهد، دکمه‌ی آپدیت بالای صفحه هنوز کار می‌کند.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val pickLocalPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }

        try {
            val name = context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "document.pdf"

            if (name.lowercase().endsWith(".bin")) {
                val pdfUri = PdfFileUtils.copyAsPdf(context, uri, name)
                openPdfViewer(context, pdfUri, name.substringBeforeLast('.') + ".pdf")
            } else {
                openPdfViewer(context, uri, name)
            }
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                context,
                e.message ?: "فایل قابل باز کردن نیست",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    suspend fun openPost(post: Post) {
        downloadingUrl = post.fileUrl
        downloadProgress = downloadProgress + (post.fileUrl to 0f)
        try {
            val existing = findExistingLocalFile(context, post)
            val pdfFile = if (existing != null) {
                PdfFileUtils.normalizeDownloadedFile(existing)
            } else {
                val dest = localFileFor(context, post)
                PostsRepository.downloadPdf(post.fileUrl, dest.absolutePath) { downloaded, total ->
                    val fraction =
                        if (total != null && total > 0) downloaded.toFloat() / total else null
                    downloadProgress = downloadProgress + (post.fileUrl to fraction)
                }
                PdfFileUtils.normalizeDownloadedFile(dest)
            }

            val fileUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            openPdfViewer(context, fileUri, pdfFile.name, docKey = post.fileUrl)
        } catch (e: Exception) {
            error = e.message
        } finally {
            downloadingUrl = null
            downloadProgress = downloadProgress - post.fileUrl
            // فایل ممکن است تازه دانلود شده باشد؛ «دانلود شده‌ها» را تازه کن.
            downloadsVersion++
        }
    }

    /**
     * دانلود رمان‌های داده‌شده که هنوز دانلود نشده‌اند، یکی‌یکی و به
     * ترتیب؛ پیشرفت هر فایل روی کارتش دیده می‌شود و پیشرفت کلی هم بالای
     * صفحه. با لغو، دانلود فایل فعلی تمام می‌شود و بقیه نمی‌آیند.
     */
    suspend fun downloadAll(targets: List<Post>) {
        val pending = targets.filter { it.fileUrl !in downloadedUrls }
        if (pending.isEmpty()) return
        downloadAllRunning = true
        downloadAllTotal = pending.size
        downloadAllDone = 0
        try {
            for (post in pending) {
                currentCoroutineContext().ensureActive()
                if (findExistingLocalFile(context, post) == null) {
                    val dest = localFileFor(context, post)
                    PostsRepository.downloadPdf(post.fileUrl, dest.absolutePath) { downloaded, total ->
                        val fraction =
                            if (total != null && total > 0) downloaded.toFloat() / total else null
                        downloadProgress = downloadProgress + (post.fileUrl to fraction)
                    }
                    PdfFileUtils.normalizeDownloadedFile(dest)
                    downloadProgress = downloadProgress - post.fileUrl
                }
                downloadAllDone++
            }
        } finally {
            downloadAllRunning = false
            downloadsVersion++
        }
    }

    suspend fun load(showSpinner: Boolean = true) {
        if (showSpinner) loading = true
        error = null

        // بنر کمپین را هم تازه می‌کنیم؛ اگر بنر حذف شده باشد، با همین
        // لود پاک می‌شود. اگر دریافت بنر به‌خاطر خطای شبکه ناموفق باشد
        // هم بنر برای همین نشست می‌رود و با لود بعدی برمی‌گردد.
        banner = PostsRepository.fetchBanner()

        // نسخه‌ی تازه را هم می‌خوانیم تا دکمه‌ی آپدیت بالای صفحه بداند
        // نسخه‌ای هست یا نه؛ اگر نشد، دکمه همان حالت قبلی می‌ماند.
        latestRelease = PostsRepository.fetchLatestRelease()

        try {
            val fresh = PostsRepository.fetchPosts(context)
            allPosts = fresh
        } catch (e: Exception) {
            val cached = PostsRepository.loadCachedPosts(context)
            if (cached.isNotEmpty()) {
                allPosts = cached
                error = null
            } else {
                error = e.message ?: "خطای ناشناخته"
            }
        } finally {
            loading = false
            refreshing = false
        }

        // کتابخانه‌ی شخصی را تازه می‌کنیم: نشان‌شده‌ها، خوانده‌شده‌ها و
        // پیشرفت مطالعه ممکن است موقع خواندن عوض شده باشند.
        favorites = LibraryStore.getFavorites(context)
        readUrls = LibraryStore.getRead(context)
        readingProgress = LibraryStore.getAllProgress(context)
        // فهرست رمان‌های شناخته‌شده را هم به‌روز می‌کنیم تا ورکر خبر
        // رمان جدید فقط وقتی رمانی آمده که برنامه از آن موقع باز نشده
        // باشد خبر بدهد.
        if (allPosts.isNotEmpty()) {
            LibraryStore.setKnownPostUrls(context, allPosts.map { it.fileUrl }.toSet())
        }
    }

    // هر بار برنامه دوباره به حالت فعال برگردد، فهرست تازه می‌شود.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            load(showSpinner = allPosts.isEmpty())
        }
    }

    val filtered = remember(allPosts, query, activeTag, libraryFilter, favorites, downloadedUrls, readingProgress, readUrls, sortMode) {
        val q = query.trim().lowercase()
        val tag = activeTag?.lowercase()

        val base = allPosts.filter { post ->
            val text = "${post.fileName} ${post.description}".lowercase()
            (q.isEmpty() || text.contains(q)) &&
                (tag == null || text.contains(tag)) &&
                when (libraryFilter) {
                    LibraryFilter.FAVORITES -> post.fileUrl in favorites
                    LibraryFilter.DOWNLOADED -> post.fileUrl in downloadedUrls
                    LibraryFilter.UNFINISHED -> (readingProgress[post.fileUrl]?.page ?: 0) > 0
                    LibraryFilter.READ -> post.fileUrl in readUrls
                    LibraryFilter.ALL -> true
                }
        }
        // مرتب‌سازی: پیش‌فرض همان ترتیب فهرست است (تازه‌ترین اول، چون
        // فهرست برعکس شده). کد رمان هرچه بزرگ‌تر، تازه‌تر است.
        when (sortMode) {
            SortMode.NEWEST -> base.sortedByDescending { it.code }
            SortMode.OLDEST -> base.sortedBy { it.code }
            SortMode.NAME -> base.sortedBy { safeTitle(it.fileName) }
            SortMode.DEFAULT -> base
        }
    }

    // رمان‌هایی که الان در گرید هستند: فقط پنجره‌ی فعلی، نه کل فهرست.
    val visibleNovels = remember(filtered, novelLimit) {
        filtered.take(novelLimit)
    }

    // با عوض شدن جستجو، برچسب یا بخش کتابخانه، پنجره از اول شروع
    // می‌شود و لیست به بالا برمی‌گردد.
    // (تازه‌شدن فهرست با بازگشت به برنامه پنجره را صفر نمی‌کند تا اسکرول نپرد.)
    LaunchedEffect(query, activeTag, libraryFilter) {
        novelLimit = 60
        gridState.scrollToItem(0)
    }

    selectedPost?.let { post ->
        // حجم فایل را یک بار می‌خوانیم تا در صفحه‌ی جزئیات نشان داده شود.
        LaunchedEffect(post) {
            if (!fileSizes.containsKey(post.fileUrl)) {
                val size = PostsRepository.fetchFileSize(post.fileUrl)
                fileSizes = fileSizes + (post.fileUrl to size)
            }
        }
        PostDetailsSheet(
            post = post,
            isFavorite = post.fileUrl in favorites,
            onToggleFavorite = {
                val nowFavorite = post.fileUrl !in favorites
                LibraryStore.setFavorite(context, post.fileUrl, nowFavorite)
                favorites = if (nowFavorite) {
                    favorites + post.fileUrl
                } else {
                    favorites - post.fileUrl
                }
            },
            fileSize = fileSizes[post.fileUrl],
            isDownloaded = post.fileUrl in downloadedUrls,
            onDeleteDownloaded = {
                findExistingLocalFile(context, post)?.delete()
                downloadsVersion++
            },
            progress = readingProgress[post.fileUrl],
            onClearProgress = {
                LibraryStore.clearProgress(context, post.fileUrl)
                readingProgress = readingProgress - post.fileUrl
            },
            isRead = post.fileUrl in readUrls,
            onToggleRead = {
                if (post.fileUrl in readUrls) {
                    LibraryStore.unmarkAsRead(context, post.fileUrl)
                    readUrls = readUrls - post.fileUrl
                } else {
                    LibraryStore.markAsRead(context, post.fileUrl)
                    readUrls = readUrls + post.fileUrl
                    readingProgress = readingProgress - post.fileUrl
                }
            },
            onShare = { sharePost(context, post) },
            onDismiss = { selectedPost = null },
            onRead = {
                scope.launch {
                    openPost(post)
                    selectedPost = null
                }
            },
            onCopyLink = {
                copyToClipboard(context, "لینک فایل", post.fileUrl)
            }
        )
    }

    if (showUpdateSheet) {
        // نوتیفیکیشن روشن است یا نه؛ هر بار که صفحه باز می‌شود تازه خوانده می‌شود.
        val notificationsEnabled = remember(showUpdateSheet) {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        UpdateSheet(
            currentVersionName = installedVersionName(context),
            latestRelease = latestRelease,
            updateAvailable = updateAvailable,
            checking = updateChecking,
            downloading = updateDownloading,
            downloadProgress = updateDownloadProgress,
            updateError = updateError,
            notificationsEnabled = notificationsEnabled,
            onDismiss = { showUpdateSheet = false },
            onRecheck = {
                scope.launch {
                    updateChecking = true
                    updateError = null
                    latestRelease = PostsRepository.fetchLatestRelease()
                    updateChecking = false
                }
            },
            onUpdate = {
                val release = latestRelease ?: return@UpdateSheet
                scope.launch {
                    updateDownloading = true
                    updateError = null
                    // درصد را صفر نمی‌کنیم؛ اگر دانلود نیمه‌کاره بود، از
                    // همان‌جا ادامه می‌دهد و درصد همان‌جا می‌ماند.
                    try {
                        val dest = updateApkFile(context, release)
                        // اگر فایل کامل از قبل هست، دوباره دانلود نمی‌کنیم.
                        // کامل بودن با حجم ریلیز سنجیده می‌شود، نه فقط بودن فایل.
                        val complete = dest.exists() && dest.length() > 0 &&
                            (release.apkSize <= 0 || dest.length() == release.apkSize)
                        if (!complete) {
                            PostsRepository.downloadApk(
                                release.apkUrl,
                                dest.absolutePath,
                                release.apkSize.takeIf { it > 0 }
                            ) { downloaded, total ->
                                updateDownloadProgress =
                                    if (total != null && total > 0) downloaded.toFloat() / total else null
                            }
                        }
                        updateDownloading = false
                        showUpdateSheet = false
                        installApk(context, dest)
                    } catch (e: Exception) {
                        updateDownloading = false
                        // دانلود نیمه‌کاره می‌ماند؛ دفعه‌ی بعد از همان‌جا ادامه می‌دهد.
                        updateError = "دانلود قطع شد؛ دوباره بزن تا از همون‌جا ادامه بده"
                    }
                }
            }
        )
    }

    crashLog?.let { log ->
        AlertDialog(
            onDismissRequest = { crashLog = null },
            title = { Text("اپ دفعه‌ی قبل کرش کرده بود") },
            text = {
                Text(
                    log.take(4000),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    copyToClipboard(context, "crash log", log)
                    crashLog = null
                }) {
                    Text("کپی متن خطا")
                }
            },
            dismissButton = {
                TextButton(onClick = { crashLog = null }) {
                    Text("بستن")
                }
            }
        )
    }

    if (showDisplaySheet) {
        DisplaySettingsSheet(
            darkTheme = darkTheme,
            paletteIndex = paletteIndex,
            layoutMode = layoutMode,
            onDarkThemeChange = {
                darkTheme = it
                LibraryStore.setDarkTheme(context, it)
            },
            onPaletteChange = {
                paletteIndex = it
                LibraryStore.setPalette(context, it)
            },
            onLayoutChange = {
                layoutMode = it
                LibraryStore.setLayoutMode(context, it.key)
            },
            onDismiss = { showDisplaySheet = false }
        )
    }

    if (showSupportSheet) {
        SupportSheet(onDismiss = { showSupportSheet = false })
    }

    Scaffold(
        containerColor = PlumNight,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // هاله‌ی رنگی بالای صفحه، جانِ صفحه‌ی اصلی
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                RoseMain.copy(alpha = 0.16f),
                                RoseDeep.copy(alpha = 0.07f),
                                Color.Transparent
                            ),
                            radius = 900f
                        )
                    )
            )

            Column(modifier = Modifier.fillMaxSize()) {

              AnimatedVisibility(
                visible = !topCollapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
              ) {
               Column {
                ReaderHeader(
                    count = allPosts.size,
                    refreshing = refreshing,
                    onRefresh = {
                        scope.launch {
                            refreshing = true
                            load(showSpinner = allPosts.isEmpty())
                        }
                    },
                    onOpenLocal = {
                        pickLocalPdf.launch(
                            arrayOf("application/pdf", "application/octet-stream", "*/*")
                        )
                    },
                    onDonate = { openDonationPage(context) },
                    onDisplay = { showDisplaySheet = true },
                    onSupport = { showSupportSheet = true },
                    updateAvailable = updateAvailable,
                    onUpdateClick = {
                        scope.launch {
                            updateChecking = true
                            latestRelease = PostsRepository.fetchLatestRelease()
                            updateChecking = false
                            showUpdateSheet = true
                        }
                    }
                )

                // بنر ری‌اکشن درست زیر هدر رمانیسم، بالای جستجو.
                if (banner != null && !bannerDismissed) {
                    Spacer(Modifier.height(8.dp))
                    CampaignBanner(
                        banner = banner!!,
                        onDismiss = { bannerDismissed = true },
                        onReact = { openUrl(context, banner!!.postUrl) }
                    )
                }

                Spacer(Modifier.height(12.dp))

                SearchField(
                    query = query,
                    resultCount = filtered.size,
                    onQueryChange = {
                        query = it
                        activeTag = null
                        libraryFilter = LibraryFilter.ALL
                    }
                )
               }
              }

                Spacer(Modifier.height(10.dp))

                val continuePosts = remember(allPosts, readingProgress) {
                    allPosts
                        .filter { (readingProgress[it.fileUrl]?.page ?: 0) > 0 }
                        .sortedByDescending { readingProgress[it.fileUrl]?.updatedAt ?: 0L }
                }
                val showContinue = continuePosts.isNotEmpty() && query.isBlank() &&
                    activeTag == null && libraryFilter == LibraryFilter.ALL

                // ردیف تگ‌های جستجو: همه، عاشقانه، صحنه‌دار، ...
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(BookTags.size) { index ->
                        val tag = BookTags[index]
                        val isAll = tag == "همه"
                        val selected = if (isAll) activeTag == null && query.isBlank() && libraryFilter == LibraryFilter.ALL else activeTag == tag
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (isAll) {
                                    activeTag = null
                                } else {
                                    activeTag = if (activeTag == tag) null else tag
                                    query = ""
                                }
                                libraryFilter = LibraryFilter.ALL
                            },
                            label = { Text(tag) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(40.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PlumSurfaceHigh,
                                selectedContainerColor = RoseMain,
                                labelColor = InkSoft,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // ردیف جدا برای بخش‌های کتابخانه، زیر تگ‌ها: نشان‌شده‌ها،
                // دانلود شده‌ها، نیمه‌خوانده‌ها، خوانده‌شده‌ها. این‌ها صفحه‌ی
                // جدا هستند، نه تگ جستجو؛ ظاهرشان مثل تگ‌هاست. زدن دوباره‌ی
                // چیپ فعال، بخش را برمی‌دارد.
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // وقتی بخش بالا جمع شده، «ادامه‌ی مطالعه» اینجا کنار
                    // نشان‌شده‌ها می‌آید؛ زدنش برمی‌گردد بالای لیست و
                    // بخش ادامه‌ی مطالعه دوباره باز می‌شود.
                    if (topCollapsed && showContinue) {
                        item {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    scope.launch { gridState.animateScrollToItem(0) }
                                },
                                label = { Text("ادامه‌ی مطالعه") },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(40.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = RoseMain,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                    item {
                        LibraryFilterChip(
                            filter = LibraryFilter.FAVORITES,
                            selected = libraryFilter == LibraryFilter.FAVORITES,
                            onClick = {
                                libraryFilter = if (libraryFilter == LibraryFilter.FAVORITES) {
                                    LibraryFilter.ALL
                                } else {
                                    LibraryFilter.FAVORITES
                                }
                                activeTag = null
                                query = ""
                            }
                        )
                    }
                    item {
                        LibraryFilterChip(
                            filter = LibraryFilter.DOWNLOADED,
                            selected = libraryFilter == LibraryFilter.DOWNLOADED,
                            onClick = {
                                libraryFilter = if (libraryFilter == LibraryFilter.DOWNLOADED) {
                                    LibraryFilter.ALL
                                } else {
                                    LibraryFilter.DOWNLOADED
                                }
                                activeTag = null
                                query = ""
                            }
                        )
                    }
                    item {
                        LibraryFilterChip(
                            filter = LibraryFilter.UNFINISHED,
                            selected = libraryFilter == LibraryFilter.UNFINISHED,
                            onClick = {
                                libraryFilter = if (libraryFilter == LibraryFilter.UNFINISHED) {
                                    LibraryFilter.ALL
                                } else {
                                    LibraryFilter.UNFINISHED
                                }
                                activeTag = null
                                query = ""
                            }
                        )
                    }
                    item {
                        LibraryFilterChip(
                            filter = LibraryFilter.READ,
                            selected = libraryFilter == LibraryFilter.READ,
                            onClick = {
                                libraryFilter = if (libraryFilter == LibraryFilter.READ) {
                                    LibraryFilter.ALL
                                } else {
                                    LibraryFilter.READ
                                }
                                activeTag = null
                                query = ""
                            }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // ردیف شمارش + مرتب‌سازی + دانلود همه.
                var showSortMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            libraryFilter == LibraryFilter.FAVORITES -> "نشان‌شده‌ها: ${formatCount(filtered.size)}"
                            libraryFilter == LibraryFilter.DOWNLOADED -> "دانلود شده‌ها: ${formatCount(filtered.size)}"
                            libraryFilter == LibraryFilter.UNFINISHED -> "نیمه‌خوانده‌ها: ${formatCount(filtered.size)}"
                            libraryFilter == LibraryFilter.READ -> "خوانده شده‌ها: ${formatCount(filtered.size)}"
                            query.isBlank() && activeTag == null -> "مجموع: ${formatCount(allPosts.size)}"
                            else -> "نتیجه جستجو: ${formatCount(filtered.size)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSoft,
                        textAlign = TextAlign.Right
                    )
                    Spacer(Modifier.weight(1f))
                    // مرتب‌سازی فهرست.
                    Box {
                        TextButton(
                            onClick = { showSortMenu = true },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Sort,
                                contentDescription = null,
                                tint = InkSoft,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(sortMode.label, color = InkSoft, fontSize = 12.sp)
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortMode.values().forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode.label) },
                                    onClick = {
                                        sortMode = mode
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                    // دانلود همه‌ی رمان‌های فیلترشده که هنوز دانلود نشده‌اند.
                    val notDownloadedCount = filtered.count { it.fileUrl !in downloadedUrls }
                    if (!downloadAllRunning && notDownloadedCount > 0) {
                        TextButton(
                            onClick = {
                                downloadAllJob = scope.launch { downloadAll(filtered) }
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("دانلود همه", color = RoseMain, fontSize = 12.sp)
                        }
                    }
                }

                // پیشرفت دانلود همه، با دکمه‌ی لغو.
                if (downloadAllRunning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LinearProgressIndicator(
                            progress = if (downloadAllTotal > 0) {
                                downloadAllDone.toFloat() / downloadAllTotal
                            } else {
                                0f
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = RoseMain,
                            trackColor = PlumSurfaceHigh
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "دانلود همه: ${toPersianDigits(downloadAllDone)} از ${toPersianDigits(downloadAllTotal)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSoft
                        )
                        IconButton(
                            onClick = { downloadAllJob?.cancel() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "لغو دانلود همه",
                                tint = InkSoft,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // ادامه‌ی مطالعه: ردیف افقی رمان‌های نیمه‌خوانده، مثل آنلاین.
              AnimatedVisibility(
                visible = !topCollapsed && showContinue,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
              ) {
               Column {
                    Text(
                        text = "ادامه‌ی مطالعه",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(continuePosts.size) { index ->
                            val post = continuePosts[index]
                            val progress = readingProgress[post.fileUrl]
                            Card(
                                modifier = Modifier
                                    .width(170.dp)
                                    .clickable { scope.launch { openPost(post) } },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PlumSurface),
                                border = BorderStroke(1.dp, OutlineSoft.copy(alpha = 0.55f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = safeTitle(post.fileName),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.heightIn(min = 54.dp)
                                    )
                                    if (progress != null) {
                                        Text(
                                            text = if (progress.totalPages > 0) {
                                                "صفحه‌ی ${toPersianDigits(progress.page + 1)} از ${toPersianDigits(progress.totalPages)}"
                                            } else {
                                                "صفحه‌ی ${toPersianDigits(progress.page + 1)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RoseMain
                                        )
                                        if (progress.totalPages > 0) {
                                            Spacer(Modifier.height(6.dp))
                                            LinearProgressIndicator(
                                                progress = (progress.page + 1).toFloat() /
                                                    progress.totalPages.coerceAtLeast(1),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(2.dp)),
                                                color = RoseMain,
                                                trackColor = PlumSurfaceHigh
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
               }
              }

                when {
                    loading && allPosts.isEmpty() -> SkeletonGrid()

                    error != null && allPosts.isEmpty() -> MessageState(
                        icon = Icons.Outlined.ErrorOutline,
                        title = "دسترسی به فهرست رمان‌ها ممکن نشد",
                        message = error ?: "",
                        actionText = "تلاش دوباره",
                        onAction = { scope.launch { load() } }
                    )

                    filtered.isEmpty() -> {
                        // پیام خالی بودن بخش‌های کتابخانه با جستجوی خالی فرق می‌کند.
                        val (emptyTitle, emptyMessage) = when (libraryFilter) {
                            LibraryFilter.FAVORITES -> "هنوز رمانی را نشان نکرده‌ای" to
                                "با زدن قلب روی کارت هر رمان، آن را اینجا ذخیره کن."
                            LibraryFilter.DOWNLOADED -> "هنوز رمانی دانلود نکرده‌ای" to
                                "با زدن «مطالعه» روی هر رمان فایلش دانلود می‌شود؛ یا «دانلود همه» را بزن."
                            LibraryFilter.UNFINISHED -> "رمان نیمه‌خوانده‌ای نداری" to
                                "وقتی رمانی را تا نصفه بخوانی، اینجا می‌آید تا ادامه‌اش بدهی."
                            LibraryFilter.READ -> "هنوز رمانی را خوانده‌شده نکرده‌ای" to
                                "رمان نیمه‌خوانده را با تیک ✓ به اینجا بفرست."
                            LibraryFilter.ALL -> "رمانی پیدا نشد" to
                                "واژه‌ی دیگری را امتحان کن یا برچسب را بردار."
                        }
                        MessageState(
                            icon = Icons.Outlined.SearchOff,
                            title = emptyTitle,
                            message = emptyMessage,
                            actionText = null,
                            onAction = null
                        )
                    }

                    else -> BoxWithConstraints(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (layoutMode == LayoutMode.GRID) 2 else 1),
                            modifier = Modifier.fillMaxSize(),
                            state = gridState,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                            flingBehavior = flingBehavior
                        ) {
                        // بنرها بین رمان‌ها تکرار می‌شوند: بعد از ۶ رمان اول،
                        // بعد هر ۳۰ رمان، به پهنای دو ستون. جمله‌ی بنرها یکی
                        // نیست؛ یکی در میان جمله‌ی دوم را نشان می‌دهند.
                        var cursor = 0
                        var bannerCount = 0
                        while (cursor < visibleNovels.size) {
                            val chunkSize = if (cursor == 0) 6 else 30
                            val end = minOf(cursor + chunkSize, visibleNovels.size)
                            val chunk = visibleNovels.subList(cursor, end)
                            items(
                                items = chunk,
                                key = { "${it.fileName}|${it.fileUrl}" },
                                contentType = { "book" }
                            ) { post ->
                                // وقتی آخرین رمان پنجره‌ی فعلی ساخته می‌شود،
                                // ۶۰ رمان بعدی به گرید اضافه می‌شوند. Lazy فقط
                                // آیتم‌های دیده‌شده را می‌سازد، پس این دقیقاً
                                // وقتی اتفاق می‌افتد که کاربر به انتهای پنجره
                                // رسیده؛ مثل بازی که فقط سمتی را می‌سازد که دیده می‌شود.
                                // (قبلاً با snapshotFlow روی layoutInfo بود که
                                // به انتها نمی‌رسید و لیست روی ۶۰ تا گیر می‌کرد.)
                                if (post == visibleNovels.lastOrNull()) {
                                    LaunchedEffect(post) {
                                        if (novelLimit < filtered.size) {
                                            novelLimit = minOf(novelLimit + 60, filtered.size)
                                        }
                                    }
                                }
                                BookCard(
                                    layoutMode = layoutMode,
                                    post = post,
                                    isDownloading = downloadingUrl == post.fileUrl,
                                    downloadProgress = downloadProgress[post.fileUrl],
                                    isFavorite = post.fileUrl in favorites,
                                    onToggleFavorite = {
                                        val nowFavorite = post.fileUrl !in favorites
                                        LibraryStore.setFavorite(context, post.fileUrl, nowFavorite)
                                        favorites = if (nowFavorite) {
                                            favorites + post.fileUrl
                                        } else {
                                            favorites - post.fileUrl
                                        }
                                    },
                                    isDownloaded = post.fileUrl in downloadedUrls,
                                    progress = readingProgress[post.fileUrl],
                                    isRead = post.fileUrl in readUrls,
                                    onToggleRead = {
                                        if (post.fileUrl in readUrls) {
                                            LibraryStore.unmarkAsRead(context, post.fileUrl)
                                            readUrls = readUrls - post.fileUrl
                                        } else {
                                            LibraryStore.markAsRead(context, post.fileUrl)
                                            readUrls = readUrls + post.fileUrl
                                            readingProgress = readingProgress - post.fileUrl
                                        }
                                    },
                                    onShowSummary = { selectedPost = post },
                                    onOpen = {
                                        scope.launch { openPost(post) }
                                    }
                                )
                            }
                            cursor = end
                            if (banner != null && !bannerDismissed && cursor < visibleNovels.size) {
                                val alternate = bannerCount % 2 == 1
                                item(span = { GridItemSpan(if (layoutMode == LayoutMode.GRID) 2 else 1) }) {
                                    CampaignBanner(
                                        banner = banner!!,
                                        useAlternateText = alternate,
                                        onDismiss = { bannerDismissed = true },
                                        onReact = { openUrl(context, banner!!.postUrl) }
                                    )
                                }
                                bannerCount++
                            }
                        }
                    }
                    // نوار اسکرول گوشه‌ی راست (فیزیکی): با کشیدنش بالا و
                    // پایین می‌روی؛ جایگذاری مطلق است تا در چیدمان
                    // راست‌به‌چپ هم سمت راست بماند.
                    val scrollbarWidth = 20.dp
                    FastScroller(
                        state = gridState,
                        totalItems = filtered.size,
                        trackHeightDp = maxHeight,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (maxWidth - scrollbarWidth).roundToPx(),
                                    0
                                )
                            }
                            .fillMaxHeight()
                            .width(scrollbarWidth)
                    )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderHeader(
    count: Int,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenLocal: () -> Unit,
    onDonate: () -> Unit,
    onDisplay: () -> Unit,
    onSupport: () -> Unit,
    updateAvailable: Boolean,
    onUpdateClick: () -> Unit,
) {
    // انیمیشن چرخش فقط وقتی رفرش فعال است ساخته می‌شود؛ قبلاً بی‌وقفه
    // در حال اجرا بود و هدر را هر فریم بازرسم می‌کرد که اسکرول را کند می‌کرد.
    val angle: Float = if (refreshing) {
        val spin = rememberInfiniteTransition(label = "refreshSpin")
        spin.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing))
        ).value
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(RoseMain, RoseDeep))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.MenuBook,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "رمانیسم",
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (count > 0) {
                    "${formatCount(count)} آماده‌ی مطالعه"
                } else {
                    "در حال همگام‌سازی با romanism.ir…"
                },
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
      }

      // دکمه‌های هدر در ردیف جدا و تمام‌عرض تا عنوان فشرده نشود؛
      // هرکدام هدف لمسی ۴۸dp دارند و یکنواخت پخش شده‌اند.
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        // دکمه‌ی آپدیت: وقتی نسخه‌ی تازه هست پررنگ و با نقطه‌ی قرمز،
        // وقتی نیست کم‌رنگ تا معلوم باشد چیزی برای آپدیت نیست.
        IconButton(onClick = onUpdateClick, modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = "به‌روزرسانی برنامه",
                    tint = if (updateAvailable) RoseMain
                        else InkSoft.copy(alpha = 0.35f),
                    modifier = Modifier.size(if (updateAvailable) 26.dp else 24.dp)
                )
                if (updateAvailable) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(RoseMain)
                    )
                }
            }
        }

        IconButton(onClick = onRefresh, enabled = !refreshing, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = "به‌روزرسانی",
                tint = if (refreshing) RoseMain else InkSoft,
                modifier = Modifier.graphicsLayer {
                    rotationZ = if (refreshing) angle else 0f
                }
            )
        }

        IconButton(onClick = onOpenLocal, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = "باز کردن فایل",
                tint = InkSoft
            )
        }

        IconButton(onClick = onSupport, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.SupportAgent,
                contentDescription = "پشتیبانی",
                tint = InkSoft
            )
        }

        IconButton(onClick = onDisplay, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "تنظیم نمایش",
                tint = InkSoft
            )
        }

        IconButton(onClick = onDonate, modifier = Modifier.size(48.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(PlumSurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                Text("💰", fontSize = 16.sp)
            }
        }
      }
    }
}

@Composable
private fun LibraryFilterChip(
    filter: LibraryFilter,
    selected: Boolean,
    onClick: () -> Unit,
) {
    // مثل تگ‌ها: فقط متن، همان شکل و رنگ چیپ‌های تگ.
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(filter.label) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.height(40.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = PlumSurfaceHigh,
            selectedContainerColor = RoseMain,
            labelColor = InkSoft,
            selectedLabelColor = Color.White
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(
    query: String,
    resultCount: Int,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        placeholder = { Text("جستجو در کتاب‌ها…") },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = InkSoft
            )
        },
        trailingIcon = {
            Text(
                text = toPersianDigits(resultCount),
                style = MaterialTheme.typography.labelMedium,
                color = InkSoft,
                modifier = Modifier.padding(end = 12.dp)
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = TextFieldDefaults.outlinedTextFieldColors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            cursorColor = RoseMain,
            focusedBorderColor = RoseMain,
            unfocusedBorderColor = OutlineSoft,
            focusedLeadingIconColor = RoseMain,
            unfocusedLeadingIconColor = InkSoft
        )
    )
}

@Composable
private fun FastScroller(
    state: LazyGridState,
    totalItems: Int,
    trackHeightDp: Dp,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    val layoutInfo = state.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    // تعداد کل رمان‌ها از فهرست کامل می‌آید، نه از پنجره‌ی فعلی گرید؛
    // وگرنه با بزرگ‌شدن پنجره نوار و انگشتش می‌پریدند.
    val viewportHeight = layoutInfo.viewportSize.height

    // میانگین ارتفاع هر ردیف؛ کارت‌ها هم‌اندازه‌اند، پس تخمین پایدار است.
    val avgRowHeight = if (visibleItems.isEmpty()) 0f
        else visibleItems.map { it.size.height.toFloat() }.average().toFloat()
    val totalRows = (totalItems + 1) / 2
    val totalHeight = avgRowHeight * totalRows
    val maxScroll = (totalHeight - viewportHeight).coerceAtLeast(0f)

    val firstVisible = visibleItems.firstOrNull()
    val scrolled = if (firstVisible == null) 0f
        else (firstVisible.index / 2) * avgRowHeight - firstVisible.offset.y.toFloat()
    // ارتفاع نوار از BoxWithConstraints می‌آید؛ همان ارتفاع گرید است.
    val trackHeight = with(density) { trackHeightDp.toPx() }
    val minThumb = with(density) { 48.dp.toPx() }
    val thumbHeight = if (trackHeight <= 0f || totalHeight <= 0f) 0f
        else (viewportHeight / totalHeight * trackHeight).coerceIn(minThumb, trackHeight)
    val travel = (trackHeight - thumbHeight).coerceAtLeast(0f)
    val thumbOffset = if (travel <= 0f || maxScroll <= 0f) 0f
        else (scrolled / maxScroll * travel).coerceIn(0f, travel)
    val scrollFactor = if (travel <= 0f) 0f else maxScroll / travel

    val dragState = rememberDraggableState { delta ->
        coroutineScope.launch {
            // LazyGridState خودش scrollBy ندارد؛ از ScrollableState.scroll
            // با ScrollScope.scrollBy استفاده می‌کنیم.
            state.scroll { scrollBy(delta * scrollFactor) }
        }
    }

    // فقط وقتی محتوا از صفحه بلندتر است نوار را نشان بده.
    val showScrollbar = totalItems > 0 && viewportHeight > 0 && maxScroll > 0f && thumbHeight > 0f

    Box(
        modifier = modifier
            .draggable(
                orientation = Orientation.Vertical,
                state = dragState
            )
    ) {
        if (showScrollbar) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, thumbOffset.roundToInt()) }
                    .align(Alignment.TopCenter)
                    .width(6.dp)
                    .height(with(density) { thumbHeight.toDp() })
                    .clip(RoundedCornerShape(3.dp))
                    .background(RoseMain)
            )
        }
    }
}

@Composable
private fun CampaignBanner(
    banner: BannerConfig,
    onDismiss: () -> Unit,
    onReact: () -> Unit,
    // جمله‌ی دوم برای بنرهای یکی‌درمیان بین رمان‌ها؛ همه‌ی بنرها یکی نیستند.
    useAlternateText: Boolean = false,
) {
    // بنر نازک و ظریف: یک خط، فونت کوچک، حاشیه‌ی باریک.
    val title = if (useAlternateText) {
        "یه ری‌اکشن کوچیک، یه حمایت بزرگه"
    } else {
        banner.title.ifBlank { "با یه ری‌اکشن از ما حمایت کن" }
    }
    val line = title +
        if (banner.target > 0) " · هدف: ${toPersianDigits(banner.target)} واکنش" else ""
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = PlumSurfaceHigh),
        border = BorderStroke(0.5.dp, RoseMain.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("❤️", fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onReact,
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Text("ری‌اکشن بزن", fontSize = 12.sp, color = RoseMain)
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "بستن بنر",
                    tint = InkSoft,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun BookCard(
    layoutMode: LayoutMode = LayoutMode.GRID,
    post: Post,
    isDownloading: Boolean,
    downloadProgress: Float?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    isDownloaded: Boolean,
    progress: LibraryStore.ReadingProgress?,
    isRead: Boolean,
    onToggleRead: () -> Unit,
    onShowSummary: () -> Unit,
    onOpen: () -> Unit,
) {
    val isBin = post.fileName.lowercase().endsWith(".bin")
    // تگ‌ها و متن خلاصه فقط وقتی محتوای پست عوض شود محاسبه می‌شوند، نه با هر بازرسم.
    val tags = remember(post.description) { extractTags(post.description) }
    val titleText = remember(post.fileName) { safeTitle(post.fileName) }
    val snippetText = remember(post.description) { snippet(post.description) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onShowSummary)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PlumSurface),
            // سایه‌ی کارت خاموش است: رندر سایه برای هر کارت موقع اسکرول
            // روی گوشی‌های ضعیف گران تمام می‌شد.
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, OutlineSoft.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // عنوان + قلب نشان‌کردن.
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                    )
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Outlined.Favorite
                            },
                            contentDescription = if (isFavorite) "حذف از نشان‌شده‌ها" else "نشان کردن",
                            tint = if (isFavorite) RoseMain else InkSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (layoutMode != LayoutMode.ROW) {
                    Text(
                        text = snippetText,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                        maxLines = if (layoutMode == LayoutMode.FULL) 6 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.heightIn(
                            min = if (layoutMode == LayoutMode.FULL) 0.dp else 40.dp
                        )
                    )
                }

                // «دانلود شده» و «ادامه از صفحه‌ی…»؛ هرکدام که باشد نشان داده می‌شود.
                // تیک خوانده‌شدن هم اینجاست: روی رمان نیمه‌خوانده که بزنی،
                // به بخش خوانده‌شده‌ها می‌رود؛ روی خوانده‌شده که بزنی برمی‌گردد.
                if (isDownloaded || progress != null || isRead) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isDownloaded) {
                            Text(
                                text = "✓ دانلود شده",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldSoft
                            )
                        }
                        if (progress != null) {
                            val pageText = if (progress.totalPages > 0) {
                                "ادامه از صفحه‌ی ${toPersianDigits(progress.page + 1)} از ${toPersianDigits(progress.totalPages)}"
                            } else {
                                "ادامه از صفحه‌ی ${toPersianDigits(progress.page + 1)}"
                            }
                            Text(
                                text = pageText,
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseMain,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (progress != null || isRead) {
                            IconButton(
                                onClick = onToggleRead,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = if (isRead) {
                                        "حذف از خوانده‌شده‌ها"
                                    } else {
                                        "خوانده شده"
                                    },
                                    tint = if (isRead) GoldSoft else InkSoft,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // برچسب نوع فایل (PDF/BIN) + تگ‌ها در یک ردیف؛ بخش رنگی جلد
                // برداشته شد تا رندر هر کارت سبک‌تر و اسکرول روان‌تر شود.
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(PlumSurfaceHigh)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isBin) "BIN" else "PDF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBin) GoldSoft else InkSoft,
                            maxLines = 1
                        )
                    }
                    if (tags.isNotEmpty()) {
                        // تگ‌ها حداکثر ۴ عدد کوتاه‌اند؛ Row ساده به‌جای LazyRow تو در تو
                        // که موقع اسکرول گرید هزینه‌ی زیادی داشت.
                        tags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(PlumSurfaceHigh)
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSoft,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                GradientPill(
                    text = if (isDownloading) "در حال آماده‌سازی…" else "مطالعه",
                    enabled = !isDownloading,
                    progress = if (isDownloading) downloadProgress else null,
                    onClick = onOpen
                )
            }
        }
    }
}

private fun snippet(description: String): String {
    val cleaned = description
        .replace("\n", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return when {
        cleaned.isBlank() -> "برای دیدن توضیحی، کارت را لمس کن."
        cleaned.length <= 90 -> cleaned
        else -> cleaned.take(88).trimEnd() + "…"
    }
}

@Composable
private fun GradientPill(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // پیشرفت دانلود ۰ تا ۱؛ null یعنی حجم فایل نامشخص است (نشانگر چرخان).
    progress: Float? = null,
) {
    val alpha = if (enabled) 1f else 0.45f
    // رنگ دکمه ثابت است؛ گرادیان برداشته شد تا رندر هر کارت سبک‌تر شود.
    val bgColor = RoseMain.copy(alpha = alpha)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (enabled) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = alpha)
            )
        } else if (progress != null) {
            val percent = (progress * 100).roundToInt().coerceIn(0, 100)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "${toPersianDigits(percent)}٪ دانلود شده",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1
                )
                Spacer(Modifier.width(10.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f)
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateSheet(
    currentVersionName: String,
    latestRelease: ReleaseInfo?,
    updateAvailable: Boolean,
    checking: Boolean,
    downloading: Boolean,
    downloadProgress: Float?,
    updateError: String?,
    notificationsEnabled: Boolean,
    onDismiss: () -> Unit,
    onRecheck: () -> Unit,
    onUpdate: () -> Unit,
) {
    val context = LocalContext.current
    var myketLink by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        myketLink = PostsRepository.fetchMyketLink()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PlumSurface,
        contentColor = Ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "به‌روزرسانی برنامه",
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "نسخه‌ی فعلی: $currentVersionName",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSoft
            )

            Spacer(Modifier.height(16.dp))

            when {
                checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = RoseMain,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "در حال بررسی نسخه‌ی تازه…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Ink
                        )
                    }
                }
                downloading -> {
                    Text(
                        text = "در حال دانلود آپدیت…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink
                    )
                    Spacer(Modifier.height(12.dp))
                    if (downloadProgress != null) {
                        LinearProgressIndicator(
                            progress = downloadProgress,
                            modifier = Modifier.fillMaxWidth(),
                            color = RoseMain,
                            trackColor = PlumSurfaceHigh
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${toPersianDigits((downloadProgress * 100).toInt())}٪ دانلود شده",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSoft
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = RoseMain,
                            trackColor = PlumSurfaceHigh
                        )
                    }
                }
                latestRelease == null -> {
                    Text(
                        text = "نتونستم به سرور برسم؛ اینترنت رو چک کن و دوباره امتحان کن.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink
                    )
                    Spacer(Modifier.height(16.dp))
                    GradientPill(
                        text = "تلاش دوباره",
                        enabled = true,
                        onClick = onRecheck,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                updateAvailable -> {
                    Text(
                        text = "یه نسخه‌ی جدید اومده! نسخه‌ی ${latestRelease.versionName}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink
                    )
                    if (updateError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = updateError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFCF6679)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    GradientPill(
                        // اگر دانلود نیمه‌کاره بود، دکمه «ادامه‌ی دانلود» است.
                        text = if (downloadProgress != null && downloadProgress > 0f && downloadProgress < 1f) {
                            "ادامه‌ی دانلود"
                        } else {
                            "آپدیت مستقیم"
                        },
                        enabled = true,
                        onClick = onUpdate,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                else -> {
                    Text(
                        text = "ممنونم که حواست بهمون هست ولی تو آخرین نسخه رو داری",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "نسخه‌ی ${latestRelease.versionName} تازه‌ترین نسخه است.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSoft
                    )
                }
            }

            // مسیر دوم آپدیت: مایکت. لینکش از پنل لینک‌های ربات می‌آید؛
            // تا وقتی تنظیم نشده دکمه غیرفعال و «به‌زودی» است.
            if (!downloading) {
                Spacer(Modifier.height(12.dp))
                GradientPill(
                    text = if (myketLink.isBlank()) "آپدیت با مایکت (به‌زودی)" else "آپدیت با مایکت",
                    enabled = myketLink.isNotBlank(),
                    onClick = { openUrl(context, myketLink) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // اگر نوتیفیکیشن خاموش است، خبر آپدیت‌های بعدی به او نمی‌رسد.
            if (!notificationsEnabled) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "نوتیفیکیشن برنامه خاموشه؛ برای اینکه خبر آپدیت بهت برسه، از تنظیمات برنامه اجازه‌ی اعلان را بده.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSoft
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PostDetailsSheet(
    post: Post,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    fileSize: Long?,
    isDownloaded: Boolean,
    onDeleteDownloaded: () -> Unit,
    progress: LibraryStore.ReadingProgress?,
    onClearProgress: () -> Unit,
    isRead: Boolean,
    onToggleRead: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    onRead: () -> Unit,
    onCopyLink: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PlumSurface,
        contentColor = Ink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 22.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                text = safeTitle(post.fileName),
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isBin = post.fileName.lowercase().endsWith(".bin")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(PlumSurfaceHigh)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (isBin) "فایل BIN" else "فایل PDF",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBin) GoldSoft else RoseMain
                    )
                }
                Text(
                    text = "دانلود و مطالعه با همین برنامه",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSoft
                )
            }

            Spacer(Modifier.height(10.dp))

            // حجم فایل، قبل از دانلود؛ اگر هنوز خوانده نشده «در حال دریافت…».
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "حجم فایل:",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSoft
                )
                Text(
                    text = formatFileSize(fileSize),
                    style = MaterialTheme.typography.labelMedium,
                    color = Ink
                )
                if (isDownloaded) {
                    Text(
                        text = "· دانلود شده",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldSoft
                    )
                }
            }

            // ادامه‌ی خواندن: اگر تا صفحه‌ای خوانده‌ای، اینجا نشان داده
            // می‌شود و با «مطالعه» از همان صفحه باز می‌شود.
            if (progress != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val pageText = if (progress.totalPages > 0) {
                        "ادامه از صفحه‌ی ${toPersianDigits(progress.page + 1)} از ${toPersianDigits(progress.totalPages)}"
                    } else {
                        "ادامه از صفحه‌ی ${toPersianDigits(progress.page + 1)}"
                    }
                    Text(
                        text = pageText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RoseMain,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearProgress) {
                        Text("پاک کردن پیشرفت", color = InkSoft)
                    }
                }
            }

            // تیک خوانده‌شدن: رمان نیمه‌خوانده با یک کلیک به بخش
            // خوانده‌شده‌ها می‌رود؛ خوانده‌شده با یک کلیک برمی‌گردد.
            if (progress != null || isRead) {
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = onToggleRead,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (isRead) GoldSoft else RoseMain,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isRead) {
                            "خوانده شده ✓؛ حذف از خوانده‌شده‌ها"
                        } else {
                            "تمام شد ✓؛ بفرست به خوانده‌شده‌ها"
                        },
                        color = if (isRead) GoldSoft else RoseMain
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = post.description.ifBlank { "متنی برای این مورد ثبت نشده است." },
                style = MaterialTheme.typography.bodyLarge,
                color = Ink.copy(alpha = 0.92f),
                textAlign = TextAlign.Right,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GradientPill(
                    text = "مطالعه",
                    enabled = true,
                    onClick = onRead,
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Outlined.Favorite
                        },
                        contentDescription = if (isFavorite) "حذف از نشان‌شده‌ها" else "نشان کردن",
                        tint = if (isFavorite) RoseMain else InkSoft
                    )
                }

                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "اشتراک‌گذاری رمان",
                        tint = InkSoft
                    )
                }

                TextButton(onClick = onCopyLink) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = InkSoft,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("کپی لینک", color = InkSoft)
                }
            }

            // حذف فایل دانلودشده برای خالی کردن حافظه.
            if (isDownloaded) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = onDeleteDownloaded,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = Color(0xFFCF6679),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("حذف فایل دانلودشده", color = Color(0xFFCF6679))
                }
            }
        }
    }
}

@Composable
private fun MessageState(
    icon: ImageVector,
    title: String,
    message: String,
    actionText: String?,
    onAction: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(PlumSurfaceHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RoseMain.copy(alpha = 0.9f),
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
            textAlign = TextAlign.Center
        )

        if (message.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = InkSoft,
                textAlign = TextAlign.Center
            )
        }

        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            TextButton(onClick = onAction) {
                Text(actionText, color = RoseMain)
            }
        }
    }
}

@Composable
private fun SkeletonGrid() {
    val brush = shimmerBrush()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        userScrollEnabled = false
    ) {
        items(6) { index ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PlumSurface),
                border = BorderStroke(1.dp, OutlineSoft.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.85f else 0.65f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.95f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(brush)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(brush)
                    )
                }
            }
        }
    }
}
