package de.wetterapp.mobile

import de.wetterapp.mobile.data.provider.dwd.DwdPollenFile
import de.wetterapp.mobile.data.provider.dwd.DwdRadarProvider
import de.wetterapp.mobile.domain.Astronomy
import de.wetterapp.mobile.domain.DwdPollenRegions
import de.wetterapp.mobile.domain.FeelsLike
import de.wetterapp.mobile.domain.Geo
import de.wetterapp.mobile.domain.PollenConcentrationScale
import de.wetterapp.mobile.domain.PollenLevel
import de.wetterapp.mobile.domain.PollenType
import de.wetterapp.mobile.domain.TempUnit
import de.wetterapp.mobile.domain.Units
import de.wetterapp.mobile.domain.WeatherCondition
import de.wetterapp.mobile.domain.WindUnit
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DomainTest {
    @Test
    fun wmoCodes() {
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmo(0))
        assertEquals(WeatherCondition.SNOW_LIGHT, WeatherCondition.fromWmo(71))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmo(95))
        assertEquals(WeatherCondition.UNKNOWN, WeatherCondition.fromWmo(null))
        assertEquals("Leichter Schneefall", WeatherCondition.SNOW_LIGHT.label)
    }

    @Test
    fun metNoSymbols() {
        assertEquals(WeatherCondition.SNOW_SHOWERS, WeatherCondition.fromMetNo("lightsnowshowers_day"))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromMetNo("heavyrainandthunder"))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WeatherCondition.fromMetNo("partlycloudy_night"))
    }

    @Test
    fun brightSkyMapping() {
        assertEquals(WeatherCondition.SNOW_LIGHT, WeatherCondition.fromBrightSky("snow", "snow", 0.2, 100.0))
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromBrightSky("clear-day", "dry", 0.0, 0.0))
    }

    @Test
    fun pollenIndexConversionIsDocumentedLinearScale() {
        assertEquals(0.0, PollenLevel.NONE.appIndex, 1e-9)
        assertEquals(10.0, PollenLevel.HIGH.appIndex, 1e-9)
        assertEquals(5.0, PollenLevel.LOW_MEDIUM.appIndex, 1e-9)
        assertEquals(PollenLevel.NONE_LOW, PollenLevel.fromDwd("0-1"))
        assertNull(PollenLevel.fromDwd("-1"))
    }

    @Test
    fun camsScaleOnlyForKnownTypes() {
        assertNull(PollenConcentrationScale.level(PollenType.HASEL, 50.0))
        assertEquals(PollenLevel.NONE, PollenConcentrationScale.level(PollenType.BIRKE, 0.3))
        assertEquals(PollenLevel.HIGH, PollenConcentrationScale.level(PollenType.BIRKE, 300.0))
    }

    @Test
    fun pollenRegionGarmisch() {
        val p = DwdPollenRegions.find(47.49, 11.09, "Bayern")
        assertNotNull(p)
        assertEquals(121, p!!.partId)
        assertNull(DwdPollenRegions.find(48.85, 2.35, "Île-de-France"))
    }

    @Test
    fun dwdPollenJsonParses() {
        val json = """{"sender":"DWD","last_update":"2026-03-12 11:00 Uhr","next_update":"2026-03-13 11:00 Uhr","name":"x",
            "legend":{"id1":"0"},"content":[{"region_id":120,"region_name":"Bayern","partregion_id":121,
            "partregion_name":"Allgäu/Oberbayern/Bay. Wald","Pollen":{"Erle":{"today":"1","tomorrow":"1-2","dayafter_to":"-1"},
            "Hasel":{"today":"0-1","tomorrow":"0","dayafter_to":"0"}}}]}"""
        val f = Json { ignoreUnknownKeys = true }.decodeFromString(DwdPollenFile.serializer(), json)
        assertEquals("1", f.content.first().pollen["Erle"]?.today)
    }

    @Test
    fun wmsTimeDimension() {
        val list = DwdRadarProvider.parseTimeDimension("2026-12-10T10:00:00.000Z/2026-12-10T12:00:00.000Z/PT5M")
        assertEquals(25, list.size)
        assertEquals(Instant.parse("2026-12-10T12:00:00Z"), list.last())
        val csv = DwdRadarProvider.parseTimeDimension("2026-12-10T10:00:00Z,2026-12-10T10:05:00Z")
        assertEquals(2, csv.size)
    }

    @Test
    fun sunriseBerlinPlausible() {
        val zone = ZoneId.of("Europe/Berlin")
        val noon = LocalDate.of(2026, 6, 21).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val t = Astronomy.sunTimes(noon, 52.52, 13.405)
        val rise = Instant.ofEpochMilli(t.sunrise!!).atZone(zone)
        val set = Instant.ofEpochMilli(t.sunset!!).atZone(zone)
        assertEquals(4, rise.hour) // ca. 04:43
        assertEquals(21, set.hour) // ca. 21:33
        val illum = Astronomy.moonIllumination(noon)
        assertTrue(illum.fraction in 0.0..1.0)
    }

    @Test
    fun unitsAndFormatting() {
        val u = Units(temp = TempUnit.CELSIUS, wind = WindUnit.KMH)
        assertEquals("-2°C", u.tempPrecise(-1.5))
        assertEquals("4°C", u.tempPrecise(3.7))
        assertEquals("0°C", u.tempPrecise(-0.4))
        assertEquals("3°C", u.tempPrecise(2.5))
        assertEquals("+2°", u.tempSigned(2.2))
        assertEquals("0°", u.tempSigned(-0.2))
        assertEquals("+2°C", u.tempSignedUnit(2.0))
        val f = Units(temp = TempUnit.FAHRENHEIT, wind = WindUnit.KNOTS)
        assertEquals("32°F", f.tempPrecise(0.0))
        assertEquals("10 kn", f.windSpeed(18.52))
        assertEquals("NW", Geo.compass(315.0))
        assertEquals("N", Geo.compass(359.0))
    }

    @Test
    fun seasonalTiles() {
        val s = de.wetterapp.mobile.domain.AppSettings()
        val noSnow = de.wetterapp.mobile.domain.SnowData("x", "x", 0L, "UTC", valleyDepthCm = 0.0, expectedSnow72hCm = 0.0)
        val snowComing = noSnow.copy(expectedSnow72hCm = 4.0)
        assertTrue(de.wetterapp.mobile.domain.Seasonal.showSnow(s, noSnow, month = 12))
        assertTrue(!de.wetterapp.mobile.domain.Seasonal.showSnow(s, noSnow, month = 7))
        assertTrue(de.wetterapp.mobile.domain.Seasonal.showSnow(s, snowComing, month = 7))
        assertTrue(de.wetterapp.mobile.domain.Seasonal.showSun(s, noSnow, month = 7))
        assertTrue(!de.wetterapp.mobile.domain.Seasonal.showSun(s, noSnow, month = 1))
        val off = s.copy(snowMode = de.wetterapp.mobile.domain.TileMode.OFF)
        assertTrue(de.wetterapp.mobile.domain.DashboardTile.SNOW !in de.wetterapp.mobile.domain.Seasonal.visibleTiles(off, noSnow, month = 1))
        assertEquals(
            listOf(de.wetterapp.mobile.domain.DashboardTile.RADAR, de.wetterapp.mobile.domain.DashboardTile.SNOW),
            de.wetterapp.mobile.domain.DashboardTile.parseList(listOf("RADAR_SNOW")),
        )
    }

    @Test
    fun windChill() {
        val v = FeelsLike.compute(-1.5, 14.0, 88.0)!!
        assertTrue(v < -1.5 && v > -8.0)
    }

    @Test
    fun frostDepthIsInterpolated() {
        val g = de.wetterapp.mobile.domain.Ground
        val p = de.wetterapp.mobile.domain.SoilPoint(0, temp0 = -1.0, temp6 = 1.0, temp18 = 3.0, temp54 = 5.0)
        assertEquals(3.0, g.frostDepthCm(p)!!, 0.01)
        assertEquals(0.0, g.frostDepthCm(p.copy(temp0 = 2.0))!!, 0.0)
        assertEquals(54.0, g.frostDepthCm(p.copy(temp6 = -1.0, temp18 = -1.0, temp54 = -0.5))!!, 0.0)
        assertNull(g.frostDepthCm(p.copy(temp0 = null)))
        assertEquals("Flachland", g.terrain(75.0))
        assertEquals("Bergland", g.terrain(705.0))
    }

    @Test
    fun bestDryWindowFromQuarterHours() {
        val g = de.wetterapp.mobile.domain.Ground
        val t0 = 1_700_000_000_000L
        val q = 15 * 60_000L
        // 0–1 h nass, 1–3,5 h trocken, danach nass
        val m = (0 until 24).map { i ->
            val wet = i < 4 || i >= 14
            de.wetterapp.mobile.domain.MinutePoint(t0 + i * q, if (wet) 0.3 else 0.0)
        }
        val w = g.bestDryWindow(m, emptyList(), t0)!!
        assertEquals(t0 + 4 * q, w.start)
        assertEquals(t0 + 14 * q, w.end)
        // Ganz trocken → kein Hinweis nötig
        assertNull(g.bestDryWindow(m.map { it.copy(precipitation = 0.0) }, emptyList(), t0))
    }
}
