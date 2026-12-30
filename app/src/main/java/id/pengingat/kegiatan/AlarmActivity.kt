package id.pengingat.kegiatan

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

/** Layar penuh saat alarm berbunyi, tampil juga di atas layar kunci. */
class AlarmActivity : Activity() {

    private val animators = mutableListOf<ObjectAnimator>()

    private val stoppedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_alarm)

        findViewById<View>(R.id.btnStop).setOnClickListener {
            AlarmService.instance?.stopRinging()
            finish()
        }
        findViewById<android.widget.Button>(R.id.btnFocus).apply {
            text = "Matikan & mulai fokus ${Pomodoro.settings(this@AlarmActivity).focus} menit"
            setOnClickListener {
                val subject = AlarmService.currentTitle
                AlarmService.instance?.stopRinging()
                Pomodoro.startFocus(this@AlarmActivity, subject)
                startActivity(
                    Intent(this@AlarmActivity, FokusActivity::class.java)
                        .putExtra(FokusActivity.EXTRA_SUBJECT, subject)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finish()
            }
        }
        findViewById<View>(R.id.btnSnooze).setOnClickListener {
            AlarmService.instance?.snooze()
            Toast.makeText(this, "Alarm ditunda ${AlarmService.SNOOZE_MINUTES} menit", Toast.LENGTH_SHORT).show()
            finish()
        }

        ContextCompat.registerReceiver(
            this, stoppedReceiver, IntentFilter(AlarmService.ACTION_STOPPED), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        bind()
        startPulse()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        bind()
    }

    override fun onResume() {
        super.onResume()
        if (AlarmService.instance == null || !AlarmService.ringing) finish()
    }

    private fun bind() {
        val now = System.currentTimeMillis()
        findViewById<TextView>(R.id.txtAlarmDate).text = TimeUtil.dateMedium(now)
        findViewById<TextView>(R.id.txtAlarmTime).text = TimeUtil.time(now)
        findViewById<TextView>(R.id.txtAlarmTitle).text = AlarmService.currentTitle
        findViewById<TextView>(R.id.txtAlarmSong).text = "Memutar: " + SongPrefs.name(this)
    }

    private fun startPulse() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val v = findViewById<View>(R.id.pulse)
        animators += ObjectAnimator.ofFloat(v, View.SCALE_X, 0.85f, 1.3f)
        animators += ObjectAnimator.ofFloat(v, View.SCALE_Y, 0.85f, 1.3f)
        animators += ObjectAnimator.ofFloat(v, View.ALPHA, 0.6f, 0f)
        animators.forEach {
            it.duration = 1600L
            it.repeatCount = ValueAnimator.INFINITE
            it.start()
        }
    }

    override fun onDestroy() {
        animators.forEach { it.cancel() }
        try {
            unregisterReceiver(stoppedReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}
