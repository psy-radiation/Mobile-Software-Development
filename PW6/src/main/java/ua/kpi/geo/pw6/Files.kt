package ua.kpi.geo.pw6

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun formatted(time: Long): String = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))

class Archive(private val context: Context) {
    private val folder = context.filesDir.resolve("reports").apply { mkdirs() }
    private val json = AtomicFile(context.filesDir.resolve("energy.json"))
    private val table = AtomicFile(context.filesDir.resolve("energy.csv"))

    // JSON є основним журналом. CSV можна перечитати окремо.
    fun read(fromCsv: Boolean = false): List<Sample> {
        if (fromCsv) return parseCsv(table.readFully().decodeToString())
        if (!json.baseFile.exists()) return emptyList()
        val array = JSONArray(json.readFully().decodeToString())
        return List(array.length()) {
            val row = array.getJSONObject(it)
            Sample(row.getLong("time").also { t -> require(t >= 0) }, requireNotNull(parseEnergy(row.getString("energy"))))
        }
    }

    private fun write(file: AtomicFile, text: String) {
        val out = file.startWrite()
        try {
            out.write(text.encodeToByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    fun add(value: Double) {
        val data = read() + Sample(System.currentTimeMillis(), value)
        val array = JSONArray()
        data.forEach { array.put(JSONObject().put("time", it.time).put("energy", it.energy)) }
        write(table, csv(data))
        write(json, array.toString())
    }

    fun files() = folder.listFiles().orEmpty().filter { it.isFile }.sortedByDescending { it.lastModified() }

    // Системний вибір надає доступ лише до вибраного URI. Перевіряємо копію до публікації.
    fun attach(uri: Uri) {
        val resolver = context.contentResolver
        val ext = when (resolver.getType(uri)) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "application/pdf" -> "pdf"
            else -> error("Формат не підтримується")
        }
        val temp = File.createTempFile("geo", ".tmp", context.cacheDir)
        try {
            requireNotNull(resolver.openInputStream(uri)).use { input ->
                temp.outputStream().use { output ->
                    val bytes = ByteArray(8192)
                    while (true) {
                        val n = input.read(bytes)
                        if (n < 0) break
                        require(temp.length() + n <= 20_000_000)
                        output.write(bytes, 0, n)
                    }
                }
            }
            if (ext == "pdf") {
                PdfRenderer(ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)).use { require(it.pageCount > 0) }
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temp.path, options)
                require(options.outWidth > 0 && options.outHeight > 0)
            }
            check(temp.renameTo(folder.resolve("GT07_${System.currentTimeMillis()}.$ext")))
        } finally { temp.delete() }
    }

    // До 24 вимірів на аркуші. Довжина стовпчика пропорційна споживанню.
    fun report(data: List<Sample>) {
        require(data.isNotEmpty())
        val max = data.maxOf { it.energy }.coerceAtLeast(1.0)
        val pdf = PdfDocument()
        try {
            data.chunked(24).forEachIndexed { index, rows ->
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
                val canvas = page.canvas
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.textSize = 21f
                canvas.drawText("ГеоТепло. Блок GT-07", 42f, 55f, paint)
                paint.textSize = 13f
                canvas.drawText("Споживання насосів за годинні інтервали. Усього %.2f кВт·год".format(data.sumOf { it.energy }), 42f, 87f, paint)
                canvas.drawText("Час внесення              кВт·год              Частка від максимуму", 42f, 120f, paint)
                rows.forEachIndexed { i, sample ->
                    val y = 151f + i * 26f
                    paint.color = Color.BLACK
                    canvas.drawText(formatted(sample.time), 42f, y, paint)
                    canvas.drawText("%.2f".format(sample.energy), 192f, y, paint)
                    paint.color = Color.rgb(7,91,80)
                    canvas.drawRect(282f,y-10,282f+260f*(sample.energy/max).toFloat(),y+1,paint)
                }
                paint.color = Color.BLACK
                canvas.drawText("Сторінка ${index+1}", 42f, 806f, paint)
                pdf.finishPage(page)
            }
            folder.resolve("Звіт_GT07.pdf").outputStream().use { pdf.writeTo(it) }
        } finally { pdf.close() }
    }
}

