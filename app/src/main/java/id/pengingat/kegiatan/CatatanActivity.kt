package id.pengingat.kegiatan

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Catatan belajar (grafik 7 hari) dan pengaturan durasi Pomodoro. */
class CatatanActivity : Activity() {

    private class Step(val name: String, val min: Int, val max: Int, val step: Int, val unit: String)

    private val steps = listOf(
        Step("Fokus", 5, 90, 5, "mnt"),
        Step("Istirahat pendek", 1, 30, 1, "mnt"),
        Step("Istirahat panjang", 5, 60, 5, "mnt"),
        Step("Sesi sebelum istirahat panjang", 2, 8, 1, "")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_catatan)
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        buildSteppers()
    }

    override fun onResume() {
        super.onResume()
        val week = Stats.lastWeek(this)
        findViewById<TextView>(R.id.txtStatToday).text = Stats.formatMinutes(Stats.minutes(this))
        findViewById<TextView>(R.id.txtStatWeek).text = Stats.formatMinutes(week.sumOf { it.second })
        findViewById<TextView>(R.id.txtStatStreak).text = "${Stats.streak(this)} hari"
        findViewById<BarChartView>(R.id.chart).setData(week)
    }

    private fun values(s: PomoSettings) = intArrayOf(s.focus, s.short, s.long, s.rounds)

    private fun buildSteppers() {
        val box = findViewById<LinearLayout>(R.id.stepperContainer)
        box.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val divider = getColor(R.color.divider)
        steps.forEachIndexed { i, step ->
            if (i > 0) {
                val line = View(this)
                line.setBackgroundColor(divider)
                box.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1))
            }
            val row = inflater.inflate(R.layout.item_stepper, box, false)
            val txtValue = row.findViewById<TextView>(R.id.txtStepValue)
            row.findViewById<TextView>(R.id.txtStepName).text = step.name
            fun show() {
                val v = values(Pomodoro.settings(this))[i]
                txtValue.text = if (step.unit.isEmpty()) "$v" else "$v ${step.unit}"
            }
            fun change(delta: Int) {
                val arr = values(Pomodoro.settings(this))
                arr[i] = (arr[i] + delta * step.step).coerceIn(step.min, step.max)
                Pomodoro.saveSettings(this, PomoSettings(arr[0], arr[1], arr[2], arr[3]))
                show()
            }
            row.findViewById<View>(R.id.btnMinus).apply {
                contentDescription = "Kurangi ${step.name}"
                setOnClickListener { change(-1) }
            }
            row.findViewById<View>(R.id.btnPlus).apply {
                contentDescription = "Tambah ${step.name}"
                setOnClickListener { change(1) }
            }
            show()
            box.addView(row)
        }
    }
}
