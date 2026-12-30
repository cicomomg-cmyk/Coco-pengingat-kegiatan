package id.pengingat.kegiatan

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/** Mendaftarkan alarm ke sistem Android, sama seperti aplikasi Jam bawaan. */
object Scheduler {
    const val ACTION_ALARM = "id.pengingat.kegiatan.ALARM"

    private fun am(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(ctx: Context, id: Long, title: String, snooze: Boolean): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            // Alamat unik per kegiatan, supaya alarm satu kegiatan tidak menimpa yang lain.
            data = Uri.parse("pengingat://alarm/$id/" + if (snooze) "tunda" else "utama")
            putExtra(K.EXTRA_ID, id)
            putExtra(K.EXTRA_TITLE, title)
            putExtra(K.EXTRA_SNOOZE, snooze)
        }
        return PendingIntent.getBroadcast(
            ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am(ctx).canScheduleExactAlarms()

    private fun setAt(ctx: Context, time: Long, pi: PendingIntent) {
        val am = am(ctx)
        try {
            if (canExact(ctx)) {
                val show = PendingIntent.getActivity(
                    ctx, 1, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(time, show), pi)
                return
            }
        } catch (_: SecurityException) {
        }
        // Cadangan jika izin alarm tepat waktu belum diberikan (bisa terlambat beberapa menit).
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
    }

    fun schedule(ctx: Context, r: Reminder) {
        cancelMain(ctx, r.id)
        if (!r.active) return
        setAt(ctx, r.timeMillis, pending(ctx, r.id, r.title, false))
    }

    fun snooze(ctx: Context, id: Long, title: String, at: Long) {
        setAt(ctx, at, pending(ctx, id, title, true))
    }

    private fun cancelMain(ctx: Context, id: Long) {
        val pi = pending(ctx, id, "", false)
        am(ctx).cancel(pi)
        pi.cancel()
    }

    fun cancelAll(ctx: Context, id: Long) {
        cancelMain(ctx, id)
        val pi = pending(ctx, id, "", true)
        am(ctx).cancel(pi)
        pi.cancel()
    }

    /**
     * Merapikan semua jadwal lalu mendaftarkannya ulang.
     * Dipanggil saat aplikasi dibuka, setelah HP menyala ulang, dan saat jam HP berubah.
     */
    fun refreshAll(ctx: Context) {
        val now = System.currentTimeMillis()
        val list = ReminderStore.all(ctx)
        var changed = false
        for (r in list) {
            if (!r.active) continue
            if (r.timeMillis < now - 60_000L) {
                if (r.repeat == Repeat.NONE) {
                    r.done = true
                    r.missed = true
                } else {
                    r.timeMillis = TimeUtil.nextOccurrence(r, now)
                }
                changed = true
            }
        }
        if (changed) ReminderStore.saveAll(ctx, list)
        list.forEach { schedule(ctx, it) }
    }
}
