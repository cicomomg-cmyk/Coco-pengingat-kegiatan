package id.pengingat.kegiatan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notifs {
    const val CH_ALARM = "alarm_berbunyi"
    const val CH_BACKUP = "pengingat_cadangan"
    const val NOTIF_ID = 4201
    private const val BACKUP_ID = 4202

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        // Lagu diputar sendiri oleh aplikasi, jadi saluran ini dibuat tanpa suara.
        val alarm = NotificationChannel(CH_ALARM, "Alarm berbunyi", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Tampil saat alarm kegiatan berbunyi"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val backup = NotificationChannel(CH_BACKUP, "Pengingat cadangan", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Dipakai jika lagu alarm gagal diputar"
        }
        nm.createNotificationChannel(alarm)
        nm.createNotificationChannel(backup)
    }

    fun alarmScreenIntent(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 10,
        Intent(ctx, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun actionIntent(ctx: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code,
            Intent(ctx, ActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun ringing(ctx: Context, title: String): Notification {
        val full = alarmScreenIntent(ctx)
        return NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(0xFF1F4D3A.toInt())
            .setContentTitle(title)
            .setContentText("Waktunya! Ketuk untuk membuka layar alarm.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .addAction(0, "Tunda ${AlarmService.SNOOZE_MINUTES} menit", actionIntent(ctx, ActionReceiver.SNOOZE, 12))
            .addAction(0, "Matikan", actionIntent(ctx, ActionReceiver.STOP, 11))
            .build()
    }

    /** Notifikasi biasa (dengan nada notifikasi HP) bila layanan alarm tidak bisa dijalankan. */
    fun backup(ctx: Context, title: String) {
        ensureChannels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 13, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CH_BACKUP)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText("Waktunya kegiatan ini.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(BACKUP_ID, n)
        } catch (_: SecurityException) {
        }
    }
}
