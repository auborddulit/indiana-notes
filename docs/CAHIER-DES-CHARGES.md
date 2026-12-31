# Indiana Notes : cahier des charges de la première version

Ce document dit **quoi** construire. Tout ce qui est écrit ici a été décidé par le propriétaire du dépôt, sur maquettes. Ce qui n'est pas écrit ici est à choisir par celui qui code, puis à noter dans `docs/CHOIX.md` (voir § 12).

Les maquettes sont dans [`docs/maquettes/`](maquettes/). Le comportement de l'éditeur se voit et s'essaie dans [`docs/prototype-editeur/index.html`](prototype-editeur/index.html) (une page web à ouvrir dans un navigateur).

---

## 1. L'app en une phrase

Indiana Notes est une app Android de prise de notes, **simple et intuitive**, qui range les notes sur le serveur Nextcloud de l'utilisateur (app serveur « Notes »). Elle marche sans Google et sans autre compte que celui du serveur.

- **Nom** : Indiana Notes. Dans les en-têtes, « Indiana » en police Outfit fine et « Notes » en Outfit grasse, couleur d'accent.
- **Signature** : « Sa place est dans un carnet ! » En anglais : « It belongs in a notebook! »
- **Origine** : l'app reprend les fonctions de [Nextcloud Notes pour Android](https://github.com/nextcloud/notes-android) (GPL-3.0), étudié au commit `841463ea816aab25532e098e0744f59a2d687ffe`. Son code sert de **modèle** pour la synchronisation, pas de base à copier telle quelle : l'app est réécrite en Kotlin et Jetpack Compose.
- **Licence** : GPL-3.0 ou ultérieure. Le fichier `LICENSE` est déjà là. L'écran « À propos » et le README citent Nextcloud Notes et ses contributeurs.

## 2. Règles communes à respecter

L'app suit le **guide de style** des apps d'auborddulit et utilise son **kit graphisme** : dépôt public [`auborddulit/kit-graphisme-app`](https://github.com/auborddulit/kit-graphisme-app). À lire avant de coder : `GUIDE-DE-STYLE.md`, `BRANCHER-LE-KIT.md` et `CLAUDE.md` de ce dépôt. L'app [The French Tchou](https://github.com/auborddulit/the-french-tchou) sert de **modèle de rangement** (fichiers Gradle, workflow, signature d'essai, journal, tests hors Android).

Rappel des points qui comptent le plus :

- Kotlin, Jetpack Compose, Material 3, kit en sous-module Git, thème `KitTheme`.
- **Aucune couleur écrite dans un écran** : tout vient du kit (`Kit.couleurs…`, `teintesFixes(…)`).
- Identifiant de l'app : `io.github.auborddulit.indiananotes`. Activité de lancement : `io.github.auborddulit.indiananotes.MainActivity`.
- **Aucun service Google**, aucune bibliothèque non libre, `dependenciesInfo` désactivé (prête pour F-Droid).
- Textes en **anglais par défaut et en français**, qui **tutoient** l'utilisateur, en langage simple. Aucun texte en dur dans le code.
- Pas de petit message flottant (toast) : un **bandeau** en bas, avec « Annuler » quand l'action s'annule.
- Le menu ⋮ ne contient que des actions sur l'élément affiché, « Supprimer » en dernier et en rouge. Jamais « Réglages » ni « À propos » dedans.
- Un appui long ouvre un **panneau en bas**.
- Fabrication : le workflow commun du kit (`fabriquer-apk.yml`), version `0.1.N`, fichier `IndianaNotes.apk`.
- Le dépôt est public : aucun secret, aucune donnée personnelle, données fictives dans les tests et les exemples.

## 3. Ce qui est gardé, ce qui est retiré

| Fonction de Nextcloud Notes | Dans Indiana Notes |
|---|---|
| Synchronisation avec le serveur, travail hors ligne | **Gardée** |
| Catégories, favoris, recherche | **Gardés** |
| Écriture en Markdown | **Gardée**, mais cachée derrière un éditeur de texte riche (§ 6) |
| Plusieurs comptes | **Retiré** : un seul compte |
| Connexion par l'app Nextcloud (bibliothèque SingleSignOn) | **Retirée** : connexion par la page du serveur seulement (§ 8) |
| Partage d'une note avec d'autres utilisateurs Nextcloud | **Retiré**. Il reste « Partager le texte », qui ouvre le partage d'Android |
| « Édition riche » collaborative (page web Nextcloud Text dans l'app) | **Retirée** |
| Widgets (une note, liste de notes) | **Plus tard**, pas dans cette version |
| Couleur de l'app reprise du serveur | **Retirée** : les couleurs sont celles du kit |

## 4. Les écrans

Chaque écran a sa maquette. Les maquettes font 390 px de large ; elles montrent la disposition et les textes français, pas des mesures au pixel.

| N° | Écran | Maquette |
|---|---|---|
| 1 | Accueil en tuiles (vue par défaut) | `01-accueil-tuiles.png` |
| 2 | Accueil en liste | `02-accueil-liste.png` |
| 3 | Recherche | `03-recherche.png` |
| 4 | Éditeur, avec la bulle de sélection | `04-editeur-bulle-de-selection.png` |
| 5 | Éditeur, au repos | `05-editeur.png` |
| 6 | Menu ⋮ de la note | `06-editeur-menu.png` |
| 7 | Mode Markdown | `07-mode-markdown.png` |
| 8 | Couleur d'une catégorie | `08-couleur-de-categorie.png` |
| 9 | Appui long sur une note | `09-appui-long-sur-une-note.png` |
| 10 | Sélection de plusieurs notes | `10-selection-de-plusieurs-notes.png` |
| 11 | Après une suppression | `11-apres-une-suppression.png` |
| 12 | Réglages | `12-reglages.png` |
| 13 | À propos | `13-a-propos.png` |
| 14 | Première ouverture (connexion) | `14-premiere-ouverture.png` |
| 15 | Aucune note | `15-aucune-note.png` |
| 16 | Hors ligne | `16-hors-ligne.png` |
| 17 | Thème sombre, accueil | `17-sombre-accueil.png` |
| 18 | Thème sombre, éditeur | `18-sombre-editeur.png` |

## 5. L'accueil

- **En-tête d'accueil** du kit : icône au trait, nom, puis deux boutons ronds : bascule tuiles / liste, et Réglages (⚙).
- **Barre « Chercher une note »** : un appui ouvre la recherche (§ 5.4).
- **Filtres en pastilles**, qui défilent de côté : « Toutes », « Favoris », puis une pastille par catégorie avec un point de sa couleur. Un seul filtre actif à la fois.
- **Deux groupes** : « Favoris » en haut, puis « Autres notes ». En liste, les autres notes sont groupées par date (« Cette semaine »…), comme sur la maquette.
- **Bouton flottant « Écrire »** : crée une note et ouvre l'éditeur. Si un filtre de catégorie est actif, la note prend cette catégorie.
- **Un appui** sur une note l'ouvre. **Un appui long** ouvre le panneau du § 5.3.
- Tirer vers le bas lance une synchronisation.

### 5.1 Les tuiles

- Vue par défaut : deux colonnes de tuiles de hauteurs différentes. Le choix tuiles / liste est gardé d'une ouverture à l'autre.
- Une tuile montre : le titre, un extrait, puis la catégorie et la date en petit.
- Une note faite de cases à cocher montre ses premières cases, puis « + N autres ».
- **Tuile teintée** : le fond de la tuile est le **fond doux** de l'accent de sa catégorie, et le nom de la catégorie est écrit dans le **texte doux** de cet accent. Une note sans catégorie, ou dont la catégorie n'a pas de couleur, garde la carte grise du kit.
- Les teintes viennent du kit : `teintesFixes(accent, sombre)` donne `doux` et `texteDoux`. Leur contraste a été vérifié par le calcul (texte ≥ 11,8 ; texte secondaire ≥ 5,3).
- Le kit n'a pas encore de carte teintée : c'est le ticket [kit-graphisme-app#10](https://github.com/auborddulit/kit-graphisme-app/issues/10). En attendant, l'app a **un seul** composant à elle pour la tuile teintée, qui prend ses couleurs dans le kit, avec un commentaire qui renvoie au ticket. C'est un écart choisi par rapport au guide (cartes grises).

### 5.2 La liste

Mêmes informations, une note par ligne dans des cartes grises. La catégorie est écrite dans sa couleur, sans fond teinté.

### 5.3 Appui long et sélection

- Appui long : panneau en bas avec le titre de la note, sa catégorie, puis « Mettre en favori » (ou « Retirer des favoris »), « Changer de catégorie », « Partager le texte », « Sélectionner plusieurs notes », « Supprimer » (rouge, en dernier).
- Sélection de plusieurs notes : l'en-tête devient « N notes » avec fermer (✕), favori, catégorie, supprimer. Les tuiles choisies ont un contour et une coche.

### 5.4 La recherche

- Champ en haut avec retour et effacer ; les mêmes filtres en pastilles dessous.
- Résultats en liste, avec le mot cherché **surligné** dans le titre et l'extrait, le nombre de notes, et un tri (« Plus récentes d'abord »).
- En bas : « Rien de tout ça ? » et le bouton « Créer la note « mot cherché » ».
- La recherche se fait dans le téléphone, sans réseau.

### 5.5 Supprimer et annuler

- Supprimer retire la note de l'écran tout de suite et montre le bandeau « Note supprimée · Annuler ».
- « Annuler » la remet. La suppression n'est envoyée au serveur qu'une fois le bandeau parti.

### 5.6 Écrans d'état

- **Aucune note** : icône, « Rien à voir ici, pour l'instant », une phrase, bouton « Écrire une note ».
- **Hors ligne** : une carte en haut de l'accueil, « Pas de réseau · Tes notes restent modifiables · synchronisé il y a 5 min », bouton « Réessayer ». Tout le reste marche normalement.
- Une erreur de synchronisation se dit de la même façon, en langage simple, sans code technique.

## 6. L'éditeur

C'est la partie la plus importante de l'app. Le prototype web en donne le comportement exact : en cas de doute, c'est lui qui fait foi.

### 6.1 Principe : du texte riche, pas de symboles

- La note est **enregistrée en Markdown**, pour rester compatible avec le serveur et les autres apps Nextcloud.
- L'utilisateur, lui, **ne voit jamais de symboles** : il voit un titre, du gras, des cases à cocher.
- Ce qu'il tape reste du texte : s'il tape `##` ou `*mot*`, cela s'affiche tel quel et **ne devient pas** un titre ou de l'italique. À l'enregistrement, ces symboles sont protégés (`\##`, `\*mot\*`).
- Ouvrir puis refermer une note sans rien changer **ne modifie pas son texte** (pas un seul caractère).

### 6.2 Ce qui est mis en forme

Titres (deux niveaux : titre et sous-titre), gras, italique, listes à puces, cases à cocher, liens, citations, code dans une ligne et blocs de code.

Les **tableaux et les images** ne sont pas mis en forme : ils s'affichent en texte brut, sans être abîmés.

### 6.3 L'en-tête de l'éditeur

- Retour à gauche. À la place d'un titre d'écran : l'état, **« ✓ Enregistré »** (ou « Enregistrement… », « Hors ligne »). C'est un écart choisi par rapport au guide.
- À droite : l'étoile du favori, puis ⋮.
- Sous l'en-tête : la première ligne de la note en grand (c'est son titre), puis la pastille de catégorie et « Modifiée aujourd'hui à 14:32 ». Un appui sur la pastille ouvre le choix de catégorie.
- **L'enregistrement est automatique.** Il n'y a pas de bouton « Enregistrer ».

### 6.4 La barre d'outils (au-dessus du clavier)

Dans l'ordre : **Aa** (menu : Titre, Sous-titre, Texte), **liste à puces**, **case à cocher**, **citation**, **bloc de code**, un séparateur, **annuler**, **rétablir**.

### 6.5 La bulle de sélection

Quand du texte est sélectionné, une bulle apparaît près de lui : **G** (gras), ***I*** (italique), **lien**, **code**. Un bouton actif (texte déjà en gras) est marqué, et un second appui retire la mise en forme.

### 6.6 Comportements à respecter (tirés des essais du prototype)

- Entrée dans une liste ou une liste de cases crée l'élément suivant ; Entrée sur un élément vide sort de la liste.
- Retour arrière au début d'un élément de liste le change en texte normal.
- Un appui sur une case la coche ou la décoche ; le texte d'une case cochée est barré.
- Ce qu'on tape juste après un mot en gras **n'est pas** en gras.
- Entrée dans un bloc de code ajoute une ligne dans le bloc.
- Coller du texte le colle comme texte simple.
- Annuler et rétablir marchent pour chaque action, mise en forme comprise.

### 6.7 Le menu ⋮ de la note

« Modifier en Markdown », « Changer de catégorie », « Partager le texte », « Supprimer » (rouge, en dernier).

### 6.8 Le mode Markdown

- Ouvert depuis le menu ⋮. L'en-tête montre « Mode Markdown » et le bouton « Terminer », qui revient au texte riche.
- Le texte est le Markdown brut : les **symboles sont visibles mais grisés**, et le texte autour garde son style (gras en gras, titre en grand).
- La même barre d'outils sert ici : elle ajoute ou retire les symboles.

## 7. Catégories et couleurs

- Une note a **une** catégorie ou aucune. C'est le champ `category` du serveur.
- « Changer de catégorie » : la liste des catégories existantes, « Aucune », et la possibilité d'en créer une.
- Chaque catégorie peut prendre **l'un des 6 accents du kit** (Grenat, Abricot, Genêt, Sapin, Torrent, Gentiane) ou **aucune couleur**. « Système » n'est pas proposé.
- L'écran « Catégorie » (maquette 8) : le nom, les 7 pastilles de couleur avec le nom de la couleur choisie écrit à côté, un aperçu de tuile, « Annuler » et « Enregistrer ».
- La couleur est gardée **dans le téléphone seulement** (le serveur ne connaît pas les couleurs).
- La couleur n'est jamais la seule information : le nom de la catégorie est toujours écrit.

## 8. Compte et synchronisation

### 8.1 Connexion

- Première ouverture (maquette 14) : icône, nom, signature, une phrase, le champ « Adresse du serveur », le bouton « Se connecter ».
- La connexion passe par la **page de connexion du serveur, ouverte dans le navigateur** (« Login Flow v2 » de Nextcloud). L'app reçoit un mot de passe d'application ; elle ne voit jamais le vrai mot de passe.
- **Un seul compte.** Se déconnecter (Réglages) efface les notes du téléphone après une confirmation claire, et prévient si des changements n'ont pas encore été envoyés.
- Le mot de passe d'application est rangé de façon protégée dans le téléphone, jamais en clair, jamais dans un journal.
- Les erreurs se disent simplement : adresse introuvable, adresse sans `https://`, serveur sans l'app Notes, connexion refusée, délai passé, certificat inconnu.
- Les écrans, les textes et le mécanisme viennent du kit (`kit-nextcloud`, guide § 10). Les certificats installés à la main sur le téléphone sont acceptés.

### 8.2 Synchronisation

- Elle utilise l'API de l'app serveur Notes (version 1), comme Nextcloud Notes. Le code d'origine est le modèle : mêmes appels, même prudence.
- **Tout marche hors ligne** : lire, écrire, classer, supprimer. Les changements partent au retour du réseau.
- Synchronisation à l'ouverture de l'app, après chaque changement, en tirant l'accueil vers le bas, et de temps en temps en arrière-plan.
- Si une note a changé des deux côtés, **rien n'est perdu sans le dire**.
- Réglage « Synchroniser seulement en Wi-Fi ».

## 9. Réglages et À propos

### 9.1 Réglages (maquette 12), dans cet ordre

1. **Compte** : « Serveur Nextcloud » (adresse · connecté en tant que…), « Se déconnecter ».
2. **Notes** : « Synchroniser seulement en Wi-Fi », « Verrouiller l'app » (demande le code ou l'empreinte du téléphone à l'ouverture), « Taille du texte » (Petit, Normal, Grand).
3. **Apparence** : la section du kit (thème, couleur d'accent).
4. **Langue** : Système, Français, English.
5. **L'appli** : « À propos ».
6. La ligne de version en bas.

### 9.2 À propos (maquette 13), dans l'ordre du guide (§ 8)

Icône, nom, signature ; version et « Quoi de neuf » (lit `CHANGELOG.md`) ; ce que l'app envoie sur Internet (les notes vers ton serveur Nextcloud, rien d'autre) ; licence, code source, auteur ; bibliothèques utilisées et leurs licences ; crédits (Nextcloud Notes pour Android et ses contributeurs, style Arcticons, police Outfit).

## 10. Icône

Les fichiers sont déjà dans le dépôt :

- `branding/arcticons/indiana_notes.svg` : le dessin Arcticons (CC BY-SA 4.0) ;
- `app/src/main/res/drawable/ic_launcher_foreground.xml` et `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` : l'icône adaptative, avec calque monochrome.

L'icône de l'app est au trait encre sur fond sable `#D9A066` (guide du kit, § 2). Elle est fabriquée depuis le dessin Arcticons par `outils/icones.py` du kit.

Plus tard, hors de ce dépôt : ajouter Indiana Notes au `sources.json` de Trait d'Union.

## 11. Accessibilité

Règles du guide (§ 11) : contrastes d'au moins 4,5, zones d'appui d'au moins 48 dp, une description pour chaque bouton sans texte, l'app reste utilisable avec une grande taille de police et avec TalkBack. La couleur n'est jamais le seul signal.

## 12. Ce qui n'est pas décidé

Tout ce que ce document ne tranche pas est à choisir par celui qui code, **au plus simple**, puis à écrire dans `docs/CHOIX.md`. Par exemple :

- la façon de construire l'éditeur de texte riche en Compose (à la main ou avec une bibliothèque libre) ;
- les bibliothèques (réseau, base de données, travail en arrière-plan) et leurs versions ;
- la plus ancienne version d'Android acceptée ;
- le rythme de la synchronisation en arrière-plan ;
- ce qui se passe exactement quand une note a changé des deux côtés ;
- ce que change « Taille du texte » (l'éditeur seul, ou aussi les tuiles) ;
- les tris proposés dans la recherche ;
- recevoir un texte partagé depuis une autre app pour en faire une note ;
- les textes anglais ;
- tout écran ou état que les maquettes ne montrent pas (choix de catégorie, confirmation de déconnexion, saisie d'un lien…).

`docs/CHOIX.md` a une ligne par choix : **ce qui a été choisi, pourquoi, quelles étaient les autres possibilités, et si c'est facile ou coûteux à changer plus tard.**
