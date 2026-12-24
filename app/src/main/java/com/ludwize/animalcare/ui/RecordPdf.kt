package com.ludwize.animalcare.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.FileProvider
import com.ludwize.animalcare.data.Animal
import com.ludwize.animalcare.data.Dates
import com.ludwize.animalcare.data.Db
import com.ludwize.animalcare.data.HealthType
import com.ludwize.animalcare.data.MediaFiles
import com.ludwize.animalcare.data.Money
import com.ludwize.animalcare.data.Sex
import com.ludwize.animalcare.data.TAG
import com.ludwize.animalcare.data.tr
import java.io.File

/**
 * Vet PDF: the same record as "Share as text", laid out on A4 pages, made on the phone with
 * Android's PdfDocument and shared through the system share sheet. Nothing leaves the phone
 * except through the app the user picks.
 */
object RecordPdf {
    private const val W = 595 // A4 in PostScript points
    private const val H = 842
    private const val M = 40f

    fun share(ctx: Context, db: Db, a: Animal) {
        val file = runCatching { build(ctx, db, a) }.onFailure { Log.e(TAG, "pdf failed", it) }.getOrNull() ?: return
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, tr("Karton", "Record", "Historial", "Libretto", "Carnet") + " — ${a.name}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(file.name, uri)
        runCatching {
            ctx.startActivity(Intent.createChooser(send, tr("Podeli PDF", "Share PDF", "Compartir PDF", "Condividi PDF", "Partager le PDF")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }

    fun build(ctx: Context, db: Db, a: Animal): File {
        val dir = File(ctx.cacheDir, "share").apply { deleteRecursively(); mkdirs() }
        val safe = a.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').ifBlank { "record" }
        val out = File(dir, "Sharo-$safe.pdf")
        val doc = PdfDocument()
        val footer = tr("Napravljeno u aplikaciji Sharo", "Made with Sharo", "Hecho con Sharo", "Creato con Sharo", "Créé avec Sharo") + " · ${Dates.fmtDay(Dates.today())} · " +
            tr("podatke je uneo vlasnik, nije medicinski dokument", "entered by the owner, not a medical document", "datos introducidos por el propietario, no es un documento médico", "dati inseriti dal proprietario, non è un documento medico", "données saisies par le propriétaire, pas un document médical")
        val w = Writer(doc, footer)

        // ---- header: photo + name + basics
        val photo = a.photos.firstOrNull()?.let { loadScaled(MediaFiles.photo(it), 220) }
        val top = w.y
        if (photo != null) {
            val box = RectF(M, top, M + 90f, top + 90f)
            w.canvas.drawBitmap(photo, null, fit(photo, box), null)
        }
        val textLeft = if (photo != null) M + 105f else M
        w.y = top
        w.text(a.name, 20f, bold = true, left = textLeft)
        w.text(animalSubtitle(a), 11f, color = GREY, left = textLeft)
        val facts = listOfNotNull(
            if (a.sex != Sex.UNKNOWN) tr("Pol", "Sex", "Sexo", "Sesso", "Sexe") + ": " + a.sex.label + if (a.neutered) tr(", sterilisan/a", ", neutered", ", esterilizado/a", ", sterilizzato/a", ", stérilisé(e)") else "" else null,
            a.birthDay?.let { tr("Rođen/a", "Born", "Nacimiento", "Nascita", "Naissance") + ": ${Dates.fmtDay(it)} (${Dates.age(it)})" },
            a.chip.takeIf { it.isNotBlank() }?.let { tr("Mikročip", "Microchip", "Microchip", "Microchip", "Puce électronique") + ": $it" },
            a.color.takeIf { it.isNotBlank() }?.let { tr("Boja / oznake", "Colour / markings", "Color / marcas", "Colore / segni particolari", "Couleur / signes distinctifs") + ": $it" },
        )
        facts.forEach { w.text(it, 10.5f, left = textLeft) }
        if (photo != null) w.y = maxOf(w.y, top + 98f)
        if (a.notes.isNotBlank()) { w.gap(4f); w.text(tr("Napomena", "Notes", "Notas", "Note", "Remarques") + ": ${a.notes}", 10.5f) }

        // ---- weight
        val health = db.health.filter { it.animalId == a.id }.sortedByDescending { it.day }
        val weights = health.filter { it.weightKg != null }
        if (weights.isNotEmpty()) {
            w.section(tr("Težina", "Weight", "Peso", "Peso", "Poids"))
            w.text(weights.take(6).joinToString("   ") { "${Dates.fmtDay(it.day)}: ${it.weightKg!!.fmt()} kg" }, 10.5f)
        }

        // ---- treatments
        val treatments = db.treatments.filter { it.animalId == a.id && it.active && (it.endDay == null || it.endDay >= Dates.today()) }
        if (treatments.isNotEmpty()) {
            w.section(tr("Aktivne terapije", "Current treatments", "Tratamientos activos", "Terapie in corso", "Traitements en cours"))
            treatments.forEach { t ->
                val line = t.name + (if (t.dose.isNotBlank()) " — ${t.dose}" else "") +
                    " · ${t.repeat.label}, ${t.times.sorted().joinToString { Dates.fmtTime(it) }}" +
                    (t.endDay?.let { " · ${tr("do", "until", "hasta el", "fino al", "jusqu'au")} ${Dates.fmtDay(it)}" } ?: "")
                w.text(line, 10.5f, bold = true)
                if (t.notes.isNotBlank()) w.text(t.notes, 10f, color = GREY, left = M + 10f)
            }
        }

        // ---- upcoming
        val upcoming = health.mapNotNull { h -> h.nextDueDay?.takeIf { it >= Dates.today() }?.let { it to h } }.sortedBy { it.first }
        if (upcoming.isNotEmpty()) {
            w.section(tr("Sledeći termini", "Next due", "Próxima cita", "Prossima scadenza", "Prochaine échéance"))
            upcoming.forEach { (d, h) -> w.text("${Dates.fmtDay(d)} — ${h.type.label}: ${h.title}", 10.5f) }
        }

        // ---- health record
        val records = health.filter { it.type != HealthType.WEIGHT || it.notes.isNotBlank() }
        if (records.isNotEmpty()) {
            w.section(tr("Zdravstveni karton", "Health record", "Historial clínico", "Libretto sanitario", "Carnet de santé"))
            records.forEach { h ->
                w.keepTogether(40f)
                val meta = listOfNotNull(h.vet.takeIf { it.isNotBlank() }, h.weightKg?.let { "${it.fmt()} kg" }, h.cost?.let { "${it.fmt()} ${Money.symbol}" },
                    h.attachments.size.takeIf { it > 0 }?.let { tr("prilozi: $it", "attachments: $it", "adjuntos: $it", "allegati: $it", "pièces jointes : $it") }).joinToString(" · ")
                w.text("${Dates.fmtDay(h.day)}  ${h.type.label}: ${h.title}", 10.5f, bold = true)
                if (meta.isNotBlank()) w.text(meta, 9.5f, color = GREY, left = M + 10f)
                if (h.notes.isNotBlank()) w.text(h.notes, 10f, left = M + 10f)
                w.gap(3f)
            }
        }

        w.finish()
        out.outputStream().use { doc.writeTo(it) }
        doc.close()
        Log.i(TAG, "pdf ok: ${out.name}, ${out.length()} bytes")
        return out
    }

    private const val GREY = 0xFF666666.toInt()

    private class Writer(val doc: PdfDocument, private val footer: String) {
        private var pageNo = 0
        private var page: PdfDocument.Page = newPage()
        var canvas: Canvas = page.canvas
        var y = M

        private fun newPage(): PdfDocument.Page {
            pageNo++
            return doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        }

        private fun drawFooter() {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8f; color = GREY }
            page.canvas.drawText(footer, M, H - 22f, paint)
            page.canvas.drawText("$pageNo", W - M - paint.measureText("$pageNo"), H - 22f, paint)
        }

        // PdfDocument needs each page finished before the next one starts
        private fun breakPage() {
            drawFooter(); doc.finishPage(page)
            page = newPage(); canvas = page.canvas; y = M
        }

        fun keepTogether(h: Float) { if (y + h > H - 50f) breakPage() }

        fun gap(h: Float) { y += h }

        fun section(title: String) {
            keepTogether(50f)
            y += 10f
            val p = Paint().apply { color = 0xFFDDDDDD.toInt(); strokeWidth = 1f }
            canvas.drawLine(M, y, W - M, y, p)
            y += 6f
            text(title.uppercase(), 11f, bold = true, color = 0xFF8A5A00.toInt())
            y += 2f
        }

        fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.BLACK, left: Float = M) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
            val width = (W - M - left).toInt()
            val layout = StaticLayout.Builder.obtain(s, 0, s.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(1.5f, 1f).build()
            var line = 0
            while (line < layout.lineCount) {
                // draw as many lines as fit on this page, then continue on the next one
                var last = line
                while (last < layout.lineCount && y + (layout.getLineBottom(last) - layout.getLineTop(line)) <= H - 50f) last++
                if (last == line) { if (y > M) { breakPage(); continue } else last = line + 1 }
                canvas.save()
                canvas.translate(left, y - layout.getLineTop(line))
                canvas.clipRect(0f, layout.getLineTop(line).toFloat(), width.toFloat(), layout.getLineBottom(last - 1).toFloat())
                layout.draw(canvas)
                canvas.restore()
                y += (layout.getLineBottom(last - 1) - layout.getLineTop(line)).toFloat()
                line = last
                if (line < layout.lineCount) breakPage()
            }
            y += 2f
        }

        fun finish() { drawFooter(); doc.finishPage(page) }
    }

    private fun loadScaled(f: File, max: Int): Bitmap? = runCatching {
        if (!f.exists()) return null
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1
        while (o.outWidth / (s * 2) >= max && o.outHeight / (s * 2) >= max) s *= 2
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
    }.getOrNull()

    /** Center-crop the bitmap into the box. */
    /** The largest rect with the bitmap's aspect ratio that fits in the box, centered. */
    private fun fit(b: Bitmap, box: RectF): RectF = box.let {
        val r = b.width.toFloat() / b.height
        if (r > 1f) RectF(it.left, it.top + (it.height() - it.width() / r) / 2, it.right, it.top + (it.height() + it.width() / r) / 2)
        else RectF(it.left + (it.width() - it.height() * r) / 2, it.top, it.left + (it.width() + it.height() * r) / 2, it.bottom)
    }
}
