package id.pengingat.kegiatan

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

/** Layar Tambah / Ubah kegiatan. */
class EditActivity : Activity() {

    companion object {
        const val EXTRA_EDIT_ID = "edit_id"
    }

    private var editId = -1L
    private val cal: Calendar = Calendar.getInstance()
    private var repeat = Repeat.NONE

    private lateinit var inputTitle: EditText
    private lateinit var btnTime: Button
    private lateinit var btnDate: Button
    private lateinit var btnOnce: Button
    private lateinit var btnDaily: Button
    private lateinit var btnWeekly: Button
    private lateinit var txtSong: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)

        inputTitle = findViewById(R.id.inputTitle)
        btnTime = findViewById(R.id.btnTime)
        btnDate = findViewById(R.id.btnDate)
        btnOnce = findViewById(R.id.btnOnce)
        btnDaily = findViewById(R.id.btnDaily)
        btnWeekly = findViewById(R.id.btnWeekly)
        txtSong = findViewById(R.id.txtSong)
        val btnDelete = findViewById<Button>(R.id.btnDelete)

        editId = intent.getLongExtra(EXTRA_EDIT_ID, -1L)
        val existing = if (editId != -1L) ReminderStore.get(this, editId) else null
        if (existing != null) {
            findViewById<TextView>(R.id.txtHeader).text = "Ubah kegiatan"
            inputTitle.setText(existing.title)
            inputTitle.setSelection(existing.title.length)
            cal.timeInMillis = existing.timeMillis
            repeat = existing.repeat
            btnDelete.visibility = View.VISIBLE
        } else {
            editId = -1L
            // Bawaan: satu jam ke depan, tepat di awal jam.
            cal.add(Calendar.HOUR_OF_DAY, 1)
            cal.set(Calendar.MINUTE, 0)
        }
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        btnTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                cal.set(Calendar.HOUR_OF_DAY, h)
                cal.set(Calendar.MINUTE, m)
                bindTime()
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }
        btnDate.setOnClickListener {
            val dlg = DatePickerDialog(this, { _, y, mo, d ->
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, mo)
                cal.set(Calendar.DAY_OF_MONTH, d)
                bindTime()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
            dlg.datePicker.minDate = startOfToday()
            dlg.show()
        }
        btnOnce.setOnClickListener { setRepeat(Repeat.NONE) }
        btnDaily.setOnClickListener { setRepeat(Repeat.DAILY) }
        btnWeekly.setOnClickListener { setRepeat(Repeat.WEEKLY) }
        findViewById<View>(R.id.rowSong).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener { save() }
        btnDelete.setOnClickListener { confirmDelete() }

        bindTime()
        setRepeat(repeat)
    }

    override fun onResume() {
        super.onResume()
        txtSong.text = SongPrefs.name(this)
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun bindTime() {
        btnTime.text = TimeUtil.time(cal.timeInMillis)
        btnTime.contentDescription = "Jam " + TimeUtil.time(cal.timeInMillis) + ". Ketuk untuk mengubah."
        btnDate.text = TimeUtil.dateLong(cal.timeInMillis)
    }

    private fun setRepeat(value: String) {
        repeat = value
        val white = getColor(R.color.white)
        val text2 = getColor(R.color.text2)
        listOf(btnOnce to Repeat.NONE, btnDaily to Repeat.DAILY, btnWeekly to Repeat.WEEKLY).forEach { (b, v) ->
            val on = v == value
            b.setBackgroundResource(if (on) R.drawable.bg_seg_on else R.drawable.bg_seg_off)
            b.setTextColor(if (on) white else text2)
            b.typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            b.isSelected = on
        }
    }

    private fun save() {
        val title = inputTitle.text.toString().trim()
        if (title.isEmpty()) {
            inputTitle.error = "Nama kegiatan wajib diisi"
            inputTitle.requestFocus()
            return
        }
        val now = System.currentTimeMillis()
        val r = Reminder(
            id = if (editId != -1L) editId else now,
            title = title,
            timeMillis = cal.timeInMillis,
            repeat = repeat,
            enabled = true
        )
        if (r.timeMillis <= now) {
            if (repeat == Repeat.NONE) {
                Toast.makeText(this, "Waktu yang dipilih sudah lewat. Pilih jam atau tanggal lain.", Toast.LENGTH_LONG).show()
                return
            }
            r.timeMillis = TimeUtil.nextOccurrence(r, now)
        }
        ReminderStore.upsert(this, r)
        Scheduler.cancelAll(this, r.id)
        Scheduler.schedule(this, r)
        Toast.makeText(this, "Alarm disetel, " + TimeUtil.until(r.timeMillis, now), Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun confirmDelete() {
        if (editId == -1L) return
        AlertDialog.Builder(this)
            .setTitle("Hapus kegiatan?")
            .setMessage("Kegiatan ini akan dihapus dan alarmnya tidak akan berbunyi lagi.")
            .setPositiveButton("Hapus") { _, _ ->
                Scheduler.cancelAll(this, editId)
                ReminderStore.delete(this, editId)
                finish()
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
