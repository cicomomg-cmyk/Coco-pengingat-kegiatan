package id.pengingat.kegiatan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Menggambar cheatsheet bergaya tulisan tangan di atas kertas bergaris.
 * Isi cheatsheet datang dari AI (JSON); bentuk tulisan dan gambarnya dibuat di HP.
 */
object CheatsheetRenderer {
    private const val INK = 0xFF1F4FA0.toInt()
    private const val DARK = 0xFF17201B.toInt()
    private const val RED = 0xFFC62828.toInt()
    private const val GREEN = 0xFF1F6B45.toInt()
    private const val PAPER = 0xFFFFFDF4.toInt()
    private const val RULE = 0xFFCFE0F0.toInt()
    private const val MARGIN = 0xFFE8A0A0.toInt()
    private const val HIGHLIGHT = 0x99FFE25C.toInt()

    private var hand: Typeface? = null
    private var titleFont: Typeface? = null

    private fun fonts(ctx: Context) {
        if (hand == null) {
            hand = try {
                Typeface.createFromAsset(ctx.assets, "fonts/PatrickHand-Regular.ttf")
            } catch (_: Exception) {
                Typeface.create("casual", Typeface.NORMAL)
            }
        }
        if (titleFont == null) {
            titleFont = try {
                Typeface.createFromAsset(ctx.assets, "fonts/Kalam-Bold.ttf")
            } catch (_: Exception) {
                Typeface.create("casual", Typeface.BOLD)
            }
        }
    }

    private class Block(val height: Float, val gapAfter: Float, val draw: (Canvas, Float) -> Unit)

    private fun layout(text: CharSequence, paint: TextPaint, width: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(align)
            .setLineSpacing(0f, 1.05f)
            .setIncludePad(false)
            .build()

    private fun textPaint(tf: Typeface?, sizePx: Float, color: Int, underline: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = sizePx
            this.color = color
            isUnderlineText = underline
        }

    private fun strings(o: JSONObject, key: String): List<String> {
        val arr = o.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }

    fun render(ctx: Context, sheet: JSONObject, footer: String, widthPx: Int = 1080): Bitmap {
        fonts(ctx)
        val s = widthPx / 360f
        val left = 40 * s
        val right = widthPx - 18 * s
        val cw = (right - left).toInt()

        val titleP = textPaint(titleFont, 30 * s, DARK)
        val subP = textPaint(hand, 18 * s, INK)
        val headP = textPaint(hand, 18 * s, DARK, underline = true)
        val bodyP = textPaint(hand, 17 * s, INK)
        val redP = textPaint(hand, 17 * s, RED)
        val footP = textPaint(Typeface.SANS_SERIF, 9.5f * s, 0xFF6B766F.toInt())

        val blocks = mutableListOf<Block>()
        fun textBlock(text: CharSequence, p: TextPaint, gap: Float, x: Float = left, w: Int = cw, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL) {
            val l = layout(text, p, w, align)
            blocks += Block(l.height.toFloat(), gap) { c, y ->
                c.save()
                c.translate(x, y)
                l.draw(c)
                c.restore()
            }
        }

        // Judul
        val sub = sheet.optString("subjudul")
        textBlock(sheet.optString("judul", "Cheatsheet").uppercase(), titleP, if (sub.isNotBlank()) 0f else 10 * s)
        if (sub.isNotBlank()) textBlock("– $sub", subP, 10 * s)

        // Bagian-bagian
        val parts = sheet.optJSONArray("bagian")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val b = parts.optJSONObject(i) ?: continue
                val items = strings(b, "isi")
                if (items.isEmpty()) continue
                val head = "${i + 1}. " + b.optString("judul")
                if (b.optString("jenis") == "kotak") {
                    val pad = 10 * s
                    val inner = cw - (2 * pad).toInt()
                    val hl = layout(head, textPaint(hand, 18 * s, DARK), inner)
                    val bl = layout(items.joinToString("\n"), bodyP, inner)
                    val h = pad * 2 + hl.height + 2 * s + bl.height
                    blocks += Block(h, 12 * s) { c, y ->
                        val r = RectF(left - 4 * s, y, right + 2 * s, y + h)
                        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = HIGHLIGHT }
                        c.drawRoundRect(r, 12 * s, 14 * s, fill)
                        wobblyRect(c, r, s, DARK)
                        c.save()
                        c.translate(left - 4 * s + pad, y + pad)
                        hl.draw(c)
                        c.translate(0f, hl.height + 2 * s)
                        bl.draw(c)
                        c.restore()
                    }
                } else {
                    textBlock(head, headP, 2 * s)
                    textBlock(items.joinToString("\n") { "• $it" }, bodyP, 12 * s)
                }
            }
        }

        // Sketsa bantu
        val sketch = sheet.optJSONObject("sketsa")
        val kind = sketch?.optString("jenis") ?: "none"
        if (kind.isNotBlank() && kind != "none") {
            val labels = if (sketch != null) strings(sketch, "label") else emptyList()
            val h = 130 * s
            blocks += Block(h, 10 * s) { c, y ->
                val w = 220 * s
                val x0 = left + (cw - w) / 2f
                drawSketch(c, kind, labels, RectF(x0, y, x0 + w, y + h), s)
            }
        }

        // Awas
        val warn = strings(sheet, "awas")
        if (warn.isNotEmpty()) {
            textBlock(warn.joinToString("\n") { "Awas! $it" }, redP, 12 * s)
        }

        // Contoh soal
        val ex = sheet.optJSONArray("contoh")
        if (ex != null && ex.length() > 0) {
            textBlock("Contoh", headP, 2 * s)
            val sb = SpannableStringBuilder()
            for (i in 0 until ex.length()) {
                val o = ex.optJSONObject(i) ?: continue
                if (sb.isNotEmpty()) sb.append("\n")
                sb.append("Soal: ").append(o.optString("soal"))
                val ans = o.optString("jawab")
                if (ans.isNotBlank()) {
                    sb.append("\n")
                    val st = sb.length
                    sb.append("Jawab: ").append(ans)
                    sb.setSpan(ForegroundColorSpan(GREEN), st, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            textBlock(sb, bodyP, 14 * s)
        }

        // Catatan kaki
        textBlock(footer, footP, 0f, align = Layout.Alignment.ALIGN_OPPOSITE)

        // Hitung tinggi lalu gambar
        val top = 18 * s
        val bottom = 16 * s
        val contentH = blocks.sumOf { (it.height + it.gapAfter).toDouble() }.toFloat()
        val height = maxOf((top + contentH + bottom).toInt(), (widthPx * 1.2f).toInt())
        val bmp = Bitmap.createBitmap(widthPx, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawPaper(c, widthPx, height, s)
        var y = top
        for (b in blocks) {
            b.draw(c, y)
            y += b.height + b.gapAfter
        }
        return bmp
    }

    private fun drawPaper(c: Canvas, w: Int, h: Int, s: Float) {
        c.drawColor(PAPER)
        val rule = Paint().apply {
            color = RULE
            strokeWidth = 1f * s
        }
        var y = 30 * s
        while (y < h) {
            c.drawLine(0f, y, w.toFloat(), y, rule)
            y += 26 * s
        }
        val margin = Paint().apply {
            color = MARGIN
            strokeWidth = 1.5f * s
        }
        c.drawLine(28 * s, 0f, 28 * s, h.toFloat(), margin)
    }

    // ---------- Gambar bergaya coretan tangan ----------

    private fun pen(s: Float, color: Int = INK, width: Float = 2.4f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width * s
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    /** Garis yang sedikit bergelombang agar terlihat digambar tangan. */
    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, p: Paint, s: Float, rnd: Random) {
        val path = Path()
        path.moveTo(x1, y1)
        val steps = 4
        for (i in 1..steps) {
            val t = i / steps.toFloat()
            val jitter = if (i == steps) 0f else (rnd.nextFloat() - 0.5f) * 2.2f * s
            path.lineTo(x1 + (x2 - x1) * t + jitter, y1 + (y2 - y1) * t + jitter)
        }
        c.drawPath(path, p)
    }

    private fun wobblyRect(c: Canvas, r: RectF, s: Float, color: Int) {
        val p = pen(s, color, 2f)
        val rnd = Random(7)
        line(c, r.left + 6 * s, r.top, r.right - 6 * s, r.top + 1 * s, p, s, rnd)
        line(c, r.right, r.top + 6 * s, r.right - 1 * s, r.bottom - 6 * s, p, s, rnd)
        line(c, r.right - 6 * s, r.bottom, r.left + 6 * s, r.bottom - 1 * s, p, s, rnd)
        line(c, r.left, r.bottom - 6 * s, r.left + 1 * s, r.top + 6 * s, p, s, rnd)
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, s: Float, color: Int = DARK) {
        val p = textPaint(hand, 16 * s, color)
        p.textAlign = Paint.Align.CENTER
        c.drawText(text, x, y, p)
    }

    private fun arcAt(c: Canvas, cx: Float, cy: Float, r: Float, start: Float, sweep: Float, s: Float) {
        c.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), start, sweep, false, pen(s, RED, 1.8f))
    }

    private fun drawSketch(c: Canvas, kind: String, labels: List<String>, r: RectF, s: Float) {
        val p = pen(s)
        val rnd = Random(42)
        fun lb(i: Int, def: String) = labels.getOrNull(i) ?: def
        val l = r.left + 16 * s
        val rt = r.right - 16 * s
        val t = r.top + 16 * s
        val b = r.bottom - 18 * s
        val cx = (l + rt) / 2f
        when (kind) {
            "segitiga" -> {
                line(c, l, b, rt, b, p, s, rnd)
                line(c, rt, b, cx, t, p, s, rnd)
                line(c, cx, t, l, b, p, s, rnd)
                arcAt(c, l, b, 16 * s, -50f, 50f, s)
                arcAt(c, rt, b, 16 * s, 180f, 50f, s)
                arcAt(c, cx, t, 16 * s, 60f, 60f, s)
                label(c, lb(0, "A"), l - 10 * s, b + 14 * s, s)
                label(c, lb(1, "B"), rt + 10 * s, b + 14 * s, s)
                label(c, lb(2, "C"), cx, t - 4 * s, s)
            }
            "segitiga_siku" -> {
                val x0 = l + 30 * s
                val x1 = rt - 20 * s
                line(c, x0, b, x1, b, p, s, rnd)
                line(c, x0, b, x0, t, p, s, rnd)
                line(c, x0, t, x1, b, p, s, rnd)
                val q = 12 * s
                c.drawPath(Path().apply { moveTo(x0 + q, b); lineTo(x0 + q, b - q); lineTo(x0, b - q) }, pen(s, RED, 1.8f))
                label(c, lb(0, "a"), x0 - 14 * s, (t + b) / 2f + 5 * s, s)
                label(c, lb(1, "b"), (x0 + x1) / 2f, b + 16 * s, s)
                label(c, lb(2, "c"), (x0 + x1) / 2f + 14 * s, (t + b) / 2f - 4 * s, s)
            }
            "sudut" -> {
                val vx = l + 20 * s
                val ang = Math.toRadians(40.0)
                val len = rt - vx
                line(c, vx, b, rt, b, p, s, rnd)
                line(c, vx, b, vx + (len * cos(ang)).toFloat(), b - (len * sin(ang)).toFloat().coerceAtMost(b - t), p, s, rnd)
                arcAt(c, vx, b, 34 * s, -40f, 40f, s)
                label(c, lb(0, "θ"), vx + 46 * s, b - 10 * s, s, RED)
            }
            "garis_sejajar" -> {
                val y1 = t + 18 * s
                val y2 = b - 14 * s
                line(c, l, y1, rt, y1, p, s, rnd)
                line(c, l, y2, rt, y2, p, s, rnd)
                val xa = cx - 40 * s
                val xb = cx + 30 * s
                line(c, xa - 14 * s, t - 6 * s, xb + 14 * s, b + 4 * s, p, s, rnd)
                val ix1 = xa + (xb - xa) * ((y1 - t + 6 * s) / (b - t + 10 * s))
                val ix2 = xa + (xb - xa) * ((y2 - t + 6 * s) / (b - t + 10 * s))
                arcAt(c, ix1, y1, 14 * s, 0f, 60f, s)
                arcAt(c, ix2, y2, 14 * s, 0f, 60f, s)
                label(c, lb(0, "1"), ix1 + 24 * s, y1 + 18 * s, s, RED)
                label(c, lb(1, "2"), ix2 + 24 * s, y2 + 18 * s, s, RED)
                label(c, lb(2, "g"), rt + 8 * s, y1 + 5 * s, s)
                label(c, lb(3, "h"), rt + 8 * s, y2 + 5 * s, s)
            }
            "lingkaran" -> {
                val rad = (b - t) / 2f
                val cy = (t + b) / 2f
                c.drawCircle(cx, cy, rad, p)
                c.drawCircle(cx, cy, 2.5f * s, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK })
                line(c, cx, cy, cx + rad, cy, pen(s, RED, 2f), s, rnd)
                label(c, lb(0, "O"), cx - 10 * s, cy + 16 * s, s)
                label(c, lb(1, "r"), cx + rad / 2f, cy - 6 * s, s, RED)
            }
            "persegi_panjang" -> {
                val x0 = l + 20 * s
                val x1 = rt - 20 * s
                line(c, x0, t, x1, t, p, s, rnd)
                line(c, x1, t, x1, b, p, s, rnd)
                line(c, x1, b, x0, b, p, s, rnd)
                line(c, x0, b, x0, t, p, s, rnd)
                label(c, lb(0, "p"), (x0 + x1) / 2f, b + 16 * s, s)
                label(c, lb(1, "l"), x1 + 12 * s, (t + b) / 2f + 5 * s, s)
            }
            "garis_bilangan" -> {
                val y = (t + b) / 2f
                line(c, l, y, rt, y, p, s, rnd)
                c.drawPath(Path().apply { moveTo(rt - 8 * s, y - 6 * s); lineTo(rt, y); lineTo(rt - 8 * s, y + 6 * s) }, p)
                val start = l + 12 * s
                val step = (rt - 24 * s - start) / 6f
                for (i in 0..6) {
                    val x = start + i * step
                    line(c, x, y - 6 * s, x, y + 6 * s, p, s, rnd)
                    label(c, (i - 3).toString(), x, y + 24 * s, s)
                }
            }
            "grafik_garis" -> {
                val ox = l + 24 * s
                val oy = b
                line(c, ox, oy, rt, oy, p, s, rnd)
                line(c, ox, oy, ox, t, p, s, rnd)
                line(c, ox + 6 * s, oy - 10 * s, rt - 20 * s, t + 14 * s, pen(s, RED, 2.2f), s, rnd)
                label(c, lb(0, "x"), rt + 6 * s, oy + 5 * s, s)
                label(c, lb(1, "y"), ox, t - 4 * s, s)
            }
        }
    }

    /** Ringkasan teks cheatsheet untuk pembaca layar. */
    fun describe(sheet: JSONObject): String {
        val sb = StringBuilder(sheet.optString("judul"))
        val parts = sheet.optJSONArray("bagian")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val b = parts.optJSONObject(i) ?: continue
                sb.append(". ").append(b.optString("judul")).append(": ")
                sb.append(strings(b, "isi").joinToString("; "))
            }
        }
        strings(sheet, "awas").forEach { sb.append(". Awas: ").append(it) }
        return sb.toString()
    }
}
