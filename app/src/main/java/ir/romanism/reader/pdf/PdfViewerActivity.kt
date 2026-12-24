package ir.romanism.reader.pdf

import android.content.Intent
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.bottomsheet.BottomSheetDialog
import ir.romanism.reader.LibraryStore
import ir.romanism.reader.R
import java.io.File

/**
 * PDF reader. It can be launched either by the app itself or directly from
 * Android file managers using ACTION_VIEW for PDF/BIN documents.
 *
 * صفحه‌ی مطالعه با نوار شناور گرادیانی، حالت تمام‌صفحه (با یک ضربه روی
 * خود سند)، فیلتر شب سه‌ مرحله‌ای، نشانگر صفحه، رفتن به صفحه، نشانک،
 * روشنایی و روشن ماندن صفحه.
 *
 * دو نکته‌ی مهم:
 * - ضربه برای پنهان/نمایش منو در dispatchTouchEvent اکتیویتی تشخیص
 *   داده می‌شود، نه روی کانتینر؛ چون PdfView لمس را مصرف می‌کند و
 *   شنونده‌ی روی کانتینر پدر هرگز صدا نمی‌خورد.
 * - لینک‌های خارجی داخل PDF باز نمی‌شوند؛ ResumePdfViewerFragment
 *   onLinkClicked را true برمی‌گرداند.
 */
class PdfViewerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_TITLE = "extra_title"
        // کلید پیشرفت مطالعه (معمولاً آدرس فایل رمان)؛ اگر نباشد، خود URI کلید می‌شود.
        const val EXTRA_DOC_KEY = "extra_doc_key"
        private const val MIN_LOADING_MS = 450L
    }

    private var viewer: ResumePdfViewerFragment? = null
    private var documentUri: Uri? = null
    private var temporaryPdf: File? = null
    // کلید و عنوان سند برای ذخیره‌ی «ادامه‌ی خواندن».
    private var docKey: String? = null
    private var docTitle: String = "رمان"
    private var savedPage: Int = 0
    // سند لود شده یا نه؛ اگر قبل از لود بیرون بروی، پیشرفت قبلی پاک نمی‌شود.
    private var documentLoaded = false

    private lateinit var toolbar: View
    private lateinit var pdfContainer: FrameLayout
    private lateinit var loadingOverlay: View
    private lateinit var dimOverlay: View
    private lateinit var bottomPill: View
    private lateinit var btnNight: ImageButton
    private lateinit var btnBookmark: ImageButton
    private lateinit var tvPage: TextView

    private var chromeVisible = true
    private var nightLevel = 0
    private var statusBarInset = 0
    private var navBarInset = 0
    private var currentPage = 0
    private var totalPages = 0

    // تشخیص ضربه‌ی تکی روی سند؛ همه‌ی لمس‌ها را می‌بیند ولی هیچ‌کدام
    // را مصرف نمی‌کند، پس زوم و اسکرول کتابخانه سالم می‌ماند.
    private val tapDetector by lazy {
        GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (isTapOnPdf(e)) {
                        setChromeVisible(!chromeVisible)
                        return true
                    }
                    return false
                }
            }
        )
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        tapDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    /** ضربه فقط وقتی روی خود سند حساب می‌شود که روی نوار بالا/پایین نباشد. */
    private fun isTapOnPdf(e: MotionEvent): Boolean {
        if (loadingOverlay.visibility == View.VISIBLE) return false
        val x = e.rawX.toInt()
        val y = e.rawY.toInt()
        val toolbarRect = Rect().also { toolbar.getGlobalVisibleRect(it) }
        if (toolbarRect.contains(x, y)) return false
        if (bottomPill.isVisible) {
            val pillRect = Rect().also { bottomPill.getGlobalVisibleRect(it) }
            if (pillRect.contains(x, y)) return false
        }
        return true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pdf_viewer)

        toolbar = findViewById(R.id.toolbar)
        pdfContainer = findViewById(R.id.pdfContainer)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        dimOverlay = findViewById(R.id.dimOverlay)
        bottomPill = findViewById(R.id.bottomPill)
        btnNight = findViewById(R.id.btnNight)
        btnBookmark = findViewById(R.id.btnBookmark)
        tvPage = findViewById(R.id.tvPage)

        loadingOverlay.visibility = View.VISIBLE
        loadingOverlay.alpha = 1f

        findViewById<TextView>(R.id.tvTitle).isSelected = true
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageButton>(R.id.btnSearch).setOnClickListener {
            try {
                viewer?.isTextSearchActive = true
            } catch (e: Exception) {
                toast("جست‌وجو در دسترس نیست: ${e.message}")
            }
        }
        findViewById<ImageButton>(R.id.btnShare).setOnClickListener { shareCurrent() }
        btnNight.setOnClickListener { cycleNightMode() }
        btnBookmark.setOnClickListener { toggleBookmark() }
        bottomPill.setOnClickListener { showReaderTools() }

        setupInsets()
        applyReaderSettings()

        val incoming = readIncomingUri()
        if (incoming == null) {
            toast("فایل PDF پیدا نشد")
            finish()
            return
        }

        try {
            val prepared = prepareIncomingDocument(incoming.first, incoming.second)
            documentUri = prepared.first
            docTitle = prepared.second
            findViewById<TextView>(R.id.tvTitle).text = prepared.second
            // کلید پیشرفت: همان آدرس فایل رمان که برنامه داده، وگرنه خود URI.
            docKey = intent.getStringExtra(EXTRA_DOC_KEY)?.takeIf { it.isNotBlank() }
                ?: incoming.first.toString()
            savedPage = docKey?.let { LibraryStore.getProgress(this, it)?.page } ?: 0
            showPdf(prepared.first)
        } catch (e: Exception) {
            hideLoading()
            toast("خطا در باز کردن فایل: ${e.message ?: "فایل نامعتبر است"}")
            finish()
            return
        }

        revealAfterMinimumDelay()
    }

    // ---------- پنجره‌ی تمام‌صفحه و حاشیه‌ها ----------

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.readerRoot)) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            statusBarInset = bars.top
            navBarInset = bars.bottom
            applyWindowInsets()
            insets
        }
    }

    private fun applyWindowInsets() {
        toolbar.updatePadding(
            top = if (chromeVisible) statusBarInset else 0,
            bottom = toolbar.paddingBottom,
            left = toolbar.paddingLeft,
            right = toolbar.paddingRight
        )
        val density = resources.displayMetrics.density
        val lp = bottomPill.layoutParams as FrameLayout.LayoutParams
        lp.bottomMargin = navBarInset + (14 * density).toInt()
        lp.marginStart = (14 * density).toInt()
        lp.marginEnd = (14 * density).toInt()
        bottomPill.layoutParams = lp
    }

    private fun setChromeVisible(visible: Boolean) {
        chromeVisible = visible

        toolbar.animate().cancel()
        toolbar.animate()
            .alpha(if (visible) 1f else 0f)
            .translationY(if (visible) 0f else -toolbar.height.toFloat())
            .setDuration(220)
            .start()

        bottomPill.animate().cancel()
        bottomPill.animate()
            .alpha(if (visible) 1f else 0f)
            .translationY(if (visible) 0f else bottomPill.height.toFloat())
            .setDuration(220)
            .withEndAction { bottomPill.isVisible = visible }
            .start()
        if (visible) bottomPill.isVisible = true

        applyWindowInsets()

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ---------- حالت شب ----------

    private fun cycleNightMode() {
        nightLevel = (nightLevel + 1) % 3

        val overlayColor = when (nightLevel) {
            1 -> ContextCompat.getColor(this, R.color.night_overlay_soft)
            2 -> ContextCompat.getColor(this, R.color.night_overlay_strong)
            else -> Color.TRANSPARENT
        }
        dimOverlay.setBackgroundColor(overlayColor)

        val tint = if (nightLevel == 0) {
            ContextCompat.getColor(this, R.color.text_secondary)
        } else {
            ContextCompat.getColor(this, R.color.accent)
        }
        btnNight.setColorFilter(tint)

        val message = when (nightLevel) {
            1 -> getString(R.string.reader_night_soft)
            2 -> getString(R.string.reader_night_strong)
            else -> getString(R.string.reader_night_off)
        }
        toast(message)
    }

    // ---------- نشانگر صفحه و نشانک ----------

    private fun updatePageIndicator() {
        tvPage.text = if (totalPages > 0) {
            "صفحه‌ی ${toPersianDigits(currentPage + 1)} از ${toPersianDigits(totalPages)}"
        } else {
            "صفحه‌ی ${toPersianDigits(currentPage + 1)}"
        }
    }

    private fun updateBookmarkIcon() {
        val key = docKey ?: return
        val marked = LibraryStore.isBookmarked(this, key, currentPage)
        btnBookmark.setImageResource(
            if (marked) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
        )
        btnBookmark.setColorFilter(
            if (marked) {
                ContextCompat.getColor(this, R.color.accent)
            } else {
                ContextCompat.getColor(this, R.color.text_primary)
            }
        )
    }

    private fun toggleBookmark() {
        val key = docKey ?: return
        if (LibraryStore.isBookmarked(this, key, currentPage)) {
            LibraryStore.removeBookmark(this, key, currentPage)
            toast(getString(R.string.reader_bookmark_removed))
        } else {
            LibraryStore.addBookmark(this, key, currentPage)
            toast(getString(R.string.reader_bookmark_added))
        }
        updateBookmarkIcon()
    }

    // ---------- تنظیمات مطالعه: روشنایی و روشن ماندن صفحه ----------

    private fun applyReaderSettings() {
        applyBrightness(LibraryStore.getReaderBrightness(this))
        applyKeepScreenOn(LibraryStore.getKeepScreenOn(this))
        applyZoom(LibraryStore.getReaderZoomPercent(this))
        applyNightInvert(LibraryStore.getReaderNightInvert(this))
    }

    /** بزرگ‌نمایی کل صفحه‌ی PDF، مثل اسلایدر سایت (۷۰ تا ۱۷۰ درصد). */
    private fun applyZoom(percent: Int) {
        val scale = percent.coerceIn(70, 170) / 100f
        pdfContainer.post {
            pdfContainer.pivotX = pdfContainer.width / 2f
            pdfContainer.pivotY = 0f
            pdfContainer.scaleX = scale
            pdfContainer.scaleY = scale
        }
    }

    /** صفحه‌ی مشکی (متن سفید): وارونه کردن رنگ‌های خود سند. */
    private fun applyNightInvert(on: Boolean) {
        if (on) {
            val matrix = ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
            pdfContainer.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        } else {
            pdfContainer.setLayerType(View.LAYER_TYPE_NONE, null)
        }
    }

    private fun applyBrightness(value: Float) {
        val attrs = window.attributes
        attrs.screenBrightness = value
        window.attributes = attrs
    }

    private fun applyKeepScreenOn(on: Boolean) {
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // ---------- برگه‌ی ابزار مطالعه ----------

    private fun showReaderTools() {
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.sheet_reader_tools, null)
        sheet.setContentView(view)

        // رفتن به صفحه
        val tvGotoPage = view.findViewById<TextView>(R.id.tvGotoPage)
        val sbGotoPage = view.findViewById<SeekBar>(R.id.sbGotoPage)
        val btnGotoPage = view.findViewById<Button>(R.id.btnGotoPage)
        val maxPage = (totalPages - 1).coerceAtLeast(0)
        sbGotoPage.max = maxPage
        sbGotoPage.progress = currentPage.coerceIn(0, maxPage)
        val updateGotoLabel = {
            val target = sbGotoPage.progress
            tvGotoPage.text = if (totalPages > 0) {
                "صفحه‌ی ${toPersianDigits(target + 1)} از ${toPersianDigits(totalPages)}"
            } else {
                "صفحه‌ی ${toPersianDigits(target + 1)}"
            }
        }
        updateGotoLabel()
        sbGotoPage.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                updateGotoLabel()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        btnGotoPage.setOnClickListener {
            viewer?.goToPage(sbGotoPage.progress)
            sheet.dismiss()
        }

        // روشنایی
        val sbBrightness = view.findViewById<SeekBar>(R.id.sbBrightness)
        val savedBrightness = LibraryStore.getReaderBrightness(this)
        sbBrightness.progress = if (savedBrightness < 0f) 50 else (savedBrightness * 100).toInt()
        sbBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val value = (progress.coerceAtLeast(5) / 100f)
                applyBrightness(value)
                LibraryStore.setReaderBrightness(this@PdfViewerActivity, value)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })
        view.findViewById<TextView>(R.id.btnBrightnessSystem).setOnClickListener {
            applyBrightness(-1f)
            LibraryStore.setReaderBrightness(this, -1f)
            sbBrightness.progress = 50
            toast(getString(R.string.reader_brightness_system))
        }

        // روشن ماندن صفحه
        val swKeepScreenOn = view.findViewById<Switch>(R.id.swKeepScreenOn)
        swKeepScreenOn.isChecked = LibraryStore.getKeepScreenOn(this)
        swKeepScreenOn.setOnCheckedChangeListener { _, checked ->
            applyKeepScreenOn(checked)
            LibraryStore.setKeepScreenOn(this, checked)
        }

        // بزرگ‌نمایی صفحه
        val tvZoom = view.findViewById<TextView>(R.id.tvZoom)
        val sbZoom = view.findViewById<SeekBar>(R.id.sbZoom)
        sbZoom.progress = LibraryStore.getReaderZoomPercent(this) - 70
        tvZoom.text = "${toPersianDigits(sbZoom.progress + 70)}٪"
        sbZoom.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val percent = progress + 70
                tvZoom.text = "${toPersianDigits(percent)}٪"
                if (!fromUser) return
                applyZoom(percent)
                LibraryStore.setReaderZoomPercent(this@PdfViewerActivity, percent)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        })

        // صفحه‌ی مشکی (متن سفید)
        val swNightInvert = view.findViewById<Switch>(R.id.swNightInvert)
        swNightInvert.isChecked = LibraryStore.getReaderNightInvert(this)
        swNightInvert.setOnCheckedChangeListener { _, checked ->
            applyNightInvert(checked)
            LibraryStore.setReaderNightInvert(this, checked)
        }

        // نشانک‌ها
        val bookmarksContainer = view.findViewById<LinearLayout>(R.id.bookmarksContainer)
        val tvNoBookmarks = view.findViewById<TextView>(R.id.tvNoBookmarks)
        fun rebuildBookmarks() {
            bookmarksContainer.removeAllViews()
            val key = docKey
            val bookmarks = key?.let { LibraryStore.getBookmarks(this, it) } ?: emptyList()
            tvNoBookmarks.isVisible = bookmarks.isEmpty()
            for (bookmark in bookmarks) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 10, 0, 10)
                }
                val label = TextView(this).apply {
                    text = "صفحه‌ی ${toPersianDigits(bookmark.page + 1)}"
                    setTextColor(ContextCompat.getColor(this@PdfViewerActivity, R.color.text_primary))
                    textSize = 14f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val delete = ImageButton(this).apply {
                    setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                    setColorFilter(ContextCompat.getColor(this@PdfViewerActivity, R.color.text_secondary))
                    setBackgroundResource(android.R.drawable.list_selector_background)
                    contentDescription = getString(R.string.reader_bookmark_remove)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                row.addView(label)
                row.addView(delete)
                row.setOnClickListener {
                    viewer?.goToPage(bookmark.page)
                    sheet.dismiss()
                }
                delete.setOnClickListener {
                    key?.let { LibraryStore.removeBookmark(this, it, bookmark.page) }
                    updateBookmarkIcon()
                    rebuildBookmarks()
                }
                bookmarksContainer.addView(row)
            }
        }
        rebuildBookmarks()

        sheet.show()
    }

    // ---------- آماده‌سازی و نمایش ----------

    private fun revealAfterMinimumDelay() {
        // پرده‌ی آماده‌سازی حداقل برای چند لحظه دیده شود تا باز شدن کتاب نپراند.
        pdfContainer.postDelayed({ hideLoading() }, MIN_LOADING_MS)
    }

    private fun hideLoading() {
        if (loadingOverlay.visibility != View.VISIBLE) return
        loadingOverlay.animate()
            .alpha(0f)
            .setDuration(260)
            .withEndAction { loadingOverlay.visibility = View.GONE }
            .start()
    }

    /** Returns URI + display name from either our own extras or ACTION_VIEW. */
    private fun readIncomingUri(): Pair<Uri, String?>? {
        val explicitUri: Uri? = if (android.os.Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(EXTRA_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_URI)
        }

        if (explicitUri != null) {
            return explicitUri to intent.getStringExtra(EXTRA_TITLE)
        }

        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return null
            return uri to queryDisplayName(uri)
        }

        return null
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(
                uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * For .bin (or a non-PDF MIME type), copy the incoming content to cache,
     * verify the PDF magic header, and expose it through our FileProvider.
     * This is important because a .bin PDF is not actually converted; only
     * its filename/container representation is normalized to .pdf.
     */
    private fun prepareIncomingDocument(uri: Uri, suppliedName: String?): Pair<Uri, String> {
        val name = suppliedName ?: queryDisplayName(uri) ?: "document.pdf"
        val mime = contentResolver.getType(uri)?.lowercase().orEmpty()
        val looksLikeBin = name.lowercase().endsWith(".bin") ||
            (mime.isNotEmpty() && mime != "application/pdf")

        if (!looksLikeBin) {
            return uri to name
        }

        val pdfName = name.substringBeforeLast('.', name) + ".pdf"
        val dest = File(cacheDir, "opened_${System.currentTimeMillis()}_$pdfName")
        contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "امکان خواندن فایل وجود ندارد" }
            dest.outputStream().use { output -> input.copyTo(output) }
        }

        require(PdfFileUtils.isPdfContent(dest)) {
            dest.delete()
            "فایل BIN محتوای PDF ندارد"
        }

        temporaryPdf = dest
        val providerUri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            dest
        )
        return providerUri to pdfName
    }

    private fun showPdf(uri: Uri) {
        val fragment = ResumePdfViewerFragment()
        viewer = fragment
        // وقتی سند لود شد، اگر دفعه‌ی قبل تا صفحه‌ای خوانده بودی،
        // از همان صفحه ادامه می‌دهیم.
        fragment.onDocumentLoaded = { total ->
            documentLoaded = true
            totalPages = total
            currentPage = fragment.currentPage()
            updatePageIndicator()
            updateBookmarkIcon()
            if (savedPage > 0) {
                val target = savedPage.coerceAtMost((totalPages - 1).coerceAtLeast(0))
                pdfContainer.post {
                    fragment.goToPage(target)
                }
                val pageLabel = if (totalPages > 0) {
                    "ادامه از صفحه‌ی ${toPersianDigits(target + 1)} از ${toPersianDigits(totalPages)}"
                } else {
                    "ادامه از صفحه‌ی ${toPersianDigits(target + 1)}"
                }
                toast(pageLabel)
            } else {
                toast(getString(R.string.reader_hint))
            }
        }
        // با اسکرول، نشانگر صفحه و نشانکِ صفحه‌ی فعلی تازه می‌شود.
        fragment.onPageChanged = { page ->
            currentPage = page
            updatePageIndicator()
            updateBookmarkIcon()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.pdfContainer, fragment, "pdf_viewer")
            .commitNow()
        fragment.documentUri = uri
    }

    private fun shareCurrent() {
        val uri = documentUri
        if (uri == null) {
            toast("فایل هنوز آماده نیست")
            return
        }
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "اشتراک‌گذاری PDF"))
        } catch (e: Exception) {
            toast("اشتراک‌گذاری ممکن نشد: ${e.message}")
        }
    }

    // هر بار که از کتاب بیرون می‌روی (حتی با دکمه‌ی برگشت)، صفحه‌ای که
    // روی آن بودی ذخیره می‌شود تا دفعه‌ی بعد از همان‌جا ادامه بدهی.
    override fun onPause() {
        super.onPause()
        saveReadingProgress()
    }

    private fun saveReadingProgress() {
        // اگر سند هنوز لود نشده، چیزی ذخیره یا پاک نمی‌کنیم تا پیشرفت
        // قبلی (اگر بود) از بین نرود.
        if (!documentLoaded) return
        val key = docKey ?: return
        val page = viewer?.currentPage() ?: 0
        if (page > 0) {
            LibraryStore.saveProgress(
                this,
                key,
                page,
                viewer?.totalPages() ?: 0,
                docTitle
            )
        } else {
            // برگشتی به اول کتاب؛ دیگر «ادامه»ای نیست.
            LibraryStore.clearProgress(this, key)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Cache files are temporary; Android can also clean cache automatically.
        temporaryPdf?.let { if (it.exists()) it.delete() }
    }

    private fun toPersianDigits(value: Int): String {
        val persianDigits = "۰۱۲۳۴۵۶۷۸۹"
        return value.toString().map { ch ->
            if (ch in '0'..'9') persianDigits[ch - '0'] else ch
        }.joinToString("")
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
