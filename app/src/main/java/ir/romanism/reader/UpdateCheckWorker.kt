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
import java.util.concurrent.TimeUnit

/**
 * بررسی دوره‌ای نسخه‌ی تازه (هر ۲۴ ساعت، فقط با اینترنت): اگر ریلیز
 * تازه‌تری از نسخه‌ی نصب‌شده باشد، نوتیفیکیشن «اپدیت جدید رسید» می‌فرستد.
 * با زدن نوتیف، برنامه باز می‌شود و صفحه‌ی آپدیت بالا می‌آید.
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            // اگر سرور در دسترس نبود، بی‌صدا رد نمی‌کنیم؛ دوباره تلاش
            // می‌شود تا خبر آپدیت گم نشود.
            val latest = PostsRepository.fetchLatestRelease() ?: return Result.retry()
            val installed = installedVersionCode(applicationContext)
            if (latest.versionCode > installed) {
                postUpdateNotification(applicationContext, latest.versionName)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun postUpdateNotification(context: Context, versionName: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_UPDATE, true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, UPDATE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("اپدیت جدید رمانیسم رسید")
            .setContentText("نسخه‌ی $versionName اومده؛ بزن دانلودش کن")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, notification)
        } catch (_: Exception) {
            // بدون اجازه‌ی نوتیفیکیشن، بی‌صدا رد می‌شود.
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "romanism-update-check"
        const val UNIQUE_SOON_WORK_NAME = "romanism-update-check-soon"
        const val UPDATE_NOTIFICATION_ID = 1001

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        /**
         * بررسی یک‌باره‌ی زودهنگام (۱ دقیقه بعد از باز شدن برنامه): کار
         * دوره‌ای ۲۴ ساعته اولین اجراش را زود انجام نمی‌دهد و خبر آپدیت
        * دیر می‌رسید. هر بار که برنامه باز می‌شود دوباره زمان‌بندی
        * می‌شود (REPLACE)، پس حدود ۱ دقیقه بعد از آخرین باز شدن برنامه
        * (حتی اگر بسته شده باشد) اجرا می‌شود و اگر نسخه‌ی تازه‌ای باشد
        * نوتیفیکیشن می‌فرستد. اگر نسخه‌ی تازه‌ای نباشد، هیچی نمی‌فرستد.
        */
        fun enqueueSoon(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
                .setInitialDelay(1, TimeUnit.MINUTES)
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
