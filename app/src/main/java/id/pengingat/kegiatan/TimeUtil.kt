package id.pengingat.kegiatan

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Format waktu dalam bahasa Indonesia dan hitungan jadwal berulang. */
object TimeUtil {
    private val ID = Locale("id", "ID")

    fun time(ms: Long): String = SimpleDateFormat("HH.mm", ID).format(Date(ms))
    fun dateLong(ms: Long): String = SimpleDateFormat("EEEE, d MMMM yyyy", ID).format(Date(ms))
    fun dateMedium(ms: Long): String = SimpleDateFormat("EEEE, d MMMM", ID).format(Date(ms))
    fun dateShort(ms: Long): String = SimpleDateFormat("EEE, d MMM", ID).format(Date(ms))
    fun dayName(ms: Long): String = SimpleDateFormat("EEEE", ID).format(Date(ms))

    fun isSameDay(a: Long, b: Long): Boolean {
        val ca = Calendar.getInstance().apply { timeInMillis = a }
        val cb = Calendar.getInstance().apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    /** Waktu berikutnya yang masih di masa depan, untuk jadwal harian atau mingguan. */
    fun nextOccurrence(r: Reminder, now: Long): Long {
        if (r.repeat == Repeat.NONE) return r.timeMillis
        val step = if (r.repeat == Repeat.WEEKLY) 7 else 1
        val cal = Calendar.getInstance().apply { timeInMillis = r.timeMillis }
        // Lompat cepat mendekati hari ini, lalu maju satu langkah demi satu langkah.
        val daysBehind = ((now - cal.timeInMillis) / 86_400_000L).toInt()
        if (daysBehind > step) cal.add(Calendar.DAY_OF_YEAR, (daysBehind / step - 1) * step)
        var guard = 0
        while (cal.timeInMillis <= now && guard < 1000) {
            cal.add(Calendar.DAY_OF_YEAR, step)
            guard++
        }
        return cal.timeInMillis
    }

    /** Contoh hasil: "5 jam 40 menit lagi". */
    fun until(target: Long, now: Long): String {
        val mins = ((target - now + 59_999L) / 60_000L).coerceAtLeast(0)
        val days = mins / 1440
        val hours = (mins % 1440) / 60
        val m = mins % 60
        return when {
            days > 0 -> if (hours > 0) "$days hari $hours jam lagi" else "$days hari lagi"
            hours > 0 -> if (m > 0) "$hours jam $m menit lagi" else "$hours jam lagi"
            m > 0 -> "$m menit lagi"
            else -> "kurang dari 1 menit lagi"
        }
    }

    /** Keterangan di bawah nama kegiatan pada daftar. */
    fun whenText(r: Reminder, now: Long): String {
        if (r.done) return if (r.missed) "Terlewat · ${dateShort(r.timeMillis)}" else "Selesai · ${dateShort(r.timeMillis)}"
        val base = when (r.repeat) {
            Repeat.DAILY -> "Setiap hari"
            Repeat.WEEKLY -> "Setiap ${dayName(r.timeMillis)}"
            else -> {
                val day = if (isSameDay(r.timeMillis, now)) "Hari ini" else dateShort(r.timeMillis)
                "$day · Sekali"
            }
        }
        return if (r.enabled) base else "$base · Nonaktif"
    }
}
