package com.ecosoft.app.data.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ecosoft.app.R

/**
 * Status notifications (D8): channel, builder and stable ids. Content is the
 * civic copy produced by the server; this class only renders it.
 */
object ReportNotifications {
    const val CHANNEL_ID = "report_status"
    const val CLICK_ACTION = "OPEN_REPORT"
    const val EXTRA_REPORT_ID = "reportId"

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Estado de reportes",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Avisos cuando tu reporte cambia de estado"
        }
        context.getSystemService(NotificationManager::class.java)
            ?.createNotificationChannel(channel)
    }

    fun canShow(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    /** Stable id per `reportId + status` so re-sends replace instead of stack. */
    fun notificationId(reportId: String?, status: String?): Int =
        ("$reportId/$status").hashCode()

    @android.annotation.SuppressLint("MissingPermission") // guarded by canShow()
    fun show(context: Context, reportId: String?, status: String?, title: String, body: String) {
        if (!canShow(context)) return
        ensureChannel(context)
        val intent = if (reportId.isNullOrBlank()) {
            context.packageManager.getLaunchIntentForPackage(context.packageName)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse("ecosoft://reports/$reportId")).apply {
                setPackage(context.packageName)
            }
        } ?: return
        val pending = PendingIntent.getActivity(
            context,
            notificationId(reportId, status),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId(reportId, status), notification)
        }
    }
}
