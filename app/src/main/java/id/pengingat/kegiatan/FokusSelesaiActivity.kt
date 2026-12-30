package id.pengingat.kegiatan

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView

/** Layar "sesi selesai" yang muncul saat satu tahap Pomodoro habis. */
class FokusSelesaiActivity : Activity() {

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
        setContentView(R.layout.activity_fokus_selesai)

        findViewById<Button>(R.id.btnNext).setOnClickListener {
            Pomodoro.startAwaiting(this)
            openFokus()
        }
        findViewById<Button>(R.id.btnAlt).setOnClickListener {
            val st = Pomodoro.state(this)
            if (st.awaiting == Phase.FOCUS) Pomodoro.stop(this) else Pomodoro.skipBreak(this)
            openFokus()
        }
    }

    override fun onResume() {
        super.onResume()
        bind()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        bind()
    }

    private fun bind() {
        val st = Pomodoro.state(this)
        if (st.awaiting.isEmpty()) {
            finish()
            return
        }
        val set = Pomodoro.settings(this)
        val (title, desc) = Pomodoro.doneTexts(this, st)
        findViewById<TextView>(R.id.txtDoneLabel).text = when (st.finished) {
            Phase.FOCUS -> "Sesi fokus ke-${st.session} selesai"
            Phase.SHORT, Phase.LONG -> "Istirahat selesai"
            else -> "Tahap selesai"
        }
        findViewById<TextView>(R.id.txtDoneTitle).text = title
        findViewById<TextView>(R.id.txtDoneDesc).text = desc
        findViewById<TextView>(R.id.txtStatMinutes).text = Stats.minutes(this).toString()
        val doneInRound = if (st.finished == Phase.FOCUS) st.session else (st.session - 1).coerceAtLeast(0)
        findViewById<TextView>(R.id.txtStatSession).text = "$doneInRound / ${set.rounds}"

        val next = findViewById<Button>(R.id.btnNext)
        val alt = findViewById<Button>(R.id.btnAlt)
        if (st.awaiting == Phase.FOCUS) {
            next.text = "Mulai fokus ${set.focus} menit"
            alt.text = "Selesai belajar"
        } else {
            next.text = "Mulai istirahat"
            alt.text = "Lewati, langsung fokus lagi"
        }
    }

    private fun openFokus() {
        startActivity(Intent(this, FokusActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        finish()
    }
}
