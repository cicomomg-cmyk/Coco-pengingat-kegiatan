package id.pengingat.kegiatan

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

/** Daftar izin yang dibutuhkan agar alarm selalu berbunyi, beserta cara membukanya. */
object Perms {
    const val REQ_NOTIF = 8
    private const val FLAG_NOTIF_ASKED = "notif_asked"

    class Item(
        val name: String,
        val desc: String,
        val ok: (Context) -> Boolean,
        val fix: (Activity) -> Unit
    )

    val items: List<Item> = listOf(
        Item("Notifikasi", "Menampilkan pemberitahuan alarm", { c -> notifOk(c) }, { a -> notifFix(a) }),
        Item("Alarm & pengingat", "Alarm berbunyi tepat waktu", { c -> Scheduler.canExact(c) }, { a -> exactFix(a) }),
        Item("Tampil di layar kunci", "Layar alarm muncul saat HP terkunci", { c -> fullScreenOk(c) }, { a -> fullScreenFix(a) }),
        Item("Baterai tanpa batasan", "Alarm tidak dihentikan penghemat baterai", { c -> batteryOk(c) }, { a -> batteryFix(a) })
    )

    fun allOk(ctx: Context): Boolean = items.all { it.ok(ctx) }

    private fun notifOk(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()

    /** Meminta izin notifikasi sekali saja (Android 13 ke atas). */
    fun askNotificationOnce(a: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        if (SongPrefs.flag(a, FLAG_NOTIF_ASKED)) return
        SongPrefs.setFlag(a, FLAG_NOTIF_ASKED)
        a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
    }

    private fun notifFix(a: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !SongPrefs.flag(a, FLAG_NOTIF_ASKED)) {
            askNotificationOnce(a)
            return
        }
        open(a, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, a.packageName))
    }

    private fun exactFix(a: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            open(a, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(a)))
        }
    }

    private fun fullScreenOk(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        return c.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }

    private fun fullScreenFix(a: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            open(a, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg(a)))
        }
    }

    private fun batteryOk(c: Context): Boolean {
        val pm = c.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(c.packageName)
    }

    private fun batteryFix(a: Activity) {
        try {
            a.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg(a)))
        } catch (_: Exception) {
            open(a, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun pkg(c: Context): Uri = Uri.parse("package:" + c.packageName)

    /** Membuka halaman setelan; jika tidak ada, buka halaman info aplikasi. */
    private fun open(a: Activity, intent: Intent) {
        try {
            a.startActivity(intent)
        } catch (_: Exception) {
            try {
                a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(a)))
            } catch (_: Exception) {
            }
        }
    }
}
