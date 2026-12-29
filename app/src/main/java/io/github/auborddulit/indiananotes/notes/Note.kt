package io.github.auborddulit.indiananotes.notes

/** Où en est une note par rapport au serveur. */
enum class Etat {
    /** Identique à ce que le serveur connaît. */
    PROPRE,

    /** Créée ou changée sur le téléphone : à envoyer. [Note.aEnvoyer] dit quoi. */
    MODIFIEE,

    /** Supprimée à l'écran, mais le bandeau « Annuler » est encore là : rien n'est envoyé. */
    SUPPRESSION_EN_ATTENTE,

    /** Supprimée pour de bon : la suppression reste à envoyer au serveur. */
    SUPPRIMEE,
}

/** Ce qui a changé sur le téléphone depuis la dernière synchronisation (valeurs à additionner). */
object AEnvoyer {
    const val CONTENU = 1
    const val FAVORI = 2
    const val CATEGORIE = 4
}

/**
 * Une note, telle qu'elle est gardée dans le téléphone.
 *
 * @property id numéro de la note dans le téléphone (jamais envoyé au serveur)
 * @property idServeur numéro donné par le serveur, ou null tant que la note n'y est pas
 * @property titre titre connu du serveur (le nom du fichier) ; suit la première ligne à chaque changement
 * @property contenu le texte en Markdown, tel qu'il est sur le serveur
 * @property modifie date du dernier changement, en secondes depuis 1970
 * @property etag empreinte donnée par le serveur : elle change dès que la note change là-bas
 * @property aEnvoyer voir [AEnvoyer]
 * @property contenuDeBase le contenu connu du serveur avant le premier changement fait ici (sert à
 *   savoir, en cas de changement des deux côtés, si le texte a vraiment changé là-bas)
 * @property rev compteur des changements faits sur le téléphone (pour ne pas écraser un changement
 *   fait pendant une synchronisation)
 */
data class Note(
    val id: Long,
    val idServeur: Long? = null,
    val titre: String = "",
    val categorie: String = "",
    val contenu: String = "",
    val favori: Boolean = false,
    val modifie: Long = 0,
    val etag: String? = null,
    val lectureSeule: Boolean = false,
    val etat: Etat = Etat.PROPRE,
    val aEnvoyer: Int = 0,
    val contenuDeBase: String? = null,
    val rev: Int = 0,
) {
    /** Vrai si la note se montre à l'écran (pas supprimée, ni en attente de suppression). */
    val visible: Boolean get() = etat == Etat.PROPRE || etat == Etat.MODIFIEE
}
