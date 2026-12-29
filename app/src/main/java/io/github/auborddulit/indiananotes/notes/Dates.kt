package io.github.auborddulit.indiananotes.notes

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Les groupes de la liste de l'accueil. */
enum class Periode { AUJOURDHUI, CETTE_SEMAINE, CE_MOIS, PLUS_ANCIENNES }

/** À quel point une date est proche d'aujourd'hui : décide de la façon de l'écrire (« hier », « 12 mars »…). */
enum class Proximite { AUJOURDHUI, HIER, CETTE_ANNEE, AUTRE }

/** Classement des dates des notes. Les dates sont en secondes depuis 1970, comme sur le serveur. */
object Dates {

    fun jour(secondes: Long, zone: ZoneId): LocalDate = Instant.ofEpochSecond(secondes).atZone(zone).toLocalDate()

    /**
     * Le groupe d'une note modifiée à [modifie], vue à l'instant [maintenant].
     * « Cette semaine » est la semaine du calendrier, qui commence le [premierJour].
     * Une date dans le futur (horloge du serveur en avance) compte pour aujourd'hui.
     */
    fun periode(modifie: Long, maintenant: Long, zone: ZoneId, premierJour: DayOfWeek = DayOfWeek.MONDAY): Periode {
        val jour = jour(modifie, zone)
        val aujourdhui = jour(maintenant, zone)
        val debutSemaine = aujourdhui.with(TemporalAdjusters.previousOrSame(premierJour))
        return when {
            !jour.isBefore(aujourdhui) -> Periode.AUJOURDHUI
            !jour.isBefore(debutSemaine) -> Periode.CETTE_SEMAINE
            jour.year == aujourdhui.year && jour.month == aujourdhui.month -> Periode.CE_MOIS
            else -> Periode.PLUS_ANCIENNES
        }
    }

    fun proximite(modifie: Long, maintenant: Long, zone: ZoneId): Proximite {
        val jour = jour(modifie, zone)
        val aujourdhui = jour(maintenant, zone)
        return when {
            !jour.isBefore(aujourdhui) -> Proximite.AUJOURDHUI
            jour == aujourdhui.minusDays(1) -> Proximite.HIER
            jour.year == aujourdhui.year -> Proximite.CETTE_ANNEE
            else -> Proximite.AUTRE
        }
    }
}
