# Tickets à ouvrir dans le kit graphisme

Deux choses manquent au kit (`auborddulit/kit-graphisme-app`) et sont contournées dans Indiana Notes. Chaque contournement prend ses couleurs dans le kit et porte un commentaire dans le code.

**Aucun de ces tickets n'est ouvert.** Ils sont rédigés ici pour être relus, puis copiés dans le dépôt du kit. La carte teintée a déjà son ticket (`kit-graphisme-app#10`) : elle n'est pas reprise ici. Le bandeau, le champ de saisie, le panneau du bas et la pastille de filtre sont maintenant dans le kit.

Pour chaque ticket : le titre, le texte à coller, et où se trouve le contournement à retirer d'Indiana Notes le jour où le kit le fournit.

---

## 1. Une couleur de surlignage

**Titre :** Ajouter une couleur de surlignage au thème

**Texte :**

> La recherche d'Indiana Notes surligne le mot trouvé. Le kit n'a pas de couleur prévue pour ça, et aucune couleur ne doit être écrite dans un écran : l'app emprunte la teinte douce de l'accent « Genêt ».
>
> Ce qu'il faudrait : une couleur `surlignage` dans `Kit.couleurs` (et le texte à poser dessus), en clair et en sombre, lisible sur le fond des cartes comme sur les tuiles teintées, et qui ne dépend pas de l'accent choisi.

**Contournement :** `LigneNote` dans `app/src/main/java/io/github/auborddulit/indiananotes/ui/Notes.kt`.

---

## 2. Des icônes en plus

**Titre :** Ajouter les icônes courantes qui manquent à `KitIcones`

**Texte :**

> `KitIcones` a les icônes communes (réglages, retour, chevron, ajouter, fait, chercher, palette, crayon, plus d'options, étiquette, étoile, partager, supprimer, bas, haut). Indiana Notes a dû en dessiner d'autres, dans le même style (trait de 1,8, bouts ronds).
>
> Celles qui serviront à d'autres apps : étoile pleine (avec la vide du même dessin), fermer, liste, tuiles, lien, hors ligne, verrou, annuler, rétablir.
>
> Celles qui sont propres à un éditeur de texte peuvent rester dans l'app : puces, case à cocher, citation, code, bloc de code.

**Contournement :** `app/src/main/java/io/github/auborddulit/indiananotes/ui/Icones.kt`.
