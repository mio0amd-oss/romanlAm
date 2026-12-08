package ir.romanism.reader.pdf

import androidx.pdf.ExperimentalPdfApi
import androidx.pdf.PdfDocument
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
 */
@OptIn(ExperimentalPdfApi::class)
class ResumePdfViewerFragment : PdfViewerFragment() {

    /** وقتی سند کامل لود شد (و تعداد صفحات معلوم شد) صدا زده می‌شود. */
    var onDocumentLoaded: ((totalPages: Int) -> Unit)? = null

    private var resumePdfView: PdfView? = null
    private var totalPages = 0

    override fun onPdfViewCreated(view: PdfView) {
        super.onPdfViewCreated(view)
        resumePdfView = view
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
