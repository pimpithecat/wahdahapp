package world.taqwa.app.schedule

import android.content.ActivityNotFoundException
import android.content.ContentValues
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
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.jetbrains.compose.resources.getString
import world.taqwa.app.hijri.HijriMonthNames
import world.taqwa.app.i18n.UiLanguage
import world.taqwa.app.prayer.PrayerTimesEngine
import world.taqwa.app.prayer.engine.method.IshaRule
import world.taqwa.app.resources.Res
import world.taqwa.app.resources.prayer_asr
import world.taqwa.app.resources.prayer_dhuhr
import world.taqwa.app.resources.prayer_fajr
import world.taqwa.app.resources.prayer_isha
import world.taqwa.app.resources.prayer_maghrib
import world.taqwa.app.resources.prayer_pdf_col_date
import world.taqwa.app.resources.prayer_pdf_col_day
import world.taqwa.app.resources.prayer_pdf_col_gregorian
import world.taqwa.app.resources.prayer_pdf_doc_title
import world.taqwa.app.resources.prayer_pdf_failed
import world.taqwa.app.resources.prayer_pdf_file_prefix
import world.taqwa.app.resources.prayer_pdf_month_label
import world.taqwa.app.resources.prayer_pdf_no_viewer
import world.taqwa.app.resources.prayer_pdf_saved
import world.taqwa.app.resources.prayer_pdf_unsupported
import world.taqwa.app.resources.prayer_sunrise
import world.taqwa.app.resources.wahdah_logo
import world.taqwa.app.settings.appContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.min
import kotlin.math.round

/** Every word the page prints, read once from the app's own translations. */
private class PdfStrings(
    val title: String,
    val date: String,
    val day: String,
    val gregorian: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String,
    val filePrefix: String,
    val monthLabel: String,
)

actual object SchedulePdfExporter {
    actual val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    actual suspend fun export(request: SchedulePdfRequest): Boolean {
        if (!isSupported) {
            toast(Res.string.prayer_pdf_unsupported)
            return false
        }
        val context = appContext
        // Read once, before the render: getString is suspend, and the page's words must agree
        // with the interface language the toast and the file name use.
        val strings = PdfStrings(
            title = getString(Res.string.prayer_pdf_doc_title),
            date = getString(Res.string.prayer_pdf_col_date),
            day = getString(Res.string.prayer_pdf_col_day),
            gregorian = getString(Res.string.prayer_pdf_col_gregorian),
            fajr = getString(Res.string.prayer_fajr),
            sunrise = getString(Res.string.prayer_sunrise),
            dhuhr = getString(Res.string.prayer_dhuhr),
            asr = getString(Res.string.prayer_asr),
            maghrib = getString(Res.string.prayer_maghrib),
            isha = getString(Res.string.prayer_isha),
            filePrefix = getString(Res.string.prayer_pdf_file_prefix),
            monthLabel = getString(Res.string.prayer_pdf_month_label),
        )
        val language = Locale.getDefault()
        val fileName = fileNameOf(request, strings.filePrefix, language)
        val uri = try {
            val bytes = withContext(Dispatchers.IO) { renderPdf(request, strings, language) }
            withContext(Dispatchers.IO) { saveToDownloads(context, bytes, fileName) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A full disk, a revoked storage permission and a failed render all land here. The
            // coroutine that started the export must not be the thing that takes the app down.
            toast(Res.string.prayer_pdf_failed)
            return false
        }
        toast(Res.string.prayer_pdf_saved, fileName)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(view)
        } catch (_: ActivityNotFoundException) {
            toast(Res.string.prayer_pdf_no_viewer)
        }
        return true
    }

    private suspend fun toast(resource: StringResource, vararg args: Any) {
        Toast.makeText(appContext, getString(resource, *args), Toast.LENGTH_LONG).show()
    }

    private fun fileNameOf(request: SchedulePdfRequest, prefix: String, language: Locale): String {
        val span = HijriMonth.spanFor(
            request.referenceDate,
            request.settings.hijriOffsetDays,
            request.monthOffset,
        )
        val month = HijriMonthNames.of(span.month, UiLanguage.of(language.toLanguageTag()))
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "Hijri" }
        return "$prefix-${fileSafe(request.cityName)}-$month-${span.year}H.pdf"
    }

    private fun fileSafe(value: String): String =
        value.trim().replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').ifBlank { "Lokasi" }

    private suspend fun renderPdf(request: SchedulePdfRequest, strings: PdfStrings, language: Locale): ByteArray {
        val zone = TimeZone.of(request.location.timeZoneId)
        val span = HijriMonth.spanFor(
            request.referenceDate,
            request.settings.hijriOffsetDays,
            request.monthOffset,
        )
        val hijriMonth = HijriMonthNames.of(span.month, UiLanguage.of(language.toLanguageTag()))
        val monthTitle = String.format(language, strings.monthLabel, hijriMonth, span.year.toString())
        val locationTitle = locationTitleOf(request, language)

        val engine = PrayerTimesEngine()
        val rows = (0 until span.days).map { index ->
            val date = span.firstGregorian.plus(index, DateTimeUnit.DAY)
            val times = engine.timesFor(request.location, date, request.settings)
            ScheduleRow(
                hijriDay = index + 1,
                date = date,
                friday = date.dayOfWeek == kotlinx.datetime.DayOfWeek.FRIDAY,
                times = listOf(
                    times.time(world.taqwa.app.domain.Prayer.FAJR),
                    times.time(world.taqwa.app.domain.Prayer.SUNRISE),
                    times.time(world.taqwa.app.domain.Prayer.DHUHR),
                    times.time(world.taqwa.app.domain.Prayer.ASR),
                    times.time(world.taqwa.app.domain.Prayer.MAGHRIB),
                    times.time(world.taqwa.app.domain.Prayer.ISHA),
                ).map { instant ->
                    val local = instant.toLocalDateTime(zone)
                    "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
                },
            )
        }

        val method = engine.dayFor(request.location, span.firstGregorian, request.settings).effectiveEntry.method
        val fajrAngle = method?.fajrAngle ?: 17.5
        val ishaAngle = (method?.isha as? IshaRule.Angle)?.degrees ?: 18.0
        val logo = runCatching {
            val bytes = getDrawableResourceBytes(getSystemResourceEnvironment(), Res.drawable.wahdah_logo)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = document.startPage(pageInfo)
        drawPage(page.canvas, monthTitle, locationTitle, rows, request, fajrAngle, ishaAngle, logo, strings, language)
        document.finishPage(page)
        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }

    private data class ScheduleRow(
        val hijriDay: Int,
        val date: kotlinx.datetime.LocalDate,
        val friday: Boolean,
        val times: List<String>,
    )

    private fun drawPage(
        canvas: Canvas,
        monthTitle: String,
        locationTitle: String,
        rows: List<ScheduleRow>,
        request: SchedulePdfRequest,
        fajrAngle: Double,
        ishaAngle: Double,
        logo: Bitmap?,
        strings: PdfStrings,
        language: Locale,
    ) {
        val margin = 28f
        val contentWidth = PAGE_WIDTH - margin * 2
        val tglWidth = 38f
        val hariWidth = 72f
        val masehiWidth = 88f
        val timeWidth = (contentWidth - tglWidth - hariWidth - masehiWidth) / 6f

        canvas.drawColor(Color.WHITE)

        val accent = Color.rgb(0x0E, 0x7C, 0x86)
        val headerFillColor = Color.rgb(0x0E, 0x5A, 0x5A)
        val ink = Color.rgb(0x11, 0x11, 0x11)
        val secondary = Color.rgb(0x6B, 0x72, 0x80)
        val grid = Color.rgb(0xE5, 0xE7, 0xEB)
        val rowAlt = Color.rgb(0xF7, 0xF8, 0xFA)
        val fridayBg = Color.rgb(0xFF, 0xF8, 0xE7)
        val fridayInk = Color.rgb(0xC7, 0x7A, 0x00)

        val titlePaint = textPaint(18f, accent, bold = true).apply { textAlign = Paint.Align.CENTER }
        val monthPaint = textPaint(12f, ink, bold = true).apply { textAlign = Paint.Align.CENTER }
        val locationPaint = textPaint(9.5f, ink, bold = true).apply { textAlign = Paint.Align.CENTER }
        val headerPaint = textPaint(8.5f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        val headerFill = Paint().apply { color = headerFillColor; style = Paint.Style.FILL }
        val gridPaint = Paint().apply {
            color = grid
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            isAntiAlias = true
        }
        val rowFill = Paint().apply { style = Paint.Style.FILL }
        val tglPaint = textPaint(9.5f, ink, bold = true).apply { textAlign = Paint.Align.CENTER }
        val hariPaint = textPaint(8.5f, ink)
        val masehiPaint = textPaint(8.5f, ink).apply { textAlign = Paint.Align.CENTER }
        val timePaint = textPaint(9.5f, ink, bold = true).apply { textAlign = Paint.Align.CENTER }
        val syuruqPaint = textPaint(9.5f, secondary).apply { textAlign = Paint.Align.CENTER }
        val footerPaint = textPaint(7.5f, secondary).apply { textAlign = Paint.Align.CENTER }
        val logoPaint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }

        val centerX = PAGE_WIDTH / 2f
        if (logo != null) {
            val logoHeight = 42f
            val logoWidth = logoHeight * logo.width / logo.height
            val left = centerX - logoWidth / 2f
            canvas.drawBitmap(
                logo,
                null,
                RectF(left, 8f, left + logoWidth, 8f + logoHeight),
                logoPaint,
            )
        }
        canvas.drawText(strings.title.uppercase(language), centerX, 70f, titlePaint)
        canvas.drawText(monthTitle, centerX, 88f, monthPaint)
        canvas.drawText(locationTitle, centerX, 102f, locationPaint)
        canvas.drawLine(margin, 110f, PAGE_WIDTH - margin, 110f, Paint().apply {
            color = accent
            strokeWidth = 1.4f
            isAntiAlias = true
        })

        val tableTop = 120f
        val headerHeight = 22f
        val rowsTop = tableTop + headerHeight
        val footerTop = PAGE_HEIGHT - 36f
        val rowHeight = min(22.3f, (footerTop - 8f - rowsTop) / rows.size)
        val tableBottom = rowsTop + rowHeight * rows.size

        canvas.drawRect(margin, tableTop, PAGE_WIDTH - margin, rowsTop, headerFill)
        val headerMetrics = headerPaint.fontMetrics
        val headerBaseline = tableTop + headerHeight / 2f - (headerMetrics.ascent + headerMetrics.descent) / 2f
        val headers = listOf(
            strings.date,
            strings.day,
            strings.gregorian,
            strings.fajr,
            strings.sunrise,
            strings.dhuhr,
            strings.asr,
            strings.maghrib,
            strings.isha,
        )
        val columnEdges = mutableListOf(margin)
        columnEdges += margin + tglWidth
        columnEdges += margin + tglWidth + hariWidth
        columnEdges += margin + tglWidth + hariWidth + masehiWidth
        for (i in 1..6) columnEdges += margin + tglWidth + hariWidth + masehiWidth + timeWidth * i
        headers.forEachIndexed { index, label ->
            val cx = (columnEdges[index] + columnEdges[index + 1]) / 2f
            canvas.drawText(label, cx, headerBaseline, headerPaint)
        }

        val tglMetrics = tglPaint.fontMetrics
        val hariMetrics = hariPaint.fontMetrics
        val masehiMetrics = masehiPaint.fontMetrics
        val timeMetrics = timePaint.fontMetrics

        rows.forEachIndexed { index, row ->
            val top = rowsTop + rowHeight * index
            val bottom = top + rowHeight
            rowFill.color = when {
                row.friday -> fridayBg
                index % 2 == 1 -> rowAlt
                else -> Color.WHITE
            }
            canvas.drawRect(margin, top, PAGE_WIDTH - margin, bottom, rowFill)
            canvas.drawLine(margin, top, PAGE_WIDTH - margin, top, gridPaint)

            val textColor = if (row.friday) fridayInk else ink
            val tglBaseline = top + rowHeight / 2f - (tglMetrics.ascent + tglMetrics.descent) / 2f
            val hariBaseline = top + rowHeight / 2f - (hariMetrics.ascent + hariMetrics.descent) / 2f
            val masehiBaseline = top + rowHeight / 2f - (masehiMetrics.ascent + masehiMetrics.descent) / 2f
            val timeBaseline = top + rowHeight / 2f - (timeMetrics.ascent + timeMetrics.descent) / 2f

            tglPaint.color = textColor
            hariPaint.color = textColor
            masehiPaint.color = textColor
            timePaint.color = textColor
            syuruqPaint.color = if (row.friday) fridayInk else secondary

            canvas.drawText(row.hijriDay.toString(), (columnEdges[0] + columnEdges[1]) / 2f, tglBaseline, tglPaint)
            canvas.drawText(localizedDayName(row.date, language), columnEdges[1] + 8f, hariBaseline, hariPaint)
            canvas.drawText(gregorianText(row.date), (columnEdges[2] + columnEdges[3]) / 2f, masehiBaseline, masehiPaint)
            row.times.forEachIndexed { timeIndex, value ->
                val cx = (columnEdges[3 + timeIndex] + columnEdges[4 + timeIndex]) / 2f
                val paint = if (timeIndex == 1) syuruqPaint else timePaint
                canvas.drawText(value, cx, timeBaseline, paint)
            }
        }
        canvas.drawLine(margin, tableBottom, PAGE_WIDTH - margin, tableBottom, gridPaint)
        for (x in columnEdges) {
            canvas.drawLine(x, tableTop, x, tableBottom, gridPaint)
        }

        val coordinates = String.format(
            Locale.US,
            "%.4f°, %.4f° | ${strings.fajr} %s° | ${strings.isha} %s°",
            request.location.latitude,
            request.location.longitude,
            formatAngle(fajrAngle),
            formatAngle(ishaAngle),
        )
        canvas.drawText(coordinates, centerX, footerTop + 10f, footerPaint)
        canvas.drawText("salat.markazsunnah.com", centerX, footerTop + 24f, footerPaint)
    }

    private fun locationTitleOf(request: SchedulePdfRequest, language: Locale): String {
        val city = request.cityName.trim()
        val region = request.location.region?.trim()?.takeIf { it.isNotBlank() }
        val country = request.location.countryCode
            ?.takeIf { it.isNotBlank() }
            ?.let { Locale("", it).getDisplayCountry(language) }
            ?.takeIf { it.isNotBlank() }
        val area = when {
            region == null -> country
            region.equals(city, ignoreCase = true) -> country
            // The region map is the Indonesian almanac's; other languages print the name as the
            // city data carries it rather than a half-translated hybrid.
            language.language == "id" || language.language == "in" -> indonesianRegionName(region)
            else -> region
        }
        return listOf(city, area)
            .filterNotNull()
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .uppercase(language)
    }

    private fun localizedDayName(date: kotlinx.datetime.LocalDate, language: Locale): String =
        java.time.LocalDate.of(date.year, date.month.number, date.day)
            .dayOfWeek
            .getDisplayName(java.time.format.TextStyle.FULL, language)

    private fun gregorianText(date: kotlinx.datetime.LocalDate): String =
        "${date.day.toString().padStart(2, '0')}-" +
            "${date.month.number.toString().padStart(2, '0')}-" +
            date.year.toString().padStart(4, '0')

    private fun formatAngle(value: Double): String {
        val rounded = round(value * 10) / 10
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.US, "%.1f", rounded)
    }

    private fun indonesianRegionName(region: String): String = INDONESIAN_REGIONS[region] ?: region

    private fun textPaint(size: Float, color: Int, bold: Boolean = false): Paint = Paint().apply {
        isAntiAlias = true
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun saveToDownloads(context: Context, bytes: ByteArray, fileName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Tidak dapat membuat file di Downloads")
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: error("Tidak dapat menulis file PDF")
        val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
        return uri
    }

    private val INDONESIAN_REGIONS = mapOf(
        "Aceh" to "Aceh",
        "North Sumatra" to "Sumatera Utara",
        "West Sumatra" to "Sumatera Barat",
        "Riau" to "Riau",
        "Riau Islands" to "Kepulauan Riau",
        "Jambi" to "Jambi",
        "South Sumatra" to "Sumatera Selatan",
        "Bangka Belitung Islands" to "Kepulauan Bangka Belitung",
        "Bengkulu" to "Bengkulu",
        "Lampung" to "Lampung",
        "Banten" to "Banten",
        "Jakarta" to "DKI Jakarta",
        "Special Capital Region of Jakarta" to "DKI Jakarta",
        "West Java" to "Jawa Barat",
        "Central Java" to "Jawa Tengah",
        "Special Region of Yogyakarta" to "DI Yogyakarta",
        "Yogyakarta" to "DI Yogyakarta",
        "East Java" to "Jawa Timur",
        "Bali" to "Bali",
        "West Nusa Tenggara" to "Nusa Tenggara Barat",
        "East Nusa Tenggara" to "Nusa Tenggara Timur",
        "West Kalimantan" to "Kalimantan Barat",
        "Central Kalimantan" to "Kalimantan Tengah",
        "South Kalimantan" to "Kalimantan Selatan",
        "East Kalimantan" to "Kalimantan Timur",
        "North Kalimantan" to "Kalimantan Utara",
        "North Sulawesi" to "Sulawesi Utara",
        "Gorontalo" to "Gorontalo",
        "Central Sulawesi" to "Sulawesi Tengah",
        "West Sulawesi" to "Sulawesi Barat",
        "South Sulawesi" to "Sulawesi Selatan",
        "Southeast Sulawesi" to "Sulawesi Tenggara",
        "Maluku" to "Maluku",
        "North Maluku" to "Maluku Utara",
        "West Papua" to "Papua Barat",
        "Papua" to "Papua",
        "Southwest Papua" to "Papua Barat Daya",
        "Central Papua" to "Papua Tengah",
        "Highland Papua" to "Papua Pegunungan",
        "South Papua" to "Papua Selatan",
    )

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
}
