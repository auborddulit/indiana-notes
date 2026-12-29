package io.github.auborddulit.indiananotes.editeur

import io.github.auborddulit.indiananotes.markdown.Document
import io.github.auborddulit.indiananotes.markdown.Genre
import io.github.auborddulit.indiananotes.markdown.Style

/** Les deux façons d'écrire une note. */
enum class Mode { RICHE, MARKDOWN }

/**
 * La pile « annuler / rétablir ». Chaque action y pose l'état obtenu ; la frappe au clavier
 * se regroupe tant qu'on ne s'arrête pas plus de [pause] millisecondes (comme dans le prototype).
 */
class Historique<T>(initial: T, private val taille: Int = 200, private val pause: Long = 700) {
    private val etats = ArrayList<T>().apply { add(initial) }
    private var position = 0
    private var dernierAjout = 0L
    private var frappeEnHaut = false

    val peutAnnuler: Boolean get() = position > 0
    val peutRetablir: Boolean get() = position < etats.size - 1

    /** Pose [etat]. [frappe] : c'est du texte tapé, à regrouper avec la frappe qui précède. */
    fun poser(etat: T, frappe: Boolean, maintenant: Long) {
        if (frappe && frappeEnHaut && position > 0 && position == etats.size - 1 && maintenant - dernierAjout < pause) {
            etats[position] = etat
        } else {
            while (etats.size > position + 1) etats.removeAt(etats.size - 1)
            etats.add(etat)
            if (etats.size > taille) etats.removeAt(0)
            position = etats.size - 1
        }
        frappeEnHaut = frappe
        dernierAjout = maintenant
    }

    /** Remplace l'état du haut sans rien ajouter (la sélection a bougé, pas le texte). */
    fun rafraichir(etat: T) {
        if (position == etats.size - 1) etats[position] = etat
    }

    fun annuler(): T? {
        if (!peutAnnuler) return null
        frappeEnHaut = false
        return etats[--position]
    }

    fun retablir(): T? {
        if (!peutRetablir) return null
        frappeEnHaut = false
        return etats[++position]
    }
}

/**
 * L'éditeur d'une note, sans rien d'Android : il reçoit ce que fait l'utilisateur (frappe,
 * boutons de la barre d'outils, bulle de sélection) et tient à jour le texte, la sélection et
 * l'historique. L'écran ne fait que l'afficher.
 */
class Editeur(markdown: String, private val horloge: () -> Long = System::currentTimeMillis) {

    private sealed class Instantane {
        class Riche(val etat: EtatRiche) : Instantane()
        class Markdown(val etat: EtatMd) : Instantane()
    }

    var mode: Mode = Mode.RICHE
        private set

    /** L'état en texte riche (à jour seulement dans ce mode). */
    var riche: EtatRiche = EtatRiche(Document.lire(markdown))
        private set

    /** L'état en mode Markdown (à jour seulement dans ce mode). */
    var md: EtatMd = EtatMd("")
        private set

    private var historique = Historique<Instantane>(Instantane.Riche(riche))

    /** Le texte montré dans le champ. */
    val texte: String get() = if (mode == Mode.RICHE) riche.doc.texte else md.texte

    val selection: Plage get() = if (mode == Mode.RICHE) riche.sel else md.sel

    val peutAnnuler: Boolean get() = historique.peutAnnuler
    val peutRetablir: Boolean get() = historique.peutRetablir

    /** La note en Markdown, telle qu'elle doit être enregistrée. */
    fun markdown(): String = if (mode == Mode.RICHE) riche.doc.versMarkdown() else md.texte

    /** Le genre du paragraphe où se trouve le curseur. */
    val genreCourant: Genre get() = if (mode == Mode.RICHE) Riche.genreCourant(riche) else Md.genreCourant(md)

    fun styleActif(style: Style): Boolean = mode == Mode.RICHE && Riche.styleActif(riche, style)

    fun styleInterdit(style: Style): Boolean =
        if (mode == Mode.RICHE) Riche.styleInterdit(riche, style) else md.sel.vide || '\n' in md.texte.substring(md.sel.debut, md.sel.fin)

    /** Le lien sous le curseur, en texte riche. */
    val lien: Riche.Lien? get() = if (mode == Mode.RICHE) Riche.lienSous(riche) else null

    // ----- Ce que fait l'utilisateur

    /** Le champ de texte annonce un nouveau texte et une nouvelle sélection. Rend vrai si la note a changé. */
    fun saisir(texte: String, sel: Plage): Boolean {
        if (mode == Mode.RICHE) {
            val nouveau = Riche.saisir(riche, texte, sel)
            val change = nouveau.doc != riche.doc
            riche = nouveau
            if (change) poser(frappe = true) else historique.rafraichir(Instantane.Riche(riche))
            return change
        }
        val nouveau = Md.saisir(md, texte, sel)
        val change = nouveau.texte != md.texte
        md = nouveau
        if (change) poser(frappe = true) else historique.rafraichir(Instantane.Markdown(md))
        return change
    }

    /** Colle [ajout] comme du texte simple à la place de la sélection. */
    fun coller(ajout: String): Boolean {
        if (ajout.isEmpty()) return false
        if (mode == Mode.RICHE) {
            riche = Riche.inserer(riche, ajout)
        } else {
            val propre = ajout.replace("\r\n", "\n").replace('\r', '\n')
            md = EtatMd(md.texte.substring(0, md.sel.debut) + propre + md.texte.substring(md.sel.fin), Plage.curseur(md.sel.debut + propre.length))
        }
        poser(frappe = false)
        return true
    }

    /** Efface la sélection (bouton « Couper »). */
    fun effacerSelection(): Boolean {
        if (selection.vide) return false
        if (mode == Mode.RICHE) {
            riche = EtatRiche(Riche.supprimer(riche.doc, riche.sel.debut, riche.sel.fin), Plage.curseur(riche.sel.debut))
        } else {
            md = EtatMd(md.texte.removeRange(md.sel.debut, md.sel.fin), Plage.curseur(md.sel.debut))
        }
        poser(frappe = false)
        return true
    }

    /** Retour arrière d'un clavier physique au début d'un paragraphe. Rend vrai si la touche a été prise en charge. */
    fun retourAuDebut(): Boolean {
        if (mode != Mode.RICHE) return false
        riche = Riche.retourAuDebut(riche) ?: return false
        poser(frappe = false)
        return true
    }

    /** Menu « Aa » : Titre, Sous-titre, Texte. */
    fun choisirGenre(genre: Genre): Boolean = agir(
        riche = { Riche.changerGenre(it, genre, bascule = false) },
        markdown = { Md.prefixer(it, genre, bascule = false) },
    )

    /** Boutons liste à puces, case à cocher, citation, bloc de code : un second appui revient au texte. */
    fun basculerGenre(genre: Genre): Boolean = agir(
        riche = { Riche.changerGenre(it, genre, bascule = true) },
        markdown = { if (genre == Genre.CODE) Md.blocDeCode(it) else Md.prefixer(it, genre, bascule = true) },
    )

    /** Boutons G, I et code de la bulle. */
    fun basculerStyle(style: Style): Boolean = agir(
        riche = { Riche.basculerStyle(it, style) },
        markdown = { Md.entourer(it, style) },
    )

    /** Bouton lien en mode Markdown : écrit `[texte](https://)`. */
    fun lienMarkdown(): Boolean = agir(riche = { it }, markdown = { Md.lien(it) })

    /** Fait un lien du texte sélectionné (texte riche). */
    fun mettreLien(adresse: String): Boolean = agir(riche = { Riche.mettreLien(it, adresse) }, markdown = { it })

    fun retirerLien(): Boolean = agir(riche = { Riche.retirerLien(it) }, markdown = { it })

    /** Un appui sur la case du paragraphe numéro [bloc]. */
    fun cocher(bloc: Int): Boolean = agir(riche = { Riche.cocher(it, bloc) }, markdown = { it })

    /** Un appui sous la dernière ligne quand c'est du code : ajoute une ligne de texte pour pouvoir continuer. */
    fun ecrireSousLeCode(): Boolean {
        if (mode != Mode.RICHE || riche.doc.blocs.last().genre != Genre.CODE) return false
        return agir(riche = { Riche.ajouterLigneFinale(it) }, markdown = { it })
    }

    private inline fun agir(riche: (EtatRiche) -> EtatRiche, markdown: (EtatMd) -> EtatMd): Boolean {
        if (mode == Mode.RICHE) {
            val nouveau = riche(this.riche)
            if (nouveau == this.riche) return false
            this.riche = nouveau
        } else {
            val nouveau = markdown(md)
            if (nouveau == md) return false
            md = nouveau
        }
        poser(frappe = false)
        return true
    }

    private fun poser(frappe: Boolean) {
        historique.poser(if (mode == Mode.RICHE) Instantane.Riche(riche) else Instantane.Markdown(md), frappe, horloge())
    }

    fun annuler(): Boolean = restaurer(historique.annuler())

    fun retablir(): Boolean = restaurer(historique.retablir())

    private fun restaurer(instantane: Instantane?): Boolean {
        when (instantane) {
            null -> return false
            is Instantane.Riche ->
                if (mode == Mode.RICHE) riche = instantane.etat else md = EtatMd(instantane.etat.doc.versMarkdown())
            is Instantane.Markdown ->
                if (mode == Mode.MARKDOWN) md = instantane.etat else riche = EtatRiche(Document.lire(instantane.etat.texte))
        }
        return true
    }

    /** Passe du texte riche au mode Markdown, ou l'inverse. Le curseur revient au début. */
    fun changerMode(nouveau: Mode) {
        if (nouveau == mode) return
        if (nouveau == Mode.MARKDOWN) md = EtatMd(riche.doc.versMarkdown()) else riche = EtatRiche(Document.lire(md.texte))
        mode = nouveau
    }

    /** Remplace toute la note (une version plus récente est arrivée du serveur) et vide l'historique. */
    fun remplacerTout(markdown: String) {
        if (mode == Mode.RICHE) {
            riche = EtatRiche(Document.lire(markdown))
            historique = Historique(Instantane.Riche(riche))
        } else {
            md = EtatMd(markdown)
            historique = Historique(Instantane.Markdown(md))
        }
    }
}
