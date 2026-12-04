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

    private fun calendarIcon(c: Canvas, x: Float, y: Float, size: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = NAVY
        val box = RectF(x, y + size * 0.12f, x + size, y + size)
        c.drawRoundRect(box, size * 0.14f, size * 0.14f, p)
        p.color = Color.WHITE
        c.drawRect(x + size * 0.1f, y + size * 0.42f, x + size * 0.9f, y + size * 0.9f, p)
        p.color = NAVY
        for (row in 0..1) for (col in 0..3) {
            c.drawRect(
                x + size * (0.18f + col * 0.2f), y + size * (0.5f + row * 0.2f),
                x + size * (0.28f + col * 0.2f), y + size * (0.58f + row * 0.2f), p
            )
        }
        c.drawRect(x + size * 0.25f, y, x + size * 0.33f, y + size * 0.26f, p)
        c.drawRect(x + size * 0.67f, y, x + size * 0.75f, y + size * 0.26f, p)
    }

    /** Invoice picture: logo and title, date, a navy table (Item / Rate / Qty / Total) and the Grand Total. */
    fun render(items: List<Product>, time: Long): Bitmap {
        val full = renderFull(items, time)
        // Very long lists: keep the picture within what phones can draw, scaled evenly so nothing is cut off.
        val maxH = 12000
        if (full.height <= maxH) return full
        val scale = maxH.toFloat() / full.height
        val scaled = Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), maxH, true)
        full.recycle()
        return scaled
    }

    private fun renderFull(items: List<Product>, time: Long): Bitmap {
        val w = 1000
        val x0 = 30f
        val x1 = 970f
        val cRate = 380f
        val cQty = 570f
        val cTotal = 740f
        val tableTop = 350f
        val headH = 70f
        val rowH = 62f
        val rows = maxOf(items.size, 1)
        val tableEnd = tableTop + headH + rowH * rows
        val barTop = tableEnd + 26f
        val barH = 96f
        val h = (barTop + barH + 40f).toInt()

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat()

        // ---- decoration on the right: light panel, bold diagonal stripes, wave, capsules and tablets
        p.shader = LinearGradient(wf - 450f, 0f, wf, 330f, Color.parseColor("#F4F9FF"), Color.parseColor("#CFE4FF"), Shader.TileMode.CLAMP)
        c.drawPath(Path().apply {
            moveTo(wf - 330f, 0f); lineTo(wf, 0f); lineTo(wf, 300f)
            quadTo(wf - 260f, 250f, wf - 450f, 312f); close()
        }, p)
        p.shader = null
        p.color = BLUE
        c.drawPath(Path().apply {
            moveTo(wf - 330f, 0f); lineTo(wf - 245f, 0f); lineTo(wf - 365f, 312f); lineTo(wf - 450f, 312f); close()
        }, p)
        p.color = Color.parseColor("#7DB6FF")
        c.drawPath(Path().apply {
            moveTo(wf - 232f, 0f); lineTo(wf - 212f, 0f); lineTo(wf - 332f, 312f); lineTo(wf - 352f, 312f); close()
        }, p)
        p.color = Color.argb(150, 125, 182, 255)
        c.drawPath(Path().apply {
            moveTo(wf - 450f, 312f); quadTo(wf - 290f, 268f, wf, 305f); lineTo(wf, 335f); lineTo(wf - 450f, 335f); close()
        }, p)
        p.color = Color.parseColor("#DCEBFF")
        c.drawCircle(wf - 70f, 40f, 70f, p)
        capsule(c, wf - 150f, 155f, 230f, 84f, -25f, BLUE, Color.WHITE)
        capsule(c, wf - 85f, 62f, 200f, 74f, 15f, BLUE, Color.WHITE)
        tablet(c, wf - 215f, 252f, 50f)
        tablet(c, wf - 85f, 238f, 42f)

        // ---- logo, title, date
        logo(c, 40f, 45f)
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.color = NAVY
        p.textSize = 86f
        p.letterSpacing = 0.03f
        p.textAlign = Paint.Align.LEFT
        c.drawText("INVOICE", 195f, 135f, p)
        p.letterSpacing = 0f
        p.shader = LinearGradient(40f, 0f, 560f, 0f, BLUE, Color.parseColor("#001F57D6"), Shader.TileMode.CLAMP)
        p.strokeWidth = 4f
        c.drawLine(40f, 205f, 560f, 205f, p)
        p.shader = null
        calendarIcon(c, 40f, 235f, 44f)
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        p.color = Color.parseColor("#1A1A1A")
        p.textSize = 36f
        c.drawText("Date: " + formatDay(time), 105f, 270f, p)

        // ---- table: row stripes
        for (i in 0 until rows) {
            val top = tableTop + headH + rowH * i
            p.color = if (i % 2 == 1) ROW_ALT else Color.WHITE
            c.drawRect(x0, top, x1, top + rowH, p)
        }
        // header (rounded at the top only)
        c.save()
        c.clipRect(x0, tableTop, x1, tableTop + headH)
        p.color = NAVY
        c.drawRoundRect(RectF(x0, tableTop, x1, tableTop + headH + 30f), 18f, 18f, p)
        c.restore()
        // grid lines
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f }
        for (x in floatArrayOf(cRate, cQty, cTotal)) {
            grid.color = Color.argb(90, 255, 255, 255)
            c.drawLine(x, tableTop, x, tableTop + headH, grid)
            grid.color = GRID
            c.drawLine(x, tableTop + headH, x, tableEnd, grid)
        }
        // outer border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.color = NAVY
        c.drawRoundRect(RectF(x0, tableTop, x1, tableEnd), 18f, 18f, p)
        p.style = Paint.Style.FILL

        // header text
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.color = Color.WHITE
        p.textSize = 38f
        p.textAlign = Paint.Align.LEFT
        c.drawText("Item", x0 + 34f, tableTop + 49f, p)
        p.textAlign = Paint.Align.CENTER
        c.drawText("Rate", (cRate + cQty) / 2, tableTop + 49f, p)
        c.drawText("Qty", (cQty + cTotal) / 2, tableTop + 49f, p)
        c.drawText("Total", (cTotal + x1) / 2, tableTop + 49f, p)

        // rows
        p.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        p.color = Color.parseColor("#1A1A1A")
        p.textSize = 36f
        if (items.isEmpty()) {
            p.textAlign = Paint.Align.CENTER
            p.color = Color.parseColor("#757575")
            c.drawText("No items selected", (x0 + x1) / 2, tableTop + headH + 43f, p)
        }
        items.forEachIndexed { i, it ->
            val base = tableTop + headH + rowH * i + 43f
            p.color = Color.parseColor("#1A1A1A")
            p.textAlign = Paint.Align.LEFT
            c.drawText(fit(it.name, p, cRate - x0 - 50f), x0 + 34f, base, p)
            p.textAlign = Paint.Align.RIGHT
            c.drawText(money(it.rate), cQty - 30f, base, p)
            p.textAlign = Paint.Align.CENTER
            c.drawText(Calc.qtyLabel(it), (cQty + cTotal) / 2, base, p)
            p.textAlign = Paint.Align.RIGHT
            c.drawText(money(Calc.lineTotal(it)), x1 - 30f, base, p)
        }

        // ---- Grand Total bar (slanted on the left, rounded corners); width follows the text so nothing is cut
        val amount = money(items.sumOf { Calc.lineTotal(it) })
        p.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        p.textSize = 58f
        val amountW = p.measureText(amount)
        p.textSize = 46f
        val labelW = p.measureText("Grand Total:")
        val barLeft = maxOf(x0, x1 - 24f - amountW - 22f - labelW - 70f)
        p.color = NAVY
        p.pathEffect = CornerPathEffect(22f)
        c.drawPath(Path().apply {
            moveTo(barLeft + 45f, barTop); lineTo(x1 + 5f, barTop); lineTo(x1 + 5f, barTop + barH); lineTo(barLeft, barTop + barH); close()
        }, p)
        p.pathEffect = null
        p.textAlign = Paint.Align.RIGHT
        p.textSize = 58f
        p.color = Color.parseColor("#FFE94A")
        val textBase = barTop + 66f
        c.drawText(amount, x1 - 24f, textBase, p)
        p.textSize = 46f
        p.color = Color.WHITE
        c.drawText("Grand Total:", x1 - 24f - amountW - 22f, textBase - 2f, p)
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
