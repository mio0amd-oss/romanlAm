package ir.romanism.reader

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.romanism.reader.network.PostsRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * بررسی دوره‌ای رمان‌ها (هر ۶ ساعت، فقط با اینترنت):
 * - اگر رمان تازه‌ای آمده باشد، نوتیفیکیشن «رمان جدید رسید» می‌فرستد.
 * - اگر رمان نیمه‌کاره‌ای هست که ۱۲ ساعت است سراغش نرفتی، روزی یک بار
 *   یادآوری می‌کند.
 *
 * مبنای «تازه» فهرستی است که برنامه آخرین بار دیده؛ برنامه با هر باز شدن
 * آن را به‌روز می‌کند، پس خبر فقط وقتی می‌رسد که رمان آمده و برنامه
 * از آن موقع باز نشده باشد.
 */
class NovelCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val context = applicationContext

            // --- رمان تازه ---
            val fresh = try {
                PostsRepository.fetchPosts(context)
            } catch (_: Exception) {
                return Result.retry()
            }
            val freshUrls = fresh.map { it.fileUrl }.toSet()
            val known = LibraryStore.getKnownPostUrls(context)
            if (known.isNotEmpty()) {
                val newOnes = fresh.filter { it.fileUrl !in known }
                if (newOnes.isNotEmpty()) {
                    postNewNovelsNotification(context, newOnes.size, newOnes.first().fileName)
                }
            }
            LibraryStore.setKnownPostUrls(context, freshUrls)

            // --- یادآوری نیمه‌کاره‌ها (روزی یک بار) ---
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (LibraryStore.getLastUnfinishedReminderDay(context) != today) {
                val twelveHoursAgo = System.currentTimeMillis() - 12 * 60 * 60 * 1000L
                val unfinished = LibraryStore.getAllProgress(context).values
                    .filter { it.page > 0 && it.updatedAt < twelveHoursAgo }
                if (unfinished.isNotEmpty()) {
                    postUnfinishedNotification(context, unfinished.size)
                    LibraryStore.setLastUnfinishedReminderDay(context, today)
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun cleanTitle(fileName: String): String =
        fileName.substringBeforeLast('.', fileName)
            .replace("_", " ")
            .replace("@romanismm", "")
            .trim()
            .ifBlank { "رمان" }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun postNewNovelsNotification(context: Context, count: Int, firstFileName: String) {
        val title = cleanTitle(firstFileName)
        val text = if (count == 1) {
            "«$title» اومده؛ بزن بخونش"
        } else {
            "$count رمان جدید اومده؛ اولی «$title»"
        }
        val notification = NotificationCompat.Builder(context, NOVEL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("رمان جدید رسید")
            .setContentText(text)
            .setContentIntent(openAppPendingIntent(context, 0))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NEW_NOVELS_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
            // بدون اجازه‌ی نوتیفیکیشن، بی‌صدا رد می‌شود.
        }
    }

    private fun postUnfinishedNotification(context: Context, count: Int) {
        val text = if (count == 1) {
            "یه رمان نیمه‌کاره داری که منتظرته"
        } else {
            "$count رمان نیمه‌کاره داری که منتظرتن"
        }
        val notification = NotificationCompat.Builder(context, NOVEL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("رمان‌های نیمه‌کاره‌ات منتظرن")
            .setContentText(text)
            .setContentIntent(openAppPendingIntent(context, 1))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(UNFINISHED_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "romanism-novel-check"
        const val UNIQUE_SOON_WORK_NAME = "romanism-novel-check-soon"
        const val NEW_NOVELS_NOTIFICATION_ID = 1002
        const val UNFINISHED_NOTIFICATION_ID = 1003

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<NovelCheckWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        /** بررسی یک‌باره‌ی زودهنگام (۱۰ دقیقه بعد از باز شدن برنامه). */
        fun enqueueSoon(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<NovelCheckWorker>()
                .setInitialDelay(10, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_SOON_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
