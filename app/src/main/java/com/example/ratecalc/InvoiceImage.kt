package com.example.ratecalc

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object InvoiceImage {
    private fun fit(s: String, p: Paint, maxW: Float): String {
        if (p.measureText(s) <= maxW) return s
        var t = s
        while (t.length > 1 && p.measureText("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    private val NAVY = Color.parseColor("#0E2A6B")
    private val BLUE = Color.parseColor("#1F57D6")
    private val ROW_ALT = Color.parseColor("#EAF2FD")
    private val GRID = Color.parseColor("#C9DBF5")
    private val SOFT_EDGE = Color.parseColor("#D2E1F5")

    /** A two-colour capsule, turned by [angle] degrees around its centre. */
    private fun capsule(c: Canvas, cx: Float, cy: Float, len: Float, thick: Float, angle: Float, left: Int, right: Int) {
        val rect = RectF(cx - len / 2, cy - thick / 2, cx + len / 2, cy + thick / 2)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save()
        c.rotate(angle, cx, cy)
        c.save()
        c.clipRect(rect.left, rect.top, cx, rect.bottom)
        p.color = left
        c.drawRoundRect(rect, thick / 2, thick / 2, p)
        c.restore()
        c.save()
        c.clipRect(cx, rect.top, rect.right, rect.bottom)
        p.color = right
        c.drawRoundRect(rect, thick / 2, thick / 2, p)
        c.restore()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = SOFT_EDGE
        c.drawRoundRect(rect, thick / 2, thick / 2, p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(80, 255, 255, 255)
        c.drawRoundRect(
            RectF(rect.left + thick * 0.3f, rect.top + thick * 0.14f, rect.right - thick * 0.3f, rect.top + thick * 0.32f),
            thick / 6, thick / 6, p
        )
        c.restore()
    }

    private fun tablet(c: Canvas, cx: Float, cy: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = SOFT_EDGE
        c.drawCircle(cx, cy, r, p)
        p.strokeWidth = 3f
        c.drawLine(cx - r * 0.6f, cy, cx + r * 0.6f, cy, p)
    }

    /** Blue cross with a dark leaf, drawn at (x, y) in a 120 x 120 box. */
    private fun logo(c: Canvas, x: Float, y: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save()
        c.translate(x, y)
        p.color = BLUE
        c.drawRoundRect(RectF(34f, 0f, 66f, 100f), 8f, 8f, p)
        c.drawRoundRect(RectF(0f, 34f, 100f, 66f), 8f, 8f, p)
        val leaf = Path().apply {
            moveTo(52f, 120f)
            cubicTo(36f, 70f, 76f, 30f, 128f, 18f)
            cubicTo(140f, 70f, 112f, 110f, 52f, 120f)
            close()
        }
        p.color = NAVY
        c.drawPath(leaf, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = Color.argb(150, 255, 255, 255)
        c.drawLine(58f, 112f, 112f, 38f, p)
        c.restore()
    }

    private fun calendarIcon(c: Canvas, x: Float, y: Float, size: Float, main: Int = NAVY, hole: Int = Color.WHITE) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = main
        val box = RectF(x, y + size * 0.12f, x + size, y + size)
        c.drawRoundRect(box, size * 0.14f, size * 0.14f, p)
        p.color = hole
        c.drawRect(x + size * 0.1f, y + size * 0.42f, x + size * 0.9f, y + size * 0.9f, p)
        p.color = main
        for (row in 0..1) for (col in 0..3) {
            c.drawRect(
                x + size * (0.18f + col * 0.2f), y + size * (0.5f + row * 0.2f),
                x + size * (0.28f + col * 0.2f), y + size * (0.58f + row * 0.2f), p
            )
        }
        c.drawRect(x + size * 0.25f, y, x + size * 0.33f, y + size * 0.26f, p)
        c.drawRect(x + size * 0.67f, y, x + size * 0.75f, y + size * 0.26f, p)
    }

    private val P1 = Color.parseColor("#4527B0")
    private val P2 = Color.parseColor("#7C54EE")
    private val PDARK = Color.parseColor("#2B1782")
    private val PALT = Color.parseColor("#F2EFFD")
    private val PLINE = Color.parseColor("#DCD5F5")
    private val CAP_BLUE = Color.parseColor("#2F6BFF")

    /** Shrinks the text size until [s] fits in [maxW] (never below [min]). */
    private fun shrink(p: Paint, s: String, maxW: Float, size: Float, min: Float = 20f) {
        p.textSize = size
        while (p.measureText(s) > maxW && p.textSize > min) p.textSize -= 1f
    }

    private fun whiteLogo(c: Canvas, x: Float, y: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save()
        c.translate(x, y)
        p.color = Color.WHITE
        c.drawRoundRect(RectF(30f, 0f, 62f, 96f), 8f, 8f, p)
        c.drawRoundRect(RectF(0f, 32f, 92f, 64f), 8f, 8f, p)
        val leaf = Path().apply {
            moveTo(50f, 116f)
            cubicTo(34f, 68f, 72f, 30f, 122f, 18f)
            cubicTo(134f, 68f, 108f, 106f, 50f, 116f)
            close()
        }
        p.color = Color.argb(70, 255, 255, 255)
        c.drawPath(leaf, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.color = Color.WHITE
        c.drawPath(leaf, p)
        c.drawLine(56f, 108f, 108f, 36f, p)
        c.restore()
    }

    private fun cartIcon(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.09f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        c.drawPath(Path().apply {
            moveTo(x, y + s * 0.12f); lineTo(x + s * 0.2f, y + s * 0.12f); lineTo(x + s * 0.34f, y + s * 0.62f)
            lineTo(x + s * 0.85f, y + s * 0.62f); lineTo(x + s * 0.95f, y + s * 0.25f); lineTo(x + s * 0.24f, y + s * 0.25f)
        }, p)
        p.style = Paint.Style.FILL
        c.drawCircle(x + s * 0.42f, y + s * 0.84f, s * 0.08f, p)
        c.drawCircle(x + s * 0.78f, y + s * 0.84f, s * 0.08f, p)
    }

    private fun tagIcon(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.save()
        c.rotate(-40f, x + s / 2, y + s / 2)
        c.drawRoundRect(RectF(x + s * 0.12f, y + s * 0.2f, x + s * 0.92f, y + s * 0.8f), s * 0.14f, s * 0.14f, p)
        p.color = P1
        c.drawCircle(x + s * 0.3f, y + s * 0.5f, s * 0.07f, p)
        c.restore()
    }

    private fun cubeIcon(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawPath(Path().apply {
            moveTo(x + s * 0.5f, y + s * 0.04f); lineTo(x + s * 0.94f, y + s * 0.28f); lineTo(x + s * 0.94f, y + s * 0.74f)
            lineTo(x + s * 0.5f, y + s * 0.98f); lineTo(x + s * 0.06f, y + s * 0.74f); lineTo(x + s * 0.06f, y + s * 0.28f); close()
        }, p)
        p.color = P1
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.06f
        c.drawLine(x + s * 0.06f, y + s * 0.28f, x + s * 0.5f, y + s * 0.52f, p)
        c.drawLine(x + s * 0.94f, y + s * 0.28f, x + s * 0.5f, y + s * 0.52f, p)
        c.drawLine(x + s * 0.5f, y + s * 0.52f, x + s * 0.5f, y + s * 0.98f, p)
    }

    private fun bagIcon(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        c.drawRoundRect(RectF(x + s * 0.3f, y, x + s * 0.7f, y + s * 0.2f), s * 0.08f, s * 0.08f, p)
        c.drawOval(RectF(x + s * 0.05f, y + s * 0.15f, x + s * 0.95f, y + s * 1.0f), p)
        p.color = P1
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = s * 0.5f
        c.drawText("\$", x + s * 0.5f, y + s * 0.75f, p)
    }

    private fun coinStack(c: Canvas, x: Float, y: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0..2) {
            val top = y + s * (0.55f - i * 0.22f)
            p.color = Color.parseColor("#E8A800")
            c.drawOval(RectF(x, top + s * 0.1f, x + s, top + s * 0.4f), p)
            p.color = Color.parseColor("#FFD043")
            c.drawOval(RectF(x, top, x + s, top + s * 0.3f), p)
        }
    }

    /** Invoice picture: purple header with logo, date and capsules, an Item/Rate/Qty/Total table and the Grand Total bar. */
    fun render(items: List<Product>, time: Long): Bitmap {
        val w = 1000
        val x0 = 36f
        val x1 = 964f
        val cRate = 400f
        val cQty = 575f
        val cTotal = 725f
        val tableTop = 292f
        val headH = 80f
        val rowH = 54f
        val rows = maxOf(items.size, 1)
        val tableEnd = tableTop + headH + rowH * rows
        val barTop = tableEnd + 30f
        val barH = 124f
        val h = (barTop + barH + 40f).toInt()
        val wf = w.toFloat()

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#F3F0FD"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // ---- white card
        val card = Path().apply { addRoundRect(RectF(8f, 8f, wf - 8f, h - 8f), 40f, 40f, Path.Direction.CW) }
        p.color = Color.WHITE
        c.drawPath(card, p)
        c.save()
        c.clipPath(card)

        // ---- purple header with a curved bottom edge
        p.shader = LinearGradient(0f, 0f, wf, 240f, P1, P2, Shader.TileMode.CLAMP)
        c.drawPath(Path().apply {
            moveTo(0f, 0f); lineTo(wf, 0f); lineTo(wf, 160f)
            quadTo(wf * 0.62f, 300f, 0f, 236f); close()
        }, p)
        p.shader = null
        p.color = Color.argb(55, 255, 255, 255)
        c.drawCircle(wf - 150f, 108f, 135f, p)
        capsule(c, wf - 175f, 118f, 230f, 84f, -38f, CAP_BLUE, Color.WHITE)
        capsule(c, wf - 120f, 112f, 230f, 84f, 38f, Color.WHITE, CAP_BLUE)
        c.restore()

        // ---- logo, title, date pill
        whiteLogo(c, 42f, 40f)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.color = Color.WHITE
        p.textSize = 80f
        p.letterSpacing = 0.04f
        p.textAlign = Paint.Align.LEFT
        c.drawText("INVOICE", 200f, 120f, p)
        p.letterSpacing = 0f
        p.color = Color.argb(110, 22, 8, 80)
        c.drawRoundRect(RectF(200f, 150f, 520f, 214f), 22f, 22f, p)
        calendarIcon(c, 220f, 166f, 34f, Color.WHITE, Color.parseColor("#4527B0"))
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        p.color = Color.WHITE
        val dateText = "Date: " + formatDay(time)
        shrink(p, dateText, 235f, 30f)
        c.drawText(dateText, 266f, 192f + p.textSize * 0.35f, p)

        // ---- table: rows
        for (i in 0 until rows) {
            val top = tableTop + headH + rowH * i
            p.color = if (i % 2 == 1) PALT else Color.WHITE
            c.drawRect(x0, top, x1, top + rowH, p)
            if (i > 0) {
                p.color = PLINE
                c.drawRect(x0, top - 1f, x1, top + 1f, p)
            }
        }
        // header (rounded at the top only)
        c.save()
        c.clipRect(x0, tableTop, x1, tableTop + headH)
        p.shader = LinearGradient(x0, 0f, x1, 0f, P1, P2, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(x0, tableTop, x1, tableTop + headH + 40f), 26f, 26f, p)
        p.shader = null
        c.restore()
        // grid lines
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f }
        for (x in floatArrayOf(cRate, cQty, cTotal)) {
            grid.color = Color.argb(90, 255, 255, 255)
            c.drawLine(x, tableTop + 8f, x, tableTop + headH - 8f, grid)
            grid.color = PLINE
            c.drawLine(x, tableTop + headH, x, tableEnd, grid)
        }
        // outer border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = P1
        c.drawRoundRect(RectF(x0, tableTop, x1, tableEnd), 26f, 26f, p)
        p.style = Paint.Style.FILL

        // header: icon + text, centred in each column (Item starts at the left)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.color = Color.WHITE
        p.textSize = 34f
        p.textAlign = Paint.Align.LEFT
        val hy = tableTop + (headH - 36f) / 2
        val hb = tableTop + headH / 2 + 12f
        val isz = 36f
        val gap = 12f
        fun head(icon: (Canvas, Float, Float, Float) -> Unit, text: String, startX: Float) {
            icon(c, startX, hy, isz)
            c.drawText(text, startX + isz + gap, hb, p)
        }
        fun centred(icon: (Canvas, Float, Float, Float) -> Unit, text: String, l: Float, r: Float) {
            val gw = isz + gap + p.measureText(text)
            head(icon, text, (l + r) / 2 - gw / 2)
        }
        head(this::cartIcon, "Item", x0 + 26f)
        centred(this::tagIcon, "Rate", cRate, cQty)
        centred(this::cubeIcon, "Qty", cQty, cTotal)
        centred(this::bagIcon, "Total", cTotal, x1)

        // rows: text
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        if (items.isEmpty()) {
            p.textAlign = Paint.Align.CENTER
            p.color = Color.parseColor("#757575")
            p.textSize = 34f
            c.drawText("No items selected", (x0 + x1) / 2, tableTop + headH + rowH / 2 + 12f, p)
        }
        items.forEachIndexed { i, it ->
            val base = tableTop + headH + rowH * i + rowH / 2 + 10f
            p.color = Color.parseColor("#1B1B2F")
            p.textAlign = Paint.Align.LEFT
            shrink(p, it.name, cRate - x0 - 44f, 30f)
            c.drawText(fit(it.name, p, cRate - x0 - 44f), x0 + 24f, base, p)
            p.textAlign = Paint.Align.RIGHT
            val rate = money(it.rate)
            shrink(p, rate, cQty - cRate - 36f, 30f)
            c.drawText(rate, cQty - 30f, base, p)
            p.textAlign = Paint.Align.CENTER
            val q = Calc.qtyLabel(it)
            shrink(p, q, cTotal - cQty - 20f, 30f)
            c.drawText(q, (cQty + cTotal) / 2, base, p)
            p.textAlign = Paint.Align.RIGHT
            val t = money(Calc.lineTotal(it))
            shrink(p, t, x1 - cTotal - 40f, 30f)
            c.drawText(t, x1 - 30f, base, p)
        }

        // ---- Grand Total bar: dark bar with coins + label, bright pill with the big amount on the right
        val bar = RectF(x0, barTop, x1, barTop + barH)
        p.shader = LinearGradient(x0, 0f, x1, 0f, PDARK, Color.parseColor("#4325A8"), Shader.TileMode.CLAMP)
        c.drawRoundRect(bar, 46f, 46f, p)
        p.shader = null
        coinStack(c, x0 + 30f, barTop + 30f, 64f)
        val amount = money(items.sumOf { Calc.lineTotal(it) })
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textAlign = Paint.Align.LEFT
        p.color = Color.WHITE
        p.textSize = 38f
        val labelX = x0 + 116f
        val labelEnd = labelX + p.measureText("Grand Total:")
        c.drawText("Grand Total:", labelX, barTop + barH / 2 + 13f, p)
        val pillL = maxOf(labelEnd + 30f, x0 + (x1 - x0) * 0.42f)
        val pill = RectF(pillL, barTop + 12f, x1 - 12f, barTop + barH - 12f)
        p.shader = LinearGradient(pill.left, 0f, pill.right, 0f, Color.parseColor("#5A38D6"), P2, Shader.TileMode.CLAMP)
        c.drawRoundRect(pill, 38f, 38f, p)
        p.shader = null
        shrink(p, amount, pill.width() - 50f, 66f)
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        c.drawText(amount, (pill.left + pill.right) / 2, barTop + barH / 2 + p.textSize * 0.35f, p)
        return bmp
    }

    /** Folder that holds the saved history PNGs. */
    fun dir(ctx: Context): File = File(ctx.filesDir, "invoices").apply { mkdirs() }

    private fun metaFile(png: File) = File(png.parentFile, png.nameWithoutExtension + ".json")

    // Each saved PNG has a small .json next to it so the date can be updated later.
    private fun writeMeta(png: File, items: List<Product>, time: Long) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("n", it.name).put("r", it.rate).put("q", it.quantity).put("u", it.soldUnit))
        }
        metaFile(png).writeText(JSONObject().put("time", time).put("items", arr).toString())
    }

    private fun readMeta(png: File): Pair<Long, List<Product>>? {
        val f = metaFile(png)
        if (!f.exists()) return null
        return try {
            val o = JSONObject(f.readText())
            val arr = o.getJSONArray("items")
            val list = (0 until arr.length()).map {
                val x = arr.getJSONObject(it)
                Product(
                    profileId = 0, name = x.getString("n"), rate = x.getDouble("r"),
                    soldUnit = x.getString("u"), quantity = x.getInt("q")
                )
            }
            o.getLong("time") to list
        } catch (e: Exception) {
            null
        }
    }

    /** Re-renders a saved invoice with a new date. Returns false for invoices without saved data. */
    fun updateDate(png: File, time: Long): Boolean {
        val meta = readMeta(png) ?: return false
        FileOutputStream(png).use { render(meta.second, time).compress(Bitmap.CompressFormat.PNG, 100, it) }
        writeMeta(png, meta.second, time)
        png.setLastModified(System.currentTimeMillis())
        return true
    }

    fun deleteInvoice(png: File) {
        png.delete()
        metaFile(png).delete()
    }

    /** Saves Invoice_yyyyMMdd_HHmmss.png (or overwrites the latest one) in the history folder. */
    fun savePng(ctx: Context, items: List<Product>, overwriteLatest: Boolean = false): File {
        val latest = if (overwriteLatest) {
            dir(ctx).listFiles()?.filter { it.extension.equals("png", true) }?.maxByOrNull { it.lastModified() }
        } else null
        val now = System.currentTimeMillis()
        val f = latest ?: File(
            dir(ctx),
            "Invoice_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now)) + ".png"
        )
        FileOutputStream(f).use { render(items, now).compress(Bitmap.CompressFormat.PNG, 100, it) }
        writeMeta(f, items, now)
        f.setLastModified(now)
        if (latest == null) {
            try { copyToGallery(ctx, f) } catch (e: Exception) { /* history copy is what matters */ }
        }
        return f
    }

    /** Copies a PNG into Pictures/SampleCount (Android 10+; no permission needed). */
    fun copyToGallery(ctx: Context, f: File): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SampleCount")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        ctx.contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } } ?: return false
        return true
    }

    fun shareFile(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Share invoice"))
    }

    fun share(ctx: Context, items: List<Product>) {
        val bmp = render(items, System.currentTimeMillis())
        val dir = File(ctx.cacheDir, "invoices").apply { mkdirs() }
        val f = File(dir, "invoice.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Share invoice"))
    }
}
