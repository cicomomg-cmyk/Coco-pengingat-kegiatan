package id.pengingat.kegiatan

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Tab Fokus: Pomodoro. */
class FokusActivity : Activity() {

    companion object {
        /** Isi nama materi bila Fokus dibuka dari layar alarm. */
        const val EXTRA_SUBJECT = "subject"
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var inputSubject: EditText
    private lateinit var txtPhase: TextView
    private lateinit var txtTimer: TextView
    private lateinit var txtTimerSub: TextView
    private lateinit var txtToday: TextView
    private lateinit var ring: RingView
    private lateinit var dots: LinearLayout
    private lateinit var btnMain: Button
    private lateinit var btnStop: Button
    private lateinit var btnSkip: Button

    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 500L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fokus)

        inputSubject = findViewById(R.id.inputSubject)
        txtPhase = findViewById(R.id.txtPhase)
        txtTimer = findViewById(R.id.txtTimer)
        txtTimerSub = findViewById(R.id.txtTimerSub)
        txtToday = findViewById(R.id.txtToday)
        ring = findViewById(R.id.ring)
        dots = findViewById(R.id.dots)
        btnMain = findViewById(R.id.btnMain)
        btnStop = findViewById(R.id.btnStop)
        btnSkip = findViewById(R.id.btnSkip)

        Nav.setup(this, Nav.FOKUS)
        Notifs.ensureChannels(this)

        findViewById<View>(R.id.btnCatatan).setOnClickListener {
            startActivity(Intent(this, CatatanActivity::class.java))
        }
        btnMain.setOnClickListener { onMain() }
        btnStop.setOnClickListener {
            Pomodoro.stop(this)
            render()
        }
        btnSkip.setOnClickListener {
            val st = Pomodoro.state(this)
            if (st.awaiting.isNotEmpty()) {
                if (st.awaiting == Phase.FOCUS) Pomodoro.stop(this) else Pomodoro.skipBreak(this)
            } else {
                Pomodoro.skipNow(this)
            }
            render()
        }

        inputSubject.setText(Pomodoro.state(this).subject)
        applySubjectFromIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        applySubjectFromIntent(intent)
    }

    private fun applySubjectFromIntent(i: Intent?) {
        val s = i?.getStringExtra(EXTRA_SUBJECT) ?: return
        inputSubject.setText(s)
    }

    override fun onResume() {
        super.onResume()
        Nav.setup(this, Nav.FOKUS)
        if (inputSubject.text.isNullOrBlank()) inputSubject.setText(Pomodoro.state(this).subject)
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
        Pomodoro.setSubject(this, inputSubject.text.toString())
    }

    private fun onMain() {
        val st = Pomodoro.state(this)
        Pomodoro.setSubject(this, inputSubject.text.toString())
        when {
            st.awaiting.isNotEmpty() -> Pomodoro.startAwaiting(this)
            !st.active -> Pomodoro.startFocus(this, inputSubject.text.toString())
            st.running -> Pomodoro.pause(this)
            else -> Pomodoro.resume(this)
        }
        render()
    }

    private fun render() {
        val st = Pomodoro.state(this)
        val set = Pomodoro.settings(this)
        val now = System.currentTimeMillis()

        val totalMs: Long
        val remainMs: Long
        when {
            st.active -> {
                totalMs = Pomodoro.minutesOf(this, st.phase) * 60_000L
                remainMs = Pomodoro.remaining(st, now)
            }
            st.awaiting.isNotEmpty() -> {
                totalMs = Pomodoro.minutesOf(this, st.awaiting) * 60_000L
                remainMs = totalMs
            }
            else -> {
                totalMs = set.focus * 60_000L
                remainMs = totalMs
            }
        }
        val sec = (remainMs + 999L) / 1000L
        txtTimer.text = String.format("%02d.%02d", sec / 60, sec % 60)
        txtTimer.contentDescription = "Sisa ${sec / 60} menit ${sec % 60} detik"
        ring.progress = if (totalMs > 0) remainMs.toFloat() / totalMs else 1f

        val accent = getColor(R.color.accent)
        val primary = getColor(R.color.primary)
        when {
            st.awaiting.isNotEmpty() -> {
                val next = st.awaiting
                txtPhase.text = "Selesai! Berikutnya: " + Pomodoro.phaseName(next).lowercase()
                txtTimerSub.text = "siap dimulai"
                ring.ringColor = accent
                btnMain.text = if (next == Phase.FOCUS) "Mulai fokus" else "Mulai istirahat"
                btnSkip.text = if (next == Phase.FOCUS) "Selesai" else "Lewati"
                btnStop.visibility = View.VISIBLE
            }
            st.active -> {
                txtPhase.text = if (st.phase == Phase.FOCUS) {
                    "Sesi fokus ${st.session} dari ${set.rounds}"
                } else Pomodoro.phaseName(st.phase)
                txtTimerSub.text = if (st.running) "tersisa dari ${totalMs / 60_000L} menit" else "dijeda"
                ring.ringColor = if (st.phase == Phase.FOCUS) primary else accent
                btnMain.text = if (st.running) "Jeda" else "Lanjutkan"
                btnSkip.text = "Lewati"
                btnStop.visibility = View.VISIBLE
            }
            else -> {
                txtPhase.text = "Siap mulai · ${set.focus} menit fokus"
                txtTimerSub.text = "sesi 1 dari ${set.rounds}"
                ring.ringColor = primary
                btnMain.text = "Mulai fokus"
                btnSkip.text = "Lewati"
                btnStop.visibility = View.INVISIBLE
            }
        }
        btnSkip.isEnabled = st.active || st.awaiting.isNotEmpty()
        btnSkip.alpha = if (btnSkip.isEnabled) 1f else 0.4f

        renderDots(st, set)
        val m = Stats.minutes(this)
        val n = Stats.sessions(this)
        txtToday.text = "Hari ini: $n sesi selesai · $m menit fokus"
    }

    private fun renderDots(st: PomoState, set: PomoSettings) {
        if (dots.childCount != set.rounds) {
            dots.removeAllViews()
            val d = resources.displayMetrics.density
            repeat(set.rounds) { i ->
                val v = View(this)
                v.setBackgroundResource(R.drawable.bg_dot)
                val lp = LinearLayout.LayoutParams((12 * d).toInt(), (12 * d).toInt())
                if (i > 0) lp.marginStart = (10 * d).toInt()
                dots.addView(v, lp)
            }
        }
        val doneColor = getColor(R.color.primary)
        val nowColor = getColor(R.color.accent)
        val restColor = getColor(R.color.border)
        val current = st.session
        for (i in 0 until dots.childCount) {
            val n = i + 1
            val c = when {
                n < current -> doneColor
                n == current && st.phase == Phase.FOCUS -> nowColor
                n == current && st.awaiting.isNotEmpty() && st.finished == Phase.FOCUS -> doneColor
                else -> restColor
            }
            dots.getChildAt(i).background.mutate().setTint(c)
        }
        dots.contentDescription = "Sesi ke-$current dari ${set.rounds}"
    }
}
