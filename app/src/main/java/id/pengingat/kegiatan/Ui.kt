package id.pengingat.kegiatan

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.TextView

/** Menu tab bawah: Jadwal · Fokus · Tanya AI. */
object Nav {
    const val JADWAL = 0
    const val FOKUS = 1
    const val TANYA = 2

    fun setup(a: Activity, current: Int) {
        val tabs = listOf(
            Triple(R.id.tabJadwal, R.id.iconJadwal, R.id.labelJadwal),
            Triple(R.id.tabFokus, R.id.iconFokus, R.id.labelFokus),
            Triple(R.id.tabTanya, R.id.iconTanya, R.id.labelTanya)
        )
        val targets = listOf(MainActivity::class.java, FokusActivity::class.java, TanyaActivity::class.java)
        tabs.forEachIndexed { i, (tabId, iconId, labelId) ->
            val tab = a.findViewById<View>(tabId) ?: return
            val on = i == current
            val color = a.getColor(if (on) R.color.primary else R.color.muted)
            tab.setBackgroundResource(if (on) R.drawable.bg_tab_on else R.drawable.bg_tab_off)
            tab.isSelected = on
            a.findViewById<ImageView>(iconId).setColorFilter(color)
            a.findViewById<TextView>(labelId).apply {
                setTextColor(color)
                typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            tab.setOnClickListener {
                if (!on) {
                    a.startActivity(Intent(a, targets[i]).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                    @Suppress("DEPRECATION")
                    a.overridePendingTransition(0, 0)
                }
            }
        }
    }
}

/** Lingkaran hitung mundur. */
class RingView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    var progress = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }
    var ringColor: Int = ctx.getColor(R.color.primary)
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 16 * density
        color = ctx.getColor(R.color.soft)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 16 * density
        strokeCap = Paint.Cap.ROUND
    }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 10 * density
        val size = minOf(width, height).toFloat()
        val left = (width - size) / 2f + pad
        val top = (height - size) / 2f + pad
        rect.set(left, top, left + size - 2 * pad, top + size - 2 * pad)
        canvas.drawArc(rect, 0f, 360f, false, track)
        arc.color = ringColor
        if (progress > 0f) canvas.drawArc(rect, -90f, 360f * progress, false, arc)
    }
}

/** Grafik batang sederhana untuk menit fokus 7 hari. */
class BarChartView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    private var data: List<Pair<String, Int>> = emptyList()
    private val density = resources.displayMetrics.density
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12 * resources.displayMetrics.scaledDensity
        color = ctx.getColor(R.color.muted)
        textAlign = Paint.Align.CENTER
    }
    private val value = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11 * resources.displayMetrics.scaledDensity
        color = ctx.getColor(R.color.text2)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()

    fun setData(d: List<Pair<String, Int>>) {
        data = d
        contentDescription = "Grafik menit fokus 7 hari terakhir: " +
            d.joinToString(", ") { "${it.first} ${it.second} menit" }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (data.isEmpty()) return
        val n = data.size
        val gap = 10 * density
        val colW = (width - gap * (n - 1)) / n
        val labelH = 20 * density
        val valueH = 18 * density
        val maxH = height - labelH - valueH
        val max = maxOf(30, data.maxOf { it.second })
        data.forEachIndexed { i, (day, m) ->
            val x = i * (colW + gap)
            val h = if (m == 0) 4 * density else maxOf(6 * density, maxH * m / max)
            val top = valueH + maxH - h
            rect.set(x, top, x + colW, valueH + maxH)
            bar.color = context.getColor(
                when {
                    i == n - 1 -> R.color.accent
                    m == 0 -> R.color.border
                    else -> R.color.primary
                }
            )
            canvas.drawRoundRect(rect, 6 * density, 6 * density, bar)
            canvas.drawText(m.toString(), x + colW / 2, top - 5 * density, value)
            canvas.drawText(day, x + colW / 2, height - 4 * density, label)
        }
    }
}
