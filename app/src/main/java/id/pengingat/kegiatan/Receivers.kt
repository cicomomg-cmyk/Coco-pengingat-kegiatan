package id.pengingat.kegiatan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Dipanggil sistem Android tepat saat jam kegiatan tiba. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(K.EXTRA_ID, -1L)
        val title = intent.getStringExtra(K.EXTRA_TITLE) ?: ""
        val svc = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_RING
            putExtra(K.EXTRA_ID, id)
            putExtra(K.EXTRA_TITLE, title)
            putExtra(K.EXTRA_SNOOZE, intent.getBooleanExtra(K.EXTRA_SNOOZE, false))
            putExtra(AlarmService.EXTRA_POMO, intent.getBooleanExtra(AlarmService.EXTRA_POMO, false))
        }
        try {
            ContextCompat.startForegroundService(context, svc)
        } catch (e: Exception) {
            val isPomo = intent.getBooleanExtra(AlarmService.EXTRA_POMO, false)
            if (isPomo) Pomodoro.onFinished(context)
            Notifs.backup(context, if (isPomo) "Sesi Pomodoro selesai" else title.ifBlank { "Pengingat kegiatan" })
        }
    }
}

/** Tombol "Matikan" dan "Tunda" pada notifikasi alarm. */
class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val STOP = "id.pengingat.kegiatan.ACT_STOP"
        const val SNOOZE = "id.pengingat.kegiatan.ACT_SNOOZE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val svc = AlarmService.instance
        if (svc == null) {
            NotificationManagerCompat.from(context).cancel(Notifs.NOTIF_ID)
            return
        }
        when (intent.action) {
            STOP -> svc.stopRinging()
            SNOOZE -> if (AlarmService.pomoMode) svc.stopRinging() else svc.snooze()
        }
    }
}

/** Memasang ulang semua alarm setelah HP menyala ulang, aplikasi diperbarui, atau jam HP diubah. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Scheduler.refreshAll(context)
        Pomodoro.reschedule(context)
    }
}
