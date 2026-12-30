package id.pengingat.kegiatan

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat

/** Memutar lagu dan getar saat alarm berbunyi, walaupun aplikasi sedang ditutup. */
class AlarmService : Service() {

    companion object {
        const val ACTION_RING = "id.pengingat.kegiatan.RING"
        const val ACTION_STOPPED = "id.pengingat.kegiatan.STOPPED"
        const val SNOOZE_MINUTES = 5
        const val EXTRA_POMO = "pomo"
        private const val POMO_RING_MS = 6000L
        private const val MAX_RING_MS = 10 * 60 * 1000L

        @Volatile
        var instance: AlarmService? = null
            private set

        @Volatile
        var ringing = false
            private set

        @Volatile
        var currentTitle: String = ""
            private set

        @Volatile
        var currentId: Long = -1L
            private set

        /** true bila yang berbunyi adalah akhir sesi Pomodoro (bunyi singkat). */
        @Volatile
        var pomoMode = false
            private set
    }

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { stopRinging() }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_RING) {
            handleRing(intent)
        } else if (!ringing) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun handleRing(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_POMO, false)) {
            handlePomo()
            return
        }
        pomoMode = false
        val id = intent.getLongExtra(K.EXTRA_ID, -1L)
        val isSnooze = intent.getBooleanExtra(K.EXTRA_SNOOZE, false)
        val r = ReminderStore.get(this, id)
        val title = (r?.title ?: intent.getStringExtra(K.EXTRA_TITLE) ?: "").ifBlank { "Pengingat kegiatan" }

        currentId = id
        currentTitle = title
        ringing = true

        // Android mewajibkan notifikasi ini tampil dalam beberapa detik setelah layanan dimulai.
        Notifs.ensureChannels(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        ServiceCompat.startForeground(this, Notifs.NOTIF_ID, Notifs.ringing(this, title), type)

        val valid = isSnooze || (r != null && r.active)
        if (!valid) {
            stopRinging()
            return
        }
        if (!isSnooze && r != null) advance(r)

        acquireWakeLock()
        startSound()
        startVibration()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, MAX_RING_MS)
        openAlarmScreen()
    }

    /** Akhir satu tahap Pomodoro: bunyi singkat lalu tampilkan layar "sesi selesai". */
    private fun handlePomo() {
        val before = Pomodoro.state(this)
        val valid = before.running && before.endAt <= System.currentTimeMillis() + 3000L
        if (valid) Pomodoro.onFinished(this)
        val st = Pomodoro.state(this)
        val (title, text) = Pomodoro.doneTexts(this, st)

        pomoMode = true
        ringing = true
        currentId = -1L
        currentTitle = title

        Notifs.ensureChannels(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        ServiceCompat.startForeground(this, Notifs.NOTIF_ID, Notifs.pomoDone(this, title, text), type)

        if (!valid) {
            stopRinging()
            return
        }
        acquireWakeLock()
        startSound()
        startVibration()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, POMO_RING_MS)
        try {
            startActivity(
                Intent(this, FokusSelesaiActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        } catch (_: Exception) {
        }
    }

    /** Jadwal sekali ditandai selesai; jadwal berulang dipindah ke hari/minggu berikutnya. */
    private fun advance(r: Reminder) {
        val now = System.currentTimeMillis()
        if (r.repeat == Repeat.NONE) {
            r.done = true
            r.missed = false
        } else {
            r.timeMillis = TimeUtil.nextOccurrence(r, now + 1000L)
        }
        ReminderStore.upsert(this, r)
        Scheduler.schedule(this, r)
    }

    private fun openAlarmScreen() {
        try {
            startActivity(
                Intent(this, AlarmActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        } catch (_: Exception) {
            // Jika Android menolak, layar alarm tetap bisa dibuka dari notifikasi.
        }
    }

    private fun startSound() {
        releasePlayer()
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
            try {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                audio.setStreamVolume(AudioManager.STREAM_ALARM, (max * 2) / 3, 0)
            } catch (_: Exception) {
            }
        }
        val candidates = listOfNotNull(
            SongPrefs.uri(this),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        )
        for (uri in candidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.prepare()
                mp.start()
                player = mp
                return
            } catch (_: Exception) {
                mp.release()
            }
        }
        Notifs.backup(this, currentTitle)
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!v.hasVibrator()) return
        vibrator = v
        val effect = if (pomoMode) {
            VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500), -1)
        } else {
            VibrationEffect.createWaveform(longArrayOf(0, 800, 700), 0)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pengingat:alarm").apply {
            setReferenceCounted(false)
            acquire(MAX_RING_MS + 5000L)
        }
    }

    private fun releasePlayer() {
        player?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: Exception) {
            }
            it.release()
        }
        player = null
    }

    /** Menghentikan lagu dan getar. */
    fun stopRinging() {
        handler.removeCallbacks(timeout)
        releasePlayer()
        vibrator?.cancel()
        vibrator = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        ringing = false
        sendBroadcast(Intent(ACTION_STOPPED).setPackage(packageName))
        // Untuk Pomodoro, pemberitahuan "sesi selesai" dibiarkan tampil sampai Anda menanggapinya.
        val keep = pomoMode && Pomodoro.state(this).awaiting.isNotEmpty()
        ServiceCompat.stopForeground(
            this,
            if (keep) ServiceCompat.STOP_FOREGROUND_DETACH else ServiceCompat.STOP_FOREGROUND_REMOVE
        )
        pomoMode = false
        stopSelf()
    }

    /** Menunda: alarm akan berbunyi lagi beberapa menit kemudian. */
    fun snooze() {
        val at = System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L
        Scheduler.snooze(this, currentId, currentTitle, at)
        stopRinging()
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        releasePlayer()
        vibrator?.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        ringing = false
        pomoMode = false
        instance = null
        super.onDestroy()
    }
}
