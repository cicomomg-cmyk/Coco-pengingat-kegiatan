package id.pengingat.kegiatan

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Layar Beranda: jam, alarm berikutnya, dan daftar jadwal. */
class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var txtDate: TextView
    private lateinit var txtClock: TextView
    private lateinit var txtNextLabel: TextView
    private lateinit var txtNextTitle: TextView
    private lateinit var txtEmpty: TextView
    private lateinit var txtHint: TextView
    private lateinit var permBanner: TextView
    private lateinit var listContainer: LinearLayout
    private var lastMinute = -1L

    private val tick = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            txtClock.text = TimeUtil.time(now)
            txtDate.text = TimeUtil.dateLong(now)
            val minute = now / 60_000L
            if (minute != lastMinute) {
                lastMinute = minute
                renderList()
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtDate = findViewById(R.id.txtDate)
        txtClock = findViewById(R.id.txtClock)
        txtNextLabel = findViewById(R.id.txtNextLabel)
        txtNextTitle = findViewById(R.id.txtNextTitle)
        txtEmpty = findViewById(R.id.txtEmpty)
        txtHint = findViewById(R.id.txtHint)
        permBanner = findViewById(R.id.permBanner)
        listContainer = findViewById(R.id.listContainer)

        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        permBanner.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.fab).setOnClickListener {
            startActivity(Intent(this, EditActivity::class.java))
        }

        Notifs.ensureChannels(this)
        Perms.askNotificationOnce(this)
        Nav.setup(this, Nav.JADWAL)
    }

    override fun onResume() {
        super.onResume()
        Nav.setup(this, Nav.JADWAL)
        Scheduler.refreshAll(this)
        permBanner.visibility = if (Perms.allOk(this)) View.GONE else View.VISIBLE
        lastMinute = -1L
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        permBanner.visibility = if (Perms.allOk(this)) View.GONE else View.VISIBLE
    }

    private fun rank(r: Reminder): Int = when {
        r.active -> 0
        !r.done -> 1
        else -> 2
    }

    private fun renderList() {
        val now = System.currentTimeMillis()
        val list = ReminderStore.all(this)
            .sortedWith(compareBy<Reminder>({ rank(it) }, { it.timeMillis }))

        listContainer.removeAllViews()
        txtEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        txtHint.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE

        val colorText = getColor(R.color.text)
        val colorFaded = getColor(R.color.faded)
        val colorMuted = getColor(R.color.muted)
        val inflater = LayoutInflater.from(this)

        for (r in list) {
            val v = inflater.inflate(R.layout.item_reminder, listContainer, false)
            val active = r.active
            v.findViewById<TextView>(R.id.txtTime).apply {
                text = TimeUtil.time(r.timeMillis)
                setTextColor(if (active) colorText else colorFaded)
            }
            v.findViewById<TextView>(R.id.txtTitle).apply {
                text = r.title
                setTextColor(if (active) colorText else colorMuted)
            }
            v.findViewById<TextView>(R.id.txtWhen).text = TimeUtil.whenText(r, now)

            val sw = v.findViewById<Switch>(R.id.swEnabled)
            sw.isChecked = active
            sw.contentDescription = (if (active) "Matikan alarm " else "Nyalakan alarm ") + r.title
            sw.setOnCheckedChangeListener { _, checked -> toggle(r.id, checked) }

            v.setOnClickListener { openEdit(r.id) }
            v.setOnLongClickListener {
                confirmDelete(r)
                true
            }
            listContainer.addView(v)
        }

        val next = list.filter { it.active && it.timeMillis > now }.minByOrNull { it.timeMillis }
        if (next != null) {
            txtNextLabel.text = "Alarm berikutnya · " + TimeUtil.until(next.timeMillis, now)
            val day = if (TimeUtil.isSameDay(next.timeMillis, now)) "" else " · " + TimeUtil.dateShort(next.timeMillis)
            txtNextTitle.text = "${next.title}, ${TimeUtil.time(next.timeMillis)}$day"
        } else {
            txtNextLabel.text = "Belum ada alarm aktif"
            txtNextTitle.text = "Tambahkan kegiatan pertama Anda"
        }
    }

    private fun openEdit(id: Long) {
        startActivity(Intent(this, EditActivity::class.java).putExtra(EditActivity.EXTRA_EDIT_ID, id))
    }

    private fun toggle(id: Long, checked: Boolean) {
        val r = ReminderStore.get(this, id) ?: return
        val now = System.currentTimeMillis()
        if (checked) {
            if (r.repeat == Repeat.NONE && r.timeMillis <= now) {
                Toast.makeText(this, "Waktunya sudah lewat. Atur jam yang baru dulu.", Toast.LENGTH_LONG).show()
                handler.post { renderList() }
                openEdit(id)
                return
            }
            r.timeMillis = TimeUtil.nextOccurrence(r, now)
            r.enabled = true
            r.done = false
            r.missed = false
            ReminderStore.upsert(this, r)
            Scheduler.schedule(this, r)
            Toast.makeText(this, "Alarm menyala, " + TimeUtil.until(r.timeMillis, now), Toast.LENGTH_SHORT).show()
        } else {
            r.enabled = false
            ReminderStore.upsert(this, r)
            Scheduler.cancelAll(this, r.id)
            Toast.makeText(this, "Alarm dimatikan", Toast.LENGTH_SHORT).show()
        }
        handler.post { renderList() }
    }

    private fun confirmDelete(r: Reminder) {
        AlertDialog.Builder(this)
            .setTitle("Hapus kegiatan?")
            .setMessage("\"${r.title}\" akan dihapus dan alarmnya tidak akan berbunyi lagi.")
            .setPositiveButton("Hapus") { _, _ ->
                Scheduler.cancelAll(this, r.id)
                ReminderStore.delete(this, r.id)
                renderList()
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
