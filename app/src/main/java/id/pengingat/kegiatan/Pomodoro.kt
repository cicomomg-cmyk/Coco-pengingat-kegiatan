package id.pengingat.kegiatan

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Tahap Pomodoro. */
object Phase {
    const val IDLE = "idle"
    const val FOCUS = "focus"
    const val SHORT = "short"
    const val LONG = "long"
}

/** Lama setiap tahap (menit) dan jumlah sesi sebelum istirahat panjang. */
data class PomoSettings(val focus: Int = 25, val short: Int = 5, val long: Int = 15, val rounds: Int = 4)

/** Keadaan Pomodoro yang sedang berjalan. */
data class PomoState(
    val phase: String,
    val running: Boolean,
    val endAt: Long,
    val remainingMs: Long,
    val session: Int,
    val subject: String,
    val awaiting: String,
    val finished: String
) {
    val active: Boolean get() = phase != Phase.IDLE
}

object Pomodoro {
    private fun p(ctx: Context) = ctx.getSharedPreferences("pomodoro", Context.MODE_PRIVATE)

    // ---------- Setelan durasi ----------

    fun settings(ctx: Context): PomoSettings {
        val s = p(ctx)
        return PomoSettings(
            focus = s.getInt("set_focus", 25),
            short = s.getInt("set_short", 5),
            long = s.getInt("set_long", 15),
            rounds = s.getInt("set_rounds", 4)
        )
    }

    fun saveSettings(ctx: Context, v: PomoSettings) {
        p(ctx).edit()
            .putInt("set_focus", v.focus)
            .putInt("set_short", v.short)
            .putInt("set_long", v.long)
            .putInt("set_rounds", v.rounds)
            .apply()
    }

    fun minutesOf(ctx: Context, phase: String): Int {
        val s = settings(ctx)
        return when (phase) {
            Phase.FOCUS -> s.focus
            Phase.SHORT -> s.short
            Phase.LONG -> s.long
            else -> 0
        }
    }

    fun phaseName(phase: String): String = when (phase) {
        Phase.FOCUS -> "Fokus"
        Phase.SHORT -> "Istirahat pendek"
        Phase.LONG -> "Istirahat panjang"
        else -> "Siap"
    }

    // ---------- Keadaan ----------

    fun state(ctx: Context): PomoState {
        val s = p(ctx)
        return PomoState(
            phase = s.getString("phase", Phase.IDLE) ?: Phase.IDLE,
            running = s.getBoolean("running", false),
            endAt = s.getLong("end_at", 0L),
            remainingMs = s.getLong("remaining", 0L),
            session = s.getInt("session", 1),
            subject = s.getString("subject", "") ?: "",
            awaiting = s.getString("awaiting", "") ?: "",
            finished = s.getString("finished", "") ?: ""
        )
    }

    fun remaining(st: PomoState, now: Long = System.currentTimeMillis()): Long =
        if (st.running) (st.endAt - now).coerceAtLeast(0L) else st.remainingMs

    fun setSubject(ctx: Context, subject: String) {
        p(ctx).edit().putString("subject", subject.trim()).apply()
    }

    /** Memulai sesi fokus. Bila sedang tidak ada Pomodoro, hitungan sesi mulai dari 1. */
    fun startFocus(ctx: Context, subject: String? = null) {
        val st = state(ctx)
        val e = p(ctx).edit()
        if (subject != null) e.putString("subject", subject.trim())
        if (!st.active && st.awaiting.isEmpty()) e.putInt("session", 1)
        e.commit()
        startPhase(ctx, Phase.FOCUS)
    }

    fun startPhase(ctx: Context, phase: String) {
        val endAt = System.currentTimeMillis() + minutesOf(ctx, phase) * 60_000L
        p(ctx).edit()
            .putString("phase", phase)
            .putBoolean("running", true)
            .putLong("end_at", endAt)
            .putLong("remaining", 0L)
            .putString("awaiting", "")
            .putString("finished", "")
            .commit()
        clearDoneNotification(ctx)
        schedule(ctx, endAt)
        Notifs.pomoRunning(ctx, state(ctx))
    }

    /** Memulai tahap yang sedang ditunggu (setelah layar "sesi selesai"). */
    fun startAwaiting(ctx: Context) {
        val st = state(ctx)
        val next = st.awaiting.ifEmpty { Phase.FOCUS }
        startPhase(ctx, next)
    }

    /** Melewati istirahat dan langsung fokus lagi. */
    fun skipBreak(ctx: Context) {
        val st = state(ctx)
        val e = p(ctx).edit()
        when (st.awaiting) {
            Phase.SHORT -> e.putInt("session", st.session + 1)
            Phase.LONG -> e.putInt("session", 1)
        }
        e.commit()
        startPhase(ctx, Phase.FOCUS)
    }

    fun pause(ctx: Context) {
        val st = state(ctx)
        if (!st.running) return
        cancelAlarm(ctx)
        p(ctx).edit()
            .putBoolean("running", false)
            .putLong("remaining", remaining(st))
            .commit()
        Notifs.pomoRunning(ctx, state(ctx))
    }

    fun resume(ctx: Context) {
        val st = state(ctx)
        if (st.running || !st.active) return
        val endAt = System.currentTimeMillis() + st.remainingMs.coerceAtLeast(1000L)
        p(ctx).edit()
            .putBoolean("running", true)
            .putLong("end_at", endAt)
            .commit()
        schedule(ctx, endAt)
        Notifs.pomoRunning(ctx, state(ctx))
    }

    /** Menghentikan Pomodoro sepenuhnya. Menit fokus yang sudah berjalan tetap dicatat. */
    fun stop(ctx: Context) {
        val st = state(ctx)
        if (st.phase == Phase.FOCUS) {
            val total = minutesOf(ctx, Phase.FOCUS) * 60_000L
            val doneMin = ((total - remaining(st)) / 60_000L).toInt()
            if (doneMin > 0) Stats.add(ctx, doneMin, false)
        }
        cancelAlarm(ctx)
        p(ctx).edit()
            .putString("phase", Phase.IDLE)
            .putBoolean("running", false)
            .putLong("remaining", 0L)
            .putInt("session", 1)
            .putString("awaiting", "")
            .putString("finished", "")
            .commit()
        Notifs.cancelPomoRunning(ctx)
        clearDoneNotification(ctx)
    }

    /** "Lewati" saat tahap sedang berjalan: tahap dianggap selesai sekarang, tanpa bunyi. */
    fun skipNow(ctx: Context) {
        val st = state(ctx)
        if (!st.active) return
        cancelAlarm(ctx)
        if (st.phase == Phase.FOCUS) {
            val total = minutesOf(ctx, Phase.FOCUS) * 60_000L
            val doneMin = ((total - remaining(st)) / 60_000L).toInt()
            if (doneMin > 0) Stats.add(ctx, doneMin, false)
        }
        finishPhase(ctx, st, recordFull = false)
    }

    /** Dipanggil saat waktu tahap habis. Mengembalikan tahap yang baru selesai. */
    fun onFinished(ctx: Context): String {
        val st = state(ctx)
        if (!st.active) return Phase.IDLE
        finishPhase(ctx, st, recordFull = true)
        return st.phase
    }

    private fun finishPhase(ctx: Context, st: PomoState, recordFull: Boolean) {
        val set = settings(ctx)
        var session = st.session
        val awaiting: String
        when (st.phase) {
            Phase.FOCUS -> {
                if (recordFull) Stats.add(ctx, set.focus, true)
                awaiting = if (st.session >= set.rounds) Phase.LONG else Phase.SHORT
            }
            Phase.SHORT -> {
                session = st.session + 1
                awaiting = Phase.FOCUS
            }
            else -> {
                session = 1
                awaiting = Phase.FOCUS
            }
        }
        p(ctx).edit()
            .putString("phase", Phase.IDLE)
            .putBoolean("running", false)
            .putLong("remaining", 0L)
            .putInt("session", session)
            .putString("awaiting", awaiting)
            .putString("finished", st.phase)
            .commit()
        Notifs.cancelPomoRunning(ctx)
    }

    /** Judul dan keterangan untuk layar "sesi selesai". */
    fun doneTexts(ctx: Context, st: PomoState): Pair<String, String> {
        val set = settings(ctx)
        return when (st.awaiting) {
            Phase.SHORT -> "Waktunya istirahat ${set.short} menit" to
                "Berdiri, minum air, dan istirahatkan mata. ${set.rounds - st.session} sesi lagi sebelum istirahat panjang."
            Phase.LONG -> "Waktunya istirahat panjang ${set.long} menit" to
                "Kerja bagus, ${set.rounds} sesi fokus sudah selesai. Istirahat yang cukup sebelum lanjut."
            else -> "Waktunya fokus lagi" to "Istirahat selesai. Siap lanjut ${set.focus} menit berikutnya?"
        }
    }

    // ---------- Alarm akhir tahap ----------

    private fun pending(ctx: Context): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).apply {
            action = Scheduler.ACTION_ALARM
            data = Uri.parse("pengingat://pomodoro")
            putExtra(AlarmService.EXTRA_POMO, true)
        }
        return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun schedule(ctx: Context, at: Long) {
        Scheduler.setAt(ctx, at, pending(ctx))
    }

    private fun cancelAlarm(ctx: Context) {
        val pi = pending(ctx)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        am.cancel(pi)
    }

    /** Dipanggil setelah HP menyala ulang. */
    fun reschedule(ctx: Context) {
        val st = state(ctx)
        if (!st.running) return
        val now = System.currentTimeMillis()
        schedule(ctx, if (st.endAt > now) st.endAt else now + 2000L)
        Notifs.pomoRunning(ctx, st)
    }

    /** Menghapus pemberitahuan "sesi selesai" (dan bunyinya bila masih berbunyi). */
    private fun clearDoneNotification(ctx: Context) {
        if (AlarmService.ringing && !AlarmService.pomoMode) return // alarm jadwal sedang berbunyi: jangan diganggu
        if (AlarmService.pomoMode) AlarmService.instance?.stopRinging()
        NotificationManagerCompat.from(ctx).cancel(Notifs.NOTIF_ID)
    }
}

/** Catatan menit fokus per hari. */
object Stats {
    private fun p(ctx: Context) = ctx.getSharedPreferences("statistik", Context.MODE_PRIVATE)
    private fun key(ms: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))

    fun add(ctx: Context, minutes: Int, fullSession: Boolean) {
        val k = key(System.currentTimeMillis())
        val s = p(ctx)
        val e = s.edit().putInt("m_$k", s.getInt("m_$k", 0) + minutes)
        if (fullSession) e.putInt("s_$k", s.getInt("s_$k", 0) + 1)
        e.apply()
    }

    private fun dayMs(offset: Int): Long = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }.timeInMillis

    fun minutes(ctx: Context, daysAgo: Int = 0): Int = p(ctx).getInt("m_" + key(dayMs(daysAgo)), 0)
    fun sessions(ctx: Context, daysAgo: Int = 0): Int = p(ctx).getInt("s_" + key(dayMs(daysAgo)), 0)

    /** 7 hari terakhir, dari yang paling lama sampai hari ini. */
    fun lastWeek(ctx: Context): List<Pair<String, Int>> {
        val fmt = SimpleDateFormat("EEE", Locale("id", "ID"))
        return (6 downTo 0).map { d -> fmt.format(Date(dayMs(d))) to minutes(ctx, d) }
    }

    /** Jumlah hari berturut-turut ada kegiatan fokus (hari ini boleh belum). */
    fun streak(ctx: Context): Int {
        var start = 0
        if (minutes(ctx, 0) == 0) start = 1
        var count = 0
        var d = start
        while (d < 400 && minutes(ctx, d) > 0) {
            count++
            d++
        }
        return count
    }

    fun formatMinutes(m: Int): String = if (m >= 60) "${m / 60} j ${m % 60} m" else "$m m"
}
