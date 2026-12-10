package de.wetterapp.mobile.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Lokale Berechnung von Sonnen- und Mondzeiten.
 * Portierung von SunCalc (c) 2011–2015 Vladimir Agafonkin, BSD-2-Clause,
 * basierend auf den Formeln von astronomy.stackexchange / J. Meeus.
 */
object Astronomy {
    private const val RAD = PI / 180.0
    private const val DAY_MS = 86_400_000.0
    private const val J1970 = 2440588.0
    private const val J2000 = 2451545.0
    private const val E = RAD * 23.4397

    private fun toJulian(ms: Long) = ms / DAY_MS - 0.5 + J1970
    private fun fromJulian(j: Double): Long = ((j + 0.5 - J1970) * DAY_MS).toLong()
    private fun toDays(ms: Long) = toJulian(ms) - J2000

    private fun rightAscension(l: Double, b: Double) = atan2(sin(l) * cos(E) - tan(b) * sin(E), cos(l))
    private fun declination(l: Double, b: Double) = asin(sin(b) * cos(E) + cos(b) * sin(E) * sin(l))
    private fun altitude(h: Double, phi: Double, dec: Double) = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h))
    private fun siderealTime(d: Double, lw: Double) = RAD * (280.16 + 360.9856235 * d) - lw
    private fun astroRefraction(h0: Double): Double {
        val h = if (h0 < 0) 0.0 else h0
        return 0.0002967 / tan(h + 0.00312536 / (h + 0.08901179))
    }

    private fun solarMeanAnomaly(d: Double) = RAD * (357.5291 + 0.98560028 * d)
    private fun eclipticLongitude(m: Double): Double {
        val c = RAD * (1.9148 * sin(m) + 0.02 * sin(2 * m) + 0.0003 * sin(3 * m))
        val p = RAD * 102.9372
        return m + c + p + PI
    }

    private data class Coords(val ra: Double, val dec: Double, val dist: Double = 0.0)

    private fun sunCoords(d: Double): Coords {
        val m = solarMeanAnomaly(d)
        val l = eclipticLongitude(m)
        return Coords(rightAscension(l, 0.0), declination(l, 0.0))
    }

    // ---- Sonne ----
    private const val J0 = 0.0009
    private fun julianCycle(d: Double, lw: Double) = Math.round(d - J0 - lw / (2 * PI)).toDouble()
    private fun approxTransit(ht: Double, lw: Double, n: Double) = J0 + (ht + lw) / (2 * PI) + n
    private fun solarTransitJ(ds: Double, m: Double, l: Double) = J2000 + ds + 0.0053 * sin(m) - 0.0069 * sin(2 * l)
    private fun hourAngle(h: Double, phi: Double, d: Double) = acos((sin(h) - sin(phi) * sin(d)) / (cos(phi) * cos(d)))

    data class SunTimes(val sunrise: Long?, val sunset: Long?, val solarNoon: Long, val polarDay: Boolean, val polarNight: Boolean) {
        val daylightMillis: Long?
            get() = when {
                sunrise != null && sunset != null -> sunset - sunrise
                polarDay -> 86_400_000L
                polarNight -> 0L
                else -> null
            }
    }

    /** [dateMs] = beliebiger Zeitpunkt des gewünschten Tages (am besten lokale Mittagszeit). */
    fun sunTimes(dateMs: Long, lat: Double, lon: Double): SunTimes {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(dateMs)
        val n = julianCycle(d, lw)
        val ds = approxTransit(0.0, lw, n)
        val m = solarMeanAnomaly(ds)
        val l = eclipticLongitude(m)
        val dec = declination(l, 0.0)
        val jNoon = solarTransitJ(ds, m, l)
        val h0 = -0.833 * RAD
        val cosH = (sin(h0) - sin(phi) * sin(dec)) / (cos(phi) * cos(dec))
        if (cosH < -1) return SunTimes(null, null, fromJulian(jNoon), polarDay = true, polarNight = false)
        if (cosH > 1) return SunTimes(null, null, fromJulian(jNoon), polarDay = false, polarNight = true)
        val w = hourAngle(h0, phi, dec)
        val a = approxTransit(w, lw, n)
        val jSet = solarTransitJ(a, m, l)
        val jRise = jNoon - (jSet - jNoon)
        return SunTimes(fromJulian(jRise), fromJulian(jSet), fromJulian(jNoon), polarDay = false, polarNight = false)
    }

    // ---- Mond ----
    private fun moonCoords(d: Double): Coords {
        val l = RAD * (218.316 + 13.176396 * d)
        val m = RAD * (134.963 + 13.064993 * d)
        val f = RAD * (93.272 + 13.229350 * d)
        val lng = l + RAD * 6.289 * sin(m)
        val lat = RAD * 5.128 * sin(f)
        val dt = 385001 - 20905 * cos(m)
        return Coords(rightAscension(lng, lat), declination(lng, lat), dt)
    }

    private fun moonAltitude(ms: Long, lat: Double, lon: Double): Double {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(ms)
        val c = moonCoords(d)
        val h = siderealTime(d, lw) - c.ra
        var alt = altitude(h, phi, c.dec)
        alt += astroRefraction(alt)
        return alt
    }

    data class MoonIllumination(val fraction: Double, val phase: Double, val angle: Double) {
        val phaseName: String
            get() = when {
                phase < 0.0335 || phase > 0.9665 -> "Neumond"
                phase < 0.2165 -> "Zunehmende Sichel"
                phase < 0.2835 -> "Erstes Viertel"
                phase < 0.4665 -> "Zunehmender Mond"
                phase < 0.5335 -> "Vollmond"
                phase < 0.7165 -> "Abnehmender Mond"
                phase < 0.7835 -> "Letztes Viertel"
                else -> "Abnehmende Sichel"
            }
    }

    fun moonIllumination(ms: Long): MoonIllumination {
        val d = toDays(ms)
        val s = sunCoords(d)
        val m = moonCoords(d)
        val sdist = 149598000.0
        val phi = acos(sin(s.dec) * sin(m.dec) + cos(s.dec) * cos(m.dec) * cos(s.ra - m.ra))
        val inc = atan2(sdist * sin(phi), m.dist - sdist * cos(phi))
        val angle = atan2(
            cos(s.dec) * sin(s.ra - m.ra),
            sin(s.dec) * cos(m.dec) - cos(s.dec) * sin(m.dec) * cos(s.ra - m.ra),
        )
        val fraction = (1 + cos(inc)) / 2
        val phase = 0.5 + 0.5 * inc * (if (angle < 0) -1.0 else 1.0) / PI
        return MoonIllumination(fraction, phase, angle)
    }

    data class MoonTimes(val rise: Long?, val set: Long?, val alwaysUp: Boolean, val alwaysDown: Boolean)

    /** [dayStartMs] = lokale Mitternacht des gewünschten Tages. */
    fun moonTimes(dayStartMs: Long, lat: Double, lon: Double): MoonTimes {
        val hc = 0.133 * RAD
        fun hoursLater(h: Double) = dayStartMs + (h * 3_600_000).toLong()
        var h0 = moonAltitude(dayStartMs, lat, lon) - hc
        var rise: Double? = null
        var set: Double? = null
        var ye = 0.0
        var i = 1
        while (i <= 24) {
            val h1 = moonAltitude(hoursLater(i.toDouble()), lat, lon) - hc
            val h2 = moonAltitude(hoursLater(i + 1.0), lat, lon) - hc
            val a = (h0 + h2) / 2 - h1
            val b = (h2 - h0) / 2
            val xe = -b / (2 * a)
            ye = (a * xe + b) * xe + h1
            val dIsc = b * b - 4 * a * h1
            var roots = 0
            var x1 = 0.0
            var x2 = 0.0
            if (dIsc >= 0) {
                val dx = sqrt(dIsc) / (abs(a) * 2)
                x1 = xe - dx
                x2 = xe + dx
                if (abs(x1) <= 1) roots++
                if (abs(x2) <= 1) roots++
                if (x1 < -1) x1 = x2
            }
            if (roots == 1) {
                if (h0 < 0) rise = i + x1 else set = i + x1
            } else if (roots == 2) {
                rise = i + if (ye < 0) x2 else x1
                set = i + if (ye < 0) x1 else x2
            }
            if (rise != null && set != null) break
            h0 = h2
            i += 2
        }
        return MoonTimes(
            rise = rise?.let { hoursLater(it) },
            set = set?.let { hoursLater(it) },
            alwaysUp = rise == null && set == null && ye > 0,
            alwaysDown = rise == null && set == null && ye <= 0,
        )
    }

    /** Sonnenhöhe in Grad (für Tag/Nacht-Erkennung bei Anbietern ohne is_day). */
    fun sunAltitudeDeg(ms: Long, lat: Double, lon: Double): Double {
        val lw = RAD * -lon
        val phi = RAD * lat
        val d = toDays(ms)
        val c = sunCoords(d)
        val h = siderealTime(d, lw) - c.ra
        return altitude(h, phi, c.dec) / RAD
    }

    @Suppress("unused")
    private fun sgn(x: Double) = sign(x)
}
