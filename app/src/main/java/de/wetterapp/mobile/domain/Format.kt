package de.wetterapp.mobile.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Einheitenumrechnung und deutsche Formatierung. Intern: °C, km/h, mm, cm, hPa. */
class Units(
    val temp: TempUnit = TempUnit.CELSIUS,
    val wind: WindUnit = WindUnit.KMH,
    val precip: PrecipUnit = PrecipUnit.MM,
    val snow: SnowUnit = SnowUnit.CM,
) {
    fun tempValue(c: Double): Double = if (temp == TempUnit.FAHRENHEIT) c * 9.0 / 5.0 + 32.0 else c

    /** Ganze Grad, ±0,5 wird vom Nullpunkt weg gerundet (3,5 → 4, −1,5 → −2). */
    fun tempInt(c: Double): Int = roundHalfAway(tempValue(c))

    /** Aktuelle Temperatur ohne Nachkommastelle: "4°C", "-2°C". */
    fun tempPrecise(c: Double?): String {
        if (c == null) return "–"
        return "${tempInt(c)}${temp.symbol}"
    }

    /** "-1°" ohne Vorzeichen-Plus. */
    fun tempShort(c: Double?): String {
        if (c == null) return "–"
        return "${tempInt(c)}°"
    }

    /** "+2°" / "-4°" / "0°" (Vorzeichen wie in der Vorlage). */
    fun tempSigned(c: Double?): String {
        if (c == null) return "–"
        val v = tempInt(c)
        return when {
            v > 0 -> "+$v°"
            v < 0 -> "$v°"
            else -> "0°"
        }
    }

    /** "+2°C" */
    fun tempSignedUnit(c: Double?): String {
        if (c == null) return "–"
        val v = tempInt(c)
        val sign = if (v > 0) "+" else ""
        return "$sign$v${temp.symbol}"
    }

    fun windValue(kmh: Double): Double = when (wind) {
        WindUnit.KMH -> kmh
        WindUnit.MS -> kmh / 3.6
        WindUnit.KNOTS -> kmh / 1.852
    }

    fun windSpeed(kmh: Double?): String {
        if (kmh == null) return "–"
        val v = windValue(kmh)
        val s = if (wind == WindUnit.MS) String.format(Locale.GERMANY, "%.1f", v) else v.roundToInt().toString()
        return "$s ${wind.symbol}"
    }

    fun precipitation(mm: Double?): String {
        if (mm == null) return "–"
        return if (precip == PrecipUnit.INCH) String.format(Locale.GERMANY, "%.2f in", mm / 25.4)
        else String.format(Locale.GERMANY, "%.1f mm", mm)
    }

    fun snowCm(cm: Double?, signed: Boolean = false): String {
        if (cm == null) return "–"
        return if (snow == SnowUnit.INCH) {
            val v = cm / 2.54
            val txt = String.format(Locale.GERMANY, "%.1f in", v)
            if (signed && v >= 0.05) "+$txt" else txt
        } else {
            // Vorzeichen nur, wenn nach dem Runden wirklich Neuschnee bleibt (kein „+0 cm“)
            val v = Units.roundHalfAway(cm)
            if (signed && v > 0) "+$v cm" else "$v cm"
        }
    }

    fun snowValueOnly(cm: Double?): String {
        if (cm == null) return "–"
        return if (snow == SnowUnit.INCH) String.format(Locale.GERMANY, "%.1f", cm / 2.54) else cm.roundToInt().toString()
    }

    companion object {
        fun from(s: AppSettings) = Units(s.tempUnit, s.windUnit, s.precipUnit, s.snowUnit)

        fun roundHalfAway(v: Double): Int {
            val r = kotlin.math.floor(abs(v) + 0.5).toInt()
            return if (v < 0 && r != 0) -r else r
        }
    }
}

object Fmt {
    val locale: Locale = Locale.GERMANY
    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)
    private val dayMonth = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMANY)
    private val fullDate = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMANY)
    private val dateTime = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale.GERMANY)
    private val dateTimeShort = DateTimeFormatter.ofPattern("EE, d. MMM, HH:mm", Locale.GERMANY)

    fun zone(tz: String?): ZoneId = try {
        if (tz.isNullOrBlank()) ZoneId.systemDefault() else ZoneId.of(tz)
    } catch (_: Exception) {
        ZoneId.systemDefault()
    }

    fun time(ms: Long?, tz: String?): String = ms?.let { hm.format(Instant.ofEpochMilli(it).atZone(zone(tz))) } ?: "–"
    fun dayMonth(date: String): String = runCatching { dayMonth.format(LocalDate.parse(date)) }.getOrDefault(date)
    fun fullDate(date: String): String = runCatching { fullDate.format(LocalDate.parse(date)) }.getOrDefault(date)
    fun dateTime(ms: Long?, tz: String?): String = ms?.let { dateTime.format(Instant.ofEpochMilli(it).atZone(zone(tz))) } ?: "–"
    fun dateTimeShort(ms: Long?, tz: String?): String = ms?.let { dateTimeShort.format(Instant.ofEpochMilli(it).atZone(zone(tz))) } ?: "–"

    /** "Heute", "Fr", "Sa" … wie in der 7-Tage-Liste der Vorlage. */
    fun weekdayShort(date: String, tz: String?): String {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
        val today = LocalDate.now(zone(tz))
        return when (d) {
            today -> "Heute"
            else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.GERMANY).removeSuffix(".")
        }
    }

    fun weekdayLong(date: String, tz: String?): String {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
        val today = LocalDate.now(zone(tz))
        return when (d) {
            today -> "Heute"
            today.plusDays(1) -> "Morgen"
            else -> d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.GERMANY)
        }
    }

    /** "vor 2 Min." */
    fun relative(ms: Long?, now: Long = System.currentTimeMillis()): String {
        if (ms == null) return "nie"
        val diff = (now - ms).coerceAtLeast(0) / 1000
        return when {
            diff < 60 -> "gerade eben"
            diff < 3600 -> "vor ${diff / 60} Min."
            diff < 86400 -> "vor ${diff / 3600} Std."
            else -> "vor ${diff / 86400} Tg."
        }
    }

    fun duration(seconds: Double?): String {
        if (seconds == null) return "–"
        val total = (seconds / 60).roundToInt()
        return "${total / 60} Std. ${total % 60} Min."
    }

    fun number(v: Double?, decimals: Int = 0): String =
        if (v == null) "–" else String.format(Locale.GERMANY, "%.${decimals}f", v)

    fun percent(v: Double?): String = if (v == null) "–" else "${v.roundToInt()}%"

    fun signed(v: Int): String = if (v > 0) "+$v" else v.toString()

    fun absInt(v: Double): Int = abs(v).roundToInt()
}
