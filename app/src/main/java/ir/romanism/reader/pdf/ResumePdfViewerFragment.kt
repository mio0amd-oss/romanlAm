package ir.romanism.reader.pdf

import android.graphics.RectF
import android.util.SparseArray
import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
import androidx.pdf.content.ExternalLink
import androidx.pdf.view.PdfView
import androidx.pdf.viewer.fragment.PdfViewerFragment

/**
 * نسخه‌ای از PdfViewerFragment که صفحه‌ی فعلی را می‌دهد و به صفحه‌ای
 * مشخص می‌رود؛ برای «ادامه‌ی خواندن از همان‌جا که ماندی».
 *
 * API عمومی فرگمنت صفحه را ندارد، ولی onPdfViewCreated خود PdfView را
 * می‌دهد و PdfView هم firstVisiblePage و scrollToPage دارد؛ و
 * onLoadDocumentSuccess هم تعداد کل صفحات را از PdfDocument می‌دهد.
 * onPdfViewCreated از API آزمایشی کتابخانه است، پس کلاس opt-in می‌شود.
 *
 * لینک‌های خارجی داخل PDF هرگز باز نمی‌شوند: onLinkClicked همیشه
 * true برمی‌گرداند تا کتابخانه باز کردن پیش‌فرض لینک را انجام ندهد.
 * لینک‌های داخلیِ خود PDF (پرش به صفحه‌ی دیگر) دست نمی‌خورند.
 *
 * نکته: تشخیص «ضربه برای پنهان کردن منو» را نمی‌شود روی خود PdfView
 * گذاشت، چون فرگمنتِ کتابخانه هم یک OnTouchListener روی آن می‌گذارد و
 * جایگزین کردنش ژست‌های خودش را خراب می‌کند؛ پس آن کار در
 * PdfViewerActivity با dispatchTouchEvent انجام می‌شود.
 */
@OptIn(ExperimentalPdfApi::class)
class ResumePdfViewerFragment : PdfViewerFragment() {

    /** وقتی سند کامل لود شد (و تعداد صفحات معلوم شد) صدا زده می‌شود. */
    var onDocumentLoaded: ((totalPages: Int) -> Unit)? = null

    /** وقتی صفحه‌ی دیده‌شده عوض شد؛ شماره‌ی صفحه از ۰. */
    var onPageChanged: ((page: Int) -> Unit)? = null

    private var resumePdfView: PdfView? = null
    private var totalPages = 0
    private var lastReportedPage = -1

    override fun onPdfViewCreated(view: PdfView) {
        super.onPdfViewCreated(view)
        resumePdfView = view
        // OnViewportChangedListener یک اینترفیس کاتلینی است، پس تبدیل
        // SAM لامبدا روی آن کار نمی‌کند؛ باید صریح object ساخت.
        view.addOnViewportChangedListener(object : PdfView.OnViewportChangedListener {
            override fun onViewportChanged(
                firstVisiblePage: Int,
                visiblePagesCount: Int,
                visiblePages: SparseArray<RectF>,
                zoom: Float
            ) {
                val page = try {
                    view.firstVisiblePage
                } catch (_: Exception) {
                    return
                }
                if (page != lastReportedPage) {
                    lastReportedPage = page
                    onPageChanged?.invoke(page)
                }
            }
        })
    }

    override fun onLoadDocumentSuccess(document: PdfDocument) {
        super.onLoadDocumentSuccess(document)
        totalPages = try {
            document.pageCount
        } catch (_: Exception) {
            0
        }
        onDocumentLoaded?.invoke(totalPages)
    }

    /**
     * لینک خارجی (تلگرام، سایت، …) هرگز باز نمی‌شود. true یعنی «خودم
     * رسیدگی کردم» و کتابخانه باز کردن پیش‌فرض را انجام نمی‌دهد.
     */
    override fun onLinkClicked(externalLink: ExternalLink): Boolean {
        return true
    }

    /** شماره‌ی صفحه‌ی اولِ دیده‌شده، از ۰. */
    fun currentPage(): Int = try {
        resumePdfView?.firstVisiblePage ?: 0
    } catch (_: Exception) {
        0
    }

    fun totalPages(): Int = totalPages

    fun goToPage(page: Int) {
        try {
            resumePdfView?.scrollToPage(page.coerceAtLeast(0))
        } catch (_: Exception) {
        }
    }

    override fun onDestroyView() {
        resumePdfView = null
        super.onDestroyView()
    }
}
