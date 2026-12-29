package io.github.auborddulit.indiananotes.notes

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class DatesTest {
    private val zone = ZoneId.of("Europe/Paris")
    private fun instant(annee: Int, mois: Int, jour: Int, heure: Int = 12) =
        LocalDateTime.of(annee, mois, jour, heure, 0).atZone(zone).toEpochSecond()

    // Jeudi 17 décembre 2026, 15 h.
    private val maintenant = instant(2026, 12, 17, 15)

    private fun periode(modifie: Long) = Dates.periode(modifie, maintenant, zone)

    @Test fun `les groupes de la liste`() {
        assertEquals(Periode.AUJOURDHUI, periode(instant(2026, 12, 17, 0)))
        assertEquals(Periode.CETTE_SEMAINE, periode(instant(2026, 12, 16, 23)))
        assertEquals(Periode.CETTE_SEMAINE, periode(instant(2026, 12, 14, 0)))
        assertEquals(Periode.CE_MOIS, periode(instant(2026, 12, 13, 23)))
        assertEquals(Periode.CE_MOIS, periode(instant(2026, 12, 1, 0)))
        assertEquals(Periode.PLUS_ANCIENNES, periode(instant(2026, 11, 30, 23)))
        assertEquals(Periode.PLUS_ANCIENNES, periode(instant(2025, 12, 17)))
    }

    @Test fun `une date dans le futur compte pour aujourd hui`() {
        assertEquals(Periode.AUJOURDHUI, periode(instant(2026, 12, 18)))
        assertEquals(Proximite.AUJOURDHUI, Dates.proximite(instant(2026, 12, 18), maintenant, zone))
    }

    @Test fun `la semaine peut commencer le dimanche`() {
        assertEquals(Periode.CETTE_SEMAINE, Dates.periode(instant(2026, 12, 13), maintenant, zone, DayOfWeek.SUNDAY))
        assertEquals(Periode.CE_MOIS, Dates.periode(instant(2026, 12, 12), maintenant, zone, DayOfWeek.SUNDAY))
    }

    @Test fun `la facon d ecrire une date`() {
        assertEquals(Proximite.AUJOURDHUI, Dates.proximite(instant(2026, 12, 17, 1), maintenant, zone))
        assertEquals(Proximite.HIER, Dates.proximite(instant(2026, 12, 16, 23), maintenant, zone))
        assertEquals(Proximite.CETTE_ANNEE, Dates.proximite(instant(2026, 12, 15), maintenant, zone))
        assertEquals(Proximite.CETTE_ANNEE, Dates.proximite(instant(2026, 1, 1), maintenant, zone))
        assertEquals(Proximite.AUTRE, Dates.proximite(instant(2025, 12, 31), maintenant, zone))
    }

    @Test fun `hier le premier janvier est bien hier`() {
        assertEquals(Proximite.HIER, Dates.proximite(instant(2026, 12, 31), instant(2027, 1, 1), zone))
    }
}
