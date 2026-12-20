package do_.eki.yo.kisscrfinder.notification

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import do_.eki.yo.kisscrfinder.MainActivity
import do_.eki.yo.kisscrfinder.R
import do_.eki.yo.kisscrfinder.detection.Compound
import do_.eki.yo.kisscrfinder.detection.RadicalTable

class DetectionNotifier(
    private val context: Context,
) {
    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannel() {
        val channel =
            NotificationChannelCompat
                .Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(context.getString(R.string.notification_channel_name))
                .build()
        manager.createNotificationChannel(channel)
        val serviceChannel =
            NotificationChannelCompat
                .Builder(SERVICE_CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.notification_service_channel_name))
                .build()
        manager.createNotificationChannel(serviceChannel)
    }

    /**
     * Reminds the user to turn the service back on. Some apps refuse to start while an
     * accessibility service is enabled, so users switch it off temporarily and may forget.
     */
    fun notifyServiceDisabled() {
        val contentIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val text = context.getString(R.string.notification_service_disabled)
        val notification =
            NotificationCompat
                .Builder(context, SERVICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent)
                // Stays until the service is enabled again (see cancelServiceDisabled).
                .setOngoing(true)
                .build()
        post(SERVICE_DISABLED_NOTIFICATION_ID, notification)
    }

    fun cancelServiceDisabled() {
        manager.cancel(SERVICE_DISABLED_NOTIFICATION_ID)
    }

    fun notifyDetected(compounds: List<Compound>) {
        val first = compounds.first().text
        if (!canPostNotifications(context)) return

        val contentIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(
                    if (compounds.size == 1) {
                        context.getString(R.string.notification_detected, first)
                    } else {
                        context.getString(R.string.notification_detected_multiple, first, compounds.size)
                    },
                ).setContentText(compounds.joinToString("、") { it.describeShort() })
                .setStyle(
                    NotificationCompat.InboxStyle().also { style ->
                        compounds.take(MAX_LINES).forEach { style.addLine(it.describe()) }
                    },
                ).setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build()
        post(NOTIFICATION_ID, notification)
    }

    private fun post(
        id: Int,
        notification: Notification,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        manager.notify(id, notification)
    }

    private fun Compound.describe(): String =
        context.getString(R.string.notification_line, text, RadicalTable.radicalChar(radical))

    private fun Compound.describeShort(): String =
        context.getString(R.string.notification_short, text, RadicalTable.radicalChar(radical))

    companion object {
        private const val CHANNEL_ID = "detections"
        private const val SERVICE_CHANNEL_ID = "service_status"
        private const val NOTIFICATION_ID = 1
        private const val SERVICE_DISABLED_NOTIFICATION_ID = 2
        private const val MAX_LINES = 10

        fun canPostNotifications(context: Context): Boolean =
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
