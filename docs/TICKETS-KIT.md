# Tickets à ouvrir dans le kit graphisme

Cinq choses manquent au kit (`auborddulit/kit-graphisme-app`) et sont contournées dans Indiana Notes. Chaque contournement prend ses couleurs dans le kit et porte un commentaire dans le code.

**Aucun de ces tickets n'est ouvert.** Ils sont rédigés ici pour être relus, puis copiés dans le dépôt du kit. La carte teintée a déjà son ticket (`kit-graphisme-app#10`) : elle n'est pas reprise ici.

Pour chaque ticket : le titre, le texte à coller, et où se trouve le contournement à retirer d'Indiana Notes le jour où le kit le fournit.

---

## 1. Un bandeau en bas de l'écran, avec une action

**Titre :** Ajouter un bandeau du bas avec action (« Note supprimée · Annuler »)

**Texte :**

> Indiana Notes montre un bandeau en bas de l'écran après une suppression (« Note supprimée · Annuler ») et pour les messages de la synchronisation. Le kit n'a pas ce composant, et toute app qui supprime quelque chose en aura besoin.
>
> Ce qu'il faudrait :
> - un message d'une ou deux lignes, et une action facultative à droite ;
> - les couleurs du kit inversées (fond sombre en thème clair, fond clair en thème sombre), l'action dans la teinte douce de l'accent ;
> - l'annonce du message par TalkBack, et une zone d'appui de 48 dp pour l'action ;
> - le contraste de l'action sur le fond inversé à vérifier dans les deux thèmes (il n'a pas été calculé dans Indiana Notes).
>
> La durée d'affichage reste à l'app (Indiana Notes : 6 secondes, plus si le téléphone est réglé pour l'accessibilité).

**Contournement :** `BandeauEnBas` dans `app/src/main/java/io/github/auborddulit/indiananotes/ui/Commun.kt`.

---

## 2. Une couleur de surlignage

**Titre :** Ajouter une couleur de surlignage au thème

**Texte :**

> La recherche d'Indiana Notes surligne le mot trouvé. Le kit n'a pas de couleur prévue pour ça, et aucune couleur ne doit être écrite dans un écran : l'app emprunte la teinte douce de l'accent « Genêt ».
>
> Ce qu'il faudrait : une couleur `surlignage` dans `Kit.couleurs` (et le texte à poser dessus), en clair et en sombre, lisible sur le fond des cartes comme sur les tuiles teintées, et qui ne dépend pas de l'accent choisi.

**Contournement :** `LigneNote` dans `app/src/main/java/io/github/auborddulit/indiananotes/ui/Notes.kt`.

---

## 3. Des icônes en plus

**Titre :** Ajouter les icônes courantes qui manquent à `KitIcones`

**Texte :**

> `KitIcones` a les icônes communes (réglages, retour, chevron, ajouter, fait, chercher, palette, crayon, plus d'options). Indiana Notes a dû en dessiner d'autres, dans le même style (trait de 1,8, bouts ronds).
>
> Celles qui serviront à d'autres apps : étoile (vide et pleine), corbeille, partager, fermer, liste, tuiles, lien, hors ligne, verrou, annuler, rétablir, étiquette.
>
> Celles qui sont propres à un éditeur de texte peuvent rester dans l'app : puces, case à cocher, citation, code, bloc de code.

**Contournement :** `app/src/main/java/io/github/auborddulit/indiananotes/ui/Icones.kt`.

---

## 4. Un champ de saisie et un panneau du bas

**Titre :** Ajouter un champ de saisie d'une ligne et un panneau du bas avec ses lignes

**Texte :**

> Deux composants que presque toute app utilise, et qu'Indiana Notes a écrits elle-même :
>
> - **un champ de saisie d'une ligne**, avec son libellé au-dessus, un exemple grisé, un message d'erreur en dessous (adresse du serveur, nom d'une catégorie, adresse d'un lien) ;
> - **un panneau qui monte du bas de l'écran**, avec un titre et des lignes à toucher (icône, texte, élément à droite), pour les menus d'actions (appui long sur une note, changer de catégorie).

**Contournement :** `ChampTexte`, `Panneau`, `TitrePanneau` et `LignePanneau` dans `app/src/main/java/io/github/auborddulit/indiananotes/ui/Commun.kt`.

---

## 5. Une pastille de filtre

**Titre :** Ajouter une pastille de filtre (choisie ou non, avec un point de couleur)

**Texte :**

> L'accueil et la recherche d'Indiana Notes ont une rangée de pastilles de filtre qui défile de côté : « Toutes », « Favoris », puis une pastille par catégorie avec un point de sa couleur. Le kit a `Pastille` (une étiquette) et `Selecteur` (un choix parmi trois), mais pas de pastille qui se choisit.
>
> Ce qu'il faudrait : une pastille de 40 dp de haut dans une zone d'appui de 48 dp, deux états (choisie : fond d'accent ; sinon : fond des cartes), un point de couleur facultatif, un appui long facultatif, et l'annonce « sélectionné » par TalkBack.

**Contournement :** `Filtres` et `PastilleFiltre` dans `app/src/main/java/io/github/auborddulit/indiananotes/ui/Commun.kt`.
