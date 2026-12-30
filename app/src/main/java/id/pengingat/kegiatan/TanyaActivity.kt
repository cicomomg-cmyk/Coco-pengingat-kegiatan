package id.pengingat.kegiatan

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar
import kotlin.math.abs

/** Tab Tanya AI: pertanyaan dijawab sebagai cheatsheet tulisan tangan. */
class TanyaActivity : Activity() {

    private lateinit var inputQuestion: EditText
    private lateinit var btnSend: Button
    private lateinit var loadingRow: View
    private lateinit var txtError: TextView
    private lateinit var historyContainer: LinearLayout
    private var topic = ""
    private var busy = false
    private var hand: Typeface? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tanya)
        inputQuestion = findViewById(R.id.inputQuestion)
        btnSend = findViewById(R.id.btnSend)
        loadingRow = findViewById(R.id.loadingRow)
        txtError = findViewById(R.id.txtError)
        historyContainer = findViewById(R.id.historyContainer)
        hand = try {
            Typeface.createFromAsset(assets, "fonts/PatrickHand-Regular.ttf")
        } catch (_: Exception) {
            null
        }

        Nav.setup(this, Nav.TANYA)
        findViewById<View>(R.id.btnSetup).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.topicCard).setOnClickListener {
            if (topic.isNotBlank() && inputQuestion.text.isNullOrBlank()) {
                inputQuestion.setText("Buatkan rangkuman materi $topic beserta rumus-rumus pentingnya.")
                inputQuestion.setSelection(inputQuestion.text.length)
            }
        }
        btnSend.setOnClickListener { send() }
    }

    override fun onResume() {
        super.onResume()
        Nav.setup(this, Nav.TANYA)
        findViewById<View>(R.id.setupCard).visibility = if (AiPrefs.isReady(this)) View.GONE else View.VISIBLE
        bindTopic()
        renderHistory()
    }

    /** Topik diambil dari materi Fokus, atau dari jadwal hari ini yang jamnya paling dekat. */
    private fun bindTopic() {
        val card = findViewById<View>(R.id.topicCard)
        val label = findViewById<TextView>(R.id.txtTopicLabel)
        val text = findViewById<TextView>(R.id.txtTopic)
        val st = Pomodoro.state(this)
        if (st.subject.isNotBlank() && (st.active || st.awaiting.isNotEmpty())) {
            topic = st.subject
            label.text = "Sedang dipelajari di Fokus · ketuk untuk memakai"
            text.text = topic
            card.visibility = View.VISIBLE
            return
        }
        val now = System.currentTimeMillis()
        val today = Calendar.getInstance()
        var best: Reminder? = null
        var bestDiff = Long.MAX_VALUE
        var bestTime = 0L
        for (r in ReminderStore.all(this)) {
            if (!r.enabled) continue
            val c = Calendar.getInstance().apply { timeInMillis = r.timeMillis }
            val isToday = when (r.repeat) {
                Repeat.DAILY -> true
                Repeat.WEEKLY -> c.get(Calendar.DAY_OF_WEEK) == today.get(Calendar.DAY_OF_WEEK)
                else -> TimeUtil.isSameDay(r.timeMillis, now)
            }
            if (!isToday) continue
            val t = (today.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, c.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, c.get(Calendar.MINUTE))
            }.timeInMillis
            val d = abs(t - now)
            if (d < bestDiff) {
                bestDiff = d
                best = r
                bestTime = t
            }
        }
        val b = best
        if (b == null) {
            topic = ""
            card.visibility = View.GONE
        } else {
            topic = b.title
            label.text = "Dari jadwal hari ini, ${TimeUtil.time(bestTime)} · ketuk untuk memakai"
            text.text = topic
            card.visibility = View.VISIBLE
        }
    }

    private fun renderHistory() {
        historyContainer.removeAllViews()
        val items = CheatStore.all(this)
        findViewById<View>(R.id.txtHistoryEmpty).visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        for (it in items) {
            val v = inflater.inflate(R.layout.item_cheat, historyContainer, false)
            v.findViewById<TextView>(R.id.txtThumb).apply {
                text = it.title
                if (hand != null) typeface = hand
            }
            v.findViewById<TextView>(R.id.txtCheatTitle).text = it.title
            v.findViewById<TextView>(R.id.txtCheatDate).text = TimeUtil.dateShort(it.created) + ", " + TimeUtil.time(it.created)
            v.contentDescription = "Cheatsheet ${it.title}. Ketuk untuk membuka, tekan lama untuk menghapus."
            v.setOnClickListener { _ -> open(it.id) }
            v.setOnLongClickListener { _ ->
                AlertDialog.Builder(this)
                    .setTitle("Hapus cheatsheet?")
                    .setMessage("\"${it.title}\" akan dihapus dari riwayat.")
                    .setPositiveButton("Hapus") { _, _ ->
                        CheatStore.delete(this, it.id)
                        renderHistory()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
                true
            }
            historyContainer.addView(v)
        }
    }

    private fun open(id: Long) {
        startActivity(Intent(this, CheatsheetActivity::class.java).putExtra(CheatsheetActivity.EXTRA_ID, id))
    }

    private fun setBusy(b: Boolean) {
        busy = b
        btnSend.isEnabled = !b
        btnSend.alpha = if (b) 0.6f else 1f
        loadingRow.visibility = if (b) View.VISIBLE else View.GONE
    }

    private fun send() {
        if (busy) return
        txtError.visibility = View.GONE
        val q = inputQuestion.text.toString().trim()
        if (q.isEmpty()) {
            inputQuestion.error = "Tulis pertanyaan dulu"
            inputQuestion.requestFocus()
            return
        }
        if (!AiPrefs.isReady(this)) {
            showError("Server belum diatur. Buka Pengaturan, lalu isi alamat server dan kode rahasia.")
            return
        }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(inputQuestion.windowToken, 0)
        setBusy(true)
        val appCtx = applicationContext
        val currentTopic = topic
        Thread {
            val r = AiClient.ask(appCtx, q, currentTopic)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                setBusy(false)
                val sheet = r.body?.optJSONObject("cheatsheet")
                if (r.ok && sheet != null) {
                    val now = System.currentTimeMillis()
                    val item = CheatItem(now, q, sheet.optString("judul", "Cheatsheet"), now, sheet.toString())
                    CheatStore.add(this, item)
                    inputQuestion.setText("")
                    renderHistory()
                    open(item.id)
                } else {
                    showError(r.error ?: "Gagal membuat cheatsheet.")
                }
            }
        }.start()
    }

    private fun showError(msg: String) {
        txtError.text = msg
        txtError.visibility = View.VISIBLE
    }
}
