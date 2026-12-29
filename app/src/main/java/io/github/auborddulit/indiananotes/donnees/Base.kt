package io.github.auborddulit.indiananotes.donnees

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.auborddulit.indiananotes.notes.Etat
import io.github.auborddulit.indiananotes.notes.Note
import io.github.auborddulit.indiananotes.notes.Persistance
import io.github.auborddulit.indiananotes.notes.Suivi
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Les notes gardées dans le téléphone (fichier « notes.db »), pour les retrouver au lancement
 * suivant et travailler hors ligne. Écrit à la main avec SQLite, sans bibliothèque.
 *
 * - [charger] relit tout, une fois, au lancement.
 * - Les écritures ([ecrire], [effacer]…) rendent la main tout de suite : elles sont faites l'une
 *   après l'autre, dans l'ordre, sur un fil à part, pour ne jamais ralentir l'écran.
 * - Rien ici ne fait planter l'app : une base illisible donne une liste vide, une écriture
 *   impossible est abandonnée (la note reste en mémoire tant que l'app est ouverte).
 */
class Base(context: Context) : SQLiteOpenHelper(context.applicationContext, FICHIER, null, VERSION), Persistance {

    private val file = Executors.newSingleThreadExecutor { travail -> Thread(travail, "indiana-base").apply { isDaemon = true } }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE notes (
                id INTEGER PRIMARY KEY,
                id_serveur INTEGER,
                titre TEXT NOT NULL,
                categorie TEXT NOT NULL,
                contenu TEXT NOT NULL,
                favori INTEGER NOT NULL,
                modifie INTEGER NOT NULL,
                etag TEXT,
                lecture_seule INTEGER NOT NULL,
                etat TEXT NOT NULL,
                a_envoyer INTEGER NOT NULL,
                contenu_de_base TEXT,
                rev INTEGER NOT NULL
            )""",
        )
        db.execSQL("CREATE TABLE suivi (cle TEXT PRIMARY KEY, valeur TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, ancienne: Int, nouvelle: Int) {
        // Version 1 : rien à convertir. Une version suivante ajoutera ici ses étapes, une par numéro :
        //     if (ancienne < 2) db.execSQL("ALTER TABLE notes ADD COLUMN …")
    }

    override fun onDowngrade(db: SQLiteDatabase, ancienne: Int, nouvelle: Int) {
        // Une version plus ancienne de l'app ne sait pas lire une base plus récente : on repart de zéro.
        // Les notes déjà envoyées reviendront du serveur à la synchronisation suivante.
        db.execSQL("DROP TABLE IF EXISTS notes")
        db.execSQL("DROP TABLE IF EXISTS suivi")
        onCreate(db)
    }

    // ----- Lecture, au lancement

    /** Relit toutes les notes et le suivi de la synchronisation. Ne plante jamais : au pire, tout est vide. */
    fun charger(): Pair<List<Note>, Suivi> = try {
        val db = readableDatabase
        lireNotes(db) to lireSuivi(db)
    } catch (e: Exception) {
        emptyList<Note>() to Suivi()
    }

    private fun lireNotes(db: SQLiteDatabase): List<Note> {
        // Android ne sait pas rendre une ligne de plus de 2 Mo d'un coup : les textes courts sont lus
        // ensemble, les très longs à part et par morceaux.
        val textes = HashMap<Long, Pair<String, String?>>()
        db.rawQuery(
            "SELECT id, contenu, contenu_de_base FROM notes WHERE length(contenu) <= $COURT AND ifnull(length(contenu_de_base), 0) <= $COURT",
            null,
        ).use { c ->
            while (c.moveToNext()) textes[c.getLong(0)] = c.getString(1) to (if (c.isNull(2)) null else c.getString(2))
        }
        val notes = ArrayList<Note>()
        db.rawQuery(
            "SELECT id, id_serveur, titre, categorie, favori, modifie, etag, lecture_seule, etat, a_envoyer, rev, " +
                "length(contenu), length(contenu_de_base) FROM notes ORDER BY id",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                try {
                    val id = c.getLong(0)
                    val courts = textes[id]
                    notes.add(
                        Note(
                            id = id,
                            idServeur = if (c.isNull(1)) null else c.getLong(1),
                            titre = c.getString(2),
                            categorie = c.getString(3),
                            contenu = if (courts != null) courts.first else lireTexte(db, id, "contenu", c.getLong(11)) ?: "",
                            favori = c.getInt(4) != 0,
                            modifie = c.getLong(5),
                            etag = if (c.isNull(6)) null else c.getString(6),
                            lectureSeule = c.getInt(7) != 0,
                            etat = Etat.entries.firstOrNull { it.name == c.getString(8) } ?: Etat.PROPRE,
                            aEnvoyer = c.getInt(9),
                            contenuDeBase = when {
                                courts != null -> courts.second
                                c.isNull(12) -> null
                                else -> lireTexte(db, id, "contenu_de_base", c.getLong(12))
                            },
                            rev = c.getInt(10),
                        ),
                    )
                } catch (e: Exception) {
                    // Une note illisible n'empêche pas de lire les autres.
                }
            }
        }
        return notes
    }

    /** Lit un texte de la note [id], par morceaux quand il est très long. */
    private fun lireTexte(db: SQLiteDatabase, id: Long, colonne: String, longueur: Long): String? {
        val parametre = arrayOf(id.toString())
        if (longueur <= MORCEAU) {
            return db.rawQuery("SELECT $colonne FROM notes WHERE id = ?", parametre).use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            }
        }
        val texte = StringBuilder()
        var debut = 1L
        while (debut <= longueur) {
            val morceau = db.rawQuery("SELECT substr($colonne, $debut, $MORCEAU) FROM notes WHERE id = ?", parametre).use { c ->
                if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
            } ?: break
            texte.append(morceau)
            debut += MORCEAU
        }
        return texte.toString()
    }

    private fun lireSuivi(db: SQLiteDatabase): Suivi {
        val valeurs = HashMap<String, String?>()
        db.rawQuery("SELECT cle, valeur FROM suivi", null).use { c ->
            while (c.moveToNext()) valeurs[c.getString(0)] = if (c.isNull(1)) null else c.getString(1)
        }
        return Suivi(
            etag = valeurs[ETAG],
            dernierModifie = valeurs[DERNIER_MODIFIE]?.toLongOrNull() ?: 0,
            derniereSynchro = valeurs[DERNIERE_SYNCHRO]?.toLongOrNull() ?: 0,
        )
    }

    // ----- Écriture, sur un fil à part

    override fun ecrire(note: Note) = plusTard { db ->
        val v = ContentValues()
        v.put("id", note.id)
        v.put("id_serveur", note.idServeur)
        v.put("titre", note.titre)
        v.put("categorie", note.categorie)
        v.put("contenu", note.contenu)
        v.put("favori", if (note.favori) 1 else 0)
        v.put("modifie", note.modifie)
        v.put("etag", note.etag)
        v.put("lecture_seule", if (note.lectureSeule) 1 else 0)
        v.put("etat", note.etat.name)
        v.put("a_envoyer", note.aEnvoyer)
        v.put("contenu_de_base", note.contenuDeBase)
        v.put("rev", note.rev)
        db.insertWithOnConflict("notes", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    override fun effacer(id: Long) = plusTard { db -> db.delete("notes", "id = ?", arrayOf(id.toString())) }

    override fun ecrireSuivi(suivi: Suivi) = plusTard { db ->
        db.beginTransaction()
        try {
            for ((cle, valeur) in listOf(ETAG to suivi.etag, DERNIER_MODIFIE to suivi.dernierModifie.toString(), DERNIERE_SYNCHRO to suivi.derniereSynchro.toString())) {
                val v = ContentValues()
                v.put("cle", cle)
                v.put("valeur", valeur)
                db.insertWithOnConflict("suivi", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun toutEffacer() = plusTard { db ->
        db.delete("notes", null, null)
        db.delete("suivi", null, null)
    }

    private fun plusTard(ecriture: (SQLiteDatabase) -> Unit) {
        file.execute {
            try {
                ecriture(writableDatabase)
            } catch (e: Exception) {
                // Téléphone plein, base abîmée : l'écriture est abandonnée, l'app continue.
            }
        }
    }

    /** Attend que tout ce qui a été demandé soit écrit (au plus [delaiMs]). Rend faux si le délai est dépassé. */
    fun attendre(delaiMs: Long = 10_000): Boolean = try {
        file.submit { }.get(delaiMs, TimeUnit.MILLISECONDS)
        true
    } catch (e: Exception) {
        false
    }

    private companion object {
        const val FICHIER = "notes.db"
        const val VERSION = 1

        /** Jusqu'à cette longueur (en caractères), les deux textes d'une note sont lus d'un coup. */
        const val COURT = 100_000L

        /** Longueur des morceaux d'un texte très long (bien en dessous de la limite de 2 Mo d'Android). */
        const val MORCEAU = 200_000L

        const val ETAG = "etag"
        const val DERNIER_MODIFIE = "dernier_modifie"
        const val DERNIERE_SYNCHRO = "derniere_synchro"
    }
}
