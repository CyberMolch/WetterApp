package de.wetterapp.mobile.domain

import kotlinx.serialization.Serializable

/** 15-Minuten-Wert (Niederschlag in mm je Viertelstunde). */
@Serializable
data class MinutePoint(val time: Long, val precipitation: Double? = null, val snowfall: Double? = null)

/** Bodenwerte für eine Stunde (Modell, keine Messung). Temperaturen in °C, Bodenfeuchte in m³/m³. */
@Serializable
data class SoilPoint(
    val time: Long,
    val temp0: Double? = null,
    val temp6: Double? = null,
    val temp18: Double? = null,
    val temp54: Double? = null,
    val moisture0to1: Double? = null,
    val moisture1to3: Double? = null,
)

/**
 * Boden- und Kurzfristdaten aus dem Wettermodell (Open-Meteo, kostenlos, ohne Schlüssel).
 * Ausdrücklich Modellwerte – die App kennzeichnet sie so.
 */
@Serializable
data class GroundData(
    val providerName: String,
    val attribution: String,
    val fetchedAt: Long,
    val timezone: String,
    val soil: List<SoilPoint> = emptyList(),
    val minutely: List<MinutePoint> = emptyList(),
) {
    fun soilAt(now: Long): SoilPoint? = soil.lastOrNull { it.time <= now } ?: soil.firstOrNull()
}

object Ground {
    /** Messtiefen der Bodentemperatur im Modell (cm). */
    private val depths = listOf(0.0, 6.0, 18.0, 54.0)

    /**
     * Geschätzte Frosttiefe in cm aus den Modell-Bodentemperaturen (0/6/18/54 cm, linear interpoliert).
     * 0 = Oberfläche nicht gefroren. null = keine Daten. Liegt der Frost tiefer als 54 cm, wird 54 geliefert.
     */
    fun frostDepthCm(p: SoilPoint?): Double? {
        if (p == null) return null
        val temps = listOf(p.temp0, p.temp6, p.temp18, p.temp54)
        val t0 = temps[0] ?: return null
        if (t0 >= 0.0) return 0.0
        for (i in 1 until temps.size) {
            val prev = temps[i - 1] ?: return depths[i - 1]
            val t = temps[i] ?: return depths[i - 1]
            if (t >= 0.0) {
                // Nulldurchgang zwischen depths[i-1] (prev < 0) und depths[i] (t >= 0)
                val f = (0.0 - prev) / (t - prev)
                return depths[i - 1] + f * (depths[i] - depths[i - 1])
            }
        }
        return depths.last()
    }

    /** Einordnung der Bodenfeuchte (volumetrischer Wasseranteil der obersten Zentimeter). */
    fun moistureLabel(m3m3: Double?): String? = when {
        m3m3 == null -> null
        m3m3 < 0.12 -> "trocken"
        m3m3 < 0.25 -> "normal"
        m3m3 < 0.38 -> "feucht"
        else -> "nass"
    }

    /** Geländeart nach Höhe über NN (grobe Einteilung für die Anzeige). */
    fun terrain(elevation: Double?): String? = when {
        elevation == null -> null
        elevation < 200 -> "Flachland"
        elevation < 500 -> "Hügelland"
        elevation < 1500 -> "Bergland"
        else -> "Hochgebirge"
    }

    data class DryWindow(val start: Long, val end: Long)

    /**
     * Längster trockener Zeitraum in den nächsten [horizonH] Stunden, aber nur, wenn in diesem Zeitraum
     * überhaupt Niederschlag erwartet wird (sonst ist ohnehin alles trocken → null).
     * Bevorzugt 15-Minuten-Daten; ohne diese werden Stundenwerte (Menge und Wahrscheinlichkeit) genutzt.
     */
    fun bestDryWindow(
        minutely: List<MinutePoint>,
        hourly: List<HourlyPoint>,
        now: Long,
        horizonH: Int = 12,
        minLengthMin: Int = 45,
    ): DryWindow? {
        val end = now + horizonH * 3_600_000L
        // (Beginn, Länge in ms, nass?)
        val slots: List<Triple<Long, Long, Boolean>> = run {
            val m = minutely.filter { it.time + 15 * 60_000L > now && it.time < end && it.precipitation != null }
            if (m.size >= 8) m.map { Triple(it.time, 15 * 60_000L, (it.precipitation ?: 0.0) >= 0.05) }
            else hourly.filter { it.time + 3_600_000L > now && it.time < end }.map {
                val wet = (it.precipitation ?: 0.0) >= 0.1 || (it.precipitationProbability ?: 0.0) >= 50.0
                Triple(it.time, 3_600_000L, wet)
            }
        }
        if (slots.isEmpty() || slots.none { it.third }) return null
        var best: DryWindow? = null
        var runStart: Long? = null
        var runEnd = 0L
        fun close() {
            val s = runStart ?: return
            val cand = DryWindow(maxOf(s, now), runEnd)
            if (cand.end - cand.start >= minLengthMin * 60_000L &&
                (best == null || cand.end - cand.start > best!!.end - best!!.start)
            ) best = cand
            runStart = null
        }
        for ((t, len, wet) in slots) {
            if (wet) close() else {
                if (runStart == null) runStart = t
                runEnd = t + len
            }
        }
        close()
        return best
    }
}
