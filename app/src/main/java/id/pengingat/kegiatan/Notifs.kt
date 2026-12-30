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
    const val CH_FOCUS = "fokus_berjalan"
    const val NOTIF_ID = 4201
    private const val BACKUP_ID = 4202
    private const val FOCUS_ID = 4301

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        // Lagu diputar sendiri oleh aplikasi, jadi saluran ini dibuat tanpa suara.
        val alarm = NotificationChannel(CH_ALARM, "Alarm berbunyi", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Tampil saat alarm kegiatan atau sesi fokus selesai"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }
        val backup = NotificationChannel(CH_BACKUP, "Pengingat cadangan", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Dipakai jika lagu alarm gagal diputar"
        }
        val focus = NotificationChannel(CH_FOCUS, "Hitung mundur fokus", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Menampilkan sisa waktu Pomodoro"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        nm.createNotificationChannel(alarm)
        nm.createNotificationChannel(backup)
        nm.createNotificationChannel(focus)
    }

    private fun activityIntent(ctx: Context, cls: Class<*>, code: Int): PendingIntent = PendingIntent.getActivity(
        ctx, code,
        Intent(ctx, cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun actionIntent(ctx: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, code,
            Intent(ctx, ActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Notifikasi saat alarm jadwal berbunyi. */
    fun ringing(ctx: Context, title: String): Notification {
        val full = activityIntent(ctx, AlarmActivity::class.java, 10)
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

    /** Notifikasi saat satu tahap Pomodoro selesai. */
    fun pomoDone(ctx: Context, title: String, text: String): Notification {
        val full = activityIntent(ctx, FokusSelesaiActivity::class.java, 14)
        return NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(0xFF1F4D3A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .build()
    }

    /** Notifikasi hitung mundur selama Pomodoro berjalan atau dijeda. */
    fun pomoRunning(ctx: Context, st: PomoState) {
        ensureChannels(ctx)
        if (!st.active) {
            cancelPomoRunning(ctx)
            return
        }
        val open = activityIntent(ctx, FokusActivity::class.java, 15)
        val subject = if (st.subject.isNotBlank()) " · ${st.subject}" else ""
        val b = NotificationCompat.Builder(ctx, CH_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(0xFF1F4D3A.toInt())
            .setContentTitle(Pomodoro.phaseName(st.phase) + subject)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(open)
        if (st.running) {
            b.setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(st.endAt)
                .setContentText("Selesai pukul " + TimeUtil.time(st.endAt))
        } else {
            val sec = st.remainingMs / 1000L
            b.setContentText(String.format("Dijeda · sisa %d:%02d", sec / 60, sec % 60))
        }
        try {
            NotificationManagerCompat.from(ctx).notify(FOCUS_ID, b.build())
        } catch (_: SecurityException) {
        }
    }

    fun cancelPomoRunning(ctx: Context) {
        NotificationManagerCompat.from(ctx).cancel(FOCUS_ID)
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
