# Les choix faits pour la première version

Ce document liste **tout ce qui a été décidé sans être écrit** dans le cahier des charges, même les petites choses. Rien n'est figé : chaque choix dit s'il est facile ou coûteux à changer.

Pour chaque choix : ce qui a été choisi, pourquoi, les autres possibilités, ce que ça change pour toi, et l'effort pour revenir dessus (**facile** = une retouche, **moyen** = quelques heures de travail et des essais à refaire, **coûteux** = une partie de l'app à réécrire, ou impossible à défaire une fois l'app publiée).

**Où on en est :** le 29 décembre 2026, tu as confirmé par clic tous les choix des groupes 1 et 2 et les choix coûteux du groupe 3. Quatre réponses ont changé l'app ; elles portent la mention « **Changé à ta demande** » : la fenêtre de conflit (2.5 et 2.6), plus de synchronisation en arrière-plan (2.4), l'appui long sur une pastille de filtre (1.4) et « Petit titre » (1.17).

Trois groupes : [ce qui se voit à l'écran](#1-ce-qui-se-voit-à-lécran), [le comportement](#2-le-comportement), [la technique](#3-la-technique). À la fin : [les écarts](#4-les-écarts) avec les maquettes et le cahier des charges, et ce qui n'est pas fait.

---

## 1. Ce qui se voit à l'écran

### 1.1 La bulle de sélection contient aussi couper, copier, coller

- **Choisi :** quand tu sélectionnes du texte, une seule bulle apparaît. En haut : G, I, lien, code (comme la maquette 4). Dessous : Couper, Copier, Coller, Tout sélectionner. La bulle habituelle d'Android n'apparaît plus dans l'éditeur.
- **Pourquoi :** sinon deux bulles se superposent au même endroit (celle d'Android et celle de la mise en forme), et l'une cache l'autre.
- **Autres possibilités :** garder la bulle d'Android et mettre G, I, lien, code dans la barre du bas ; ou mettre la bulle de mise en forme sous le texte et celle d'Android au-dessus.
- **Ce que ça change pour toi :** un seul endroit pour tout. En échange, les actions que d'autres apps ajoutent à la bulle d'Android (« Traduire », « Partager »…) ne sont pas proposées dans l'éditeur.
- **À changer :** moyen.

### 1.2 Un lien se règle dans un panneau, et s'ouvre depuis une ligne au-dessus de la barre d'outils

- **Choisi :** le bouton « lien » de la bulle ouvre un panneau en bas avec le champ « Adresse ». Quand le curseur est dans un lien, une ligne apparaît au-dessus de la barre d'outils : l'adresse, « Modifier », « Ouvrir ».
- **Pourquoi :** le cahier des charges demande les liens mais ne dit pas où taper l'adresse ni comment ouvrir un lien. Un appui sur un lien doit pouvoir y poser le curseur pour le corriger : il ne peut donc pas l'ouvrir directement.
- **Autres possibilités :** ouvrir le lien au premier appui (on ne peut alors plus le corriger facilement) ; un appui long pour ouvrir.
- **Ce que ça change pour toi :** ouvrir un lien demande deux appuis (sur le lien, puis « Ouvrir »).
- **À changer :** facile.

### 1.3 La pastille « Sans catégorie », et la place de la pastille

- **Choisi :** dans l'éditeur, une note sans catégorie montre une pastille grise « Sans catégorie » ; un appui ouvre le choix de catégorie. Si la note commence par une liste, une citation ou du code (pas de ligne de titre), la pastille et la date passent au-dessus du texte.
- **Pourquoi :** la maquette ne montre qu'une note qui a une catégorie et un titre.
- **Autres possibilités :** ne rien montrer sans catégorie (on passe alors par le menu ⋮).
- **Ce que ça change pour toi :** la catégorie se choisit toujours au même endroit.
- **À changer :** facile.

### 1.4 Le panneau « Changer de catégorie » et l'accès à la fiche d'une catégorie

- **Choisi :** le panneau liste « Aucune », les catégories existantes (la catégorie actuelle est cochée) et « Nouvelle catégorie ». Un crayon à droite de chaque catégorie ouvre sa fiche (maquette 8 : nom, couleur, aperçu). « Nouvelle catégorie » ouvre la même fiche, vide.
- **Changé à ta demande :** un **appui long sur une pastille de filtre** de l'accueil ouvre aussi la fiche de cette catégorie (pas sur « Toutes » ni « Favoris », qui ne sont pas des catégories ; pas dans la recherche).
- **Pourquoi :** la maquette 8 existe mais le cahier des charges ne dit pas par où on y arrive.
- **Autres possibilités :** une ligne « Catégories » dans les réglages.
- **Ce que ça change pour toi :** pour changer la couleur d'une catégorie : appui long sur sa pastille de l'accueil, ou appui long sur une note → « Changer de catégorie » → crayon.
- **À changer :** facile.

### 1.5 Une pastille de filtre par catégorie, sous-catégories comprises

- **Choisi :** chaque catégorie a sa pastille, dans l'ordre alphabétique. Une sous-catégorie de Nextcloud (« Travail/Projets ») a sa propre pastille, avec son nom complet. Toucher la pastille déjà active revient à « Toutes ».
- **Pourquoi :** c'est le plus simple, et le cahier des charges ne parle pas des sous-catégories.
- **Autres possibilités :** que « Travail » montre aussi « Travail/Projets ».
- **Ce que ça change pour toi :** rien si tu n'utilises pas de sous-catégories.
- **À changer :** facile.

### 1.6 Une sous-catégorie sans couleur prend la couleur de sa catégorie mère

- **Choisi :** « Travail/Projets » est bleue si « Travail » est bleue, sauf si tu lui donnes sa propre couleur.
- **Autres possibilités :** rester grise.
- **À changer :** facile.

### 1.7 Les groupes de la vue en liste

- **Choisi :** « Favoris », puis « Aujourd'hui », « Cette semaine », « Ce mois-ci », « Plus anciennes ». La semaine commence le jour habituel de ta langue (lundi en français). En tuiles : « Favoris » puis « Autres notes » (sans titre s'il n'y a aucun favori).
- **Pourquoi :** la maquette montre « Cette semaine » sans donner les autres groupes.
- **Autres possibilités :** « Les 7 derniers jours », « Les 30 derniers jours » ; un groupe par mois.
- **À changer :** facile.

### 1.8 La façon d'écrire les dates

- **Choisi :** aujourd'hui → l'heure (« 14:32 ») ; hier → « hier » ; de 2 à 6 jours → le jour (« samedi ») ; ensuite la date (« 12 déc. » en tuile, « 12 décembre » en liste), avec l'année si ce n'est pas celle en cours. Dans l'éditeur : « Modifiée aujourd'hui à 14:32 », « Modifiée hier à 9:05 », « Modifiée le 12 décembre ».
- **Pourquoi :** c'est ce que montrent les maquettes, étendu aux cas qu'elles ne montrent pas.
- **À changer :** facile.

### 1.9 Les notes faites de cases à cocher

- **Choisi :** une note dont la première ligne après le titre est une case montre ses 4 premières cases, puis « + 5 autres ». En liste : « 2 sur 9 cochés · farine, œufs… ». Les cases ne se cochent pas depuis l'accueil : il faut ouvrir la note.
- **Autres possibilités :** cocher depuis l'accueil (risque d'appui par erreur en faisant défiler).
- **À changer :** facile pour le nombre de cases, moyen pour cocher depuis l'accueil.

### 1.10 La carte du haut de l'accueil pour chaque souci de synchronisation

- **Choisi :** la carte de la maquette 16 sert pour tout, avec un titre simple : « Pas de réseau », « En attente du Wi-Fi », « Ton serveur ne répond pas », « Ton serveur refuse la connexion » (le bouton devient « Se reconnecter »), « L'app Notes n'est plus sur ton serveur », « Ton serveur est en maintenance », « Il n'y a plus de place sur ton serveur », « Ton serveur a un souci ». Dessous, toujours : « Tes notes restent modifiables · synchronisé il y a 5 min ».
- **Pourquoi :** le cahier des charges demande que l'erreur « se dise de la même façon », sans donner les mots.
- **À changer :** facile (ce sont des textes).

### 1.11 Le bandeau du bas (« Note supprimée · Annuler »)

- **Choisi :** fond sombre en thème clair, fond clair en thème sombre (les couleurs du kit, inversées), il reste 8 secondes (plus longtemps si le téléphone est réglé pour l'accessibilité). Il sert aussi aux messages de la synchronisation (« a changé ici et ailleurs : les deux versions sont gardées »).
- **Pourquoi :** c'est le bandeau du kit (§ 7).
- **À changer :** facile.

### 1.12 Le surlignage dans la recherche

- **Choisi :** le mot trouvé est surligné avec la teinte douce « Genêt » du kit (un jaune pâle, comme la maquette 3).
- **Pourquoi :** le kit n'a pas de couleur de surlignage, et aucune couleur ne doit être écrite dans un écran.
- **Autres possibilités :** la teinte douce de l'accent de l'app.
- **À changer :** facile.

### 1.13 Des écrans sans maquette

Ces écrans n'avaient pas de maquette. Ils reprennent les composants des écrans voisins, au plus simple. **Ils sont à valider.**

- **L'attente de connexion :** après « Se connecter », l'écran de la maquette 14 remplace le formulaire par « Termine la connexion sur la page de ton serveur, dans le navigateur, puis reviens ici », avec « Rouvrir la page » et « Annuler ». Une erreur s'écrit en rouge sous le champ d'adresse.
- **L'app verrouillée :** l'icône, le nom, « Tes notes sont verrouillées » et le bouton « Déverrouiller ».
- **La fenêtre « Cette note a changé à deux endroits »** (2.5) : validée sur maquette, rangée depuis dans `docs/maquettes/19-deux-versions.png`.
- **La confirmation de déconnexion :** une boîte « Se déconnecter ? Tes notes seront effacées de ce téléphone. Elles restent sur ton serveur Nextcloud. », avec en rouge le nombre de changements pas encore envoyés s'il y en a.
- **Le panneau du lien** (1.2) et **le panneau « Changer de catégorie »** (1.4).
- **À changer :** facile pour chacun.

### 1.14 La langue se choisit dans l'app sur tous les Android

- **Choisi :** la section « Langue » vient du kit. Android 13 et plus garde le choix ; avant, c'est le kit qui le garde et l'applique.
- **Pourquoi :** le même réglage dans toutes les apps (§ 7). Avant, l'app ne le proposait pas sur les anciens Android.
- **Ce que ça change pour toi :** rien sur un téléphone récent (CalyxOS est à jour).
- **À changer :** moyen.

### 1.15 « Taille du texte » ne change que le texte des notes dans l'éditeur

- **Choisi :** Petit = 88 %, Normal = 100 %, Grand = 120 %, dans l'éditeur seulement. L'accueil et les réglages suivent la taille de police du téléphone.
- **Pourquoi :** le réglage est rangé sous « Notes », et le téléphone a déjà un réglage pour tout le reste.
- **Autres possibilités :** l'appliquer aussi aux tuiles.
- **À changer :** facile.

### 1.16 Le mode Markdown

- **Choisi :** l'étoile, la pastille de catégorie et la date sont cachées (comme la maquette 7). Dans le menu ⋮, « Modifier en Markdown » devient « Revenir au texte riche ». Toutes les lignes ont la même hauteur.
- **À changer :** facile.

### 1.17 Le menu « Aa »

- **Choisi :** « Titre » écrit `#`, « Sous-titre » écrit `##`, « Texte » remet un paragraphe normal ; le style du paragraphe courant est coché.
- **Changé à ta demande :** un quatrième choix, **« Petit titre »**, écrit `###`. Le prototype n'avait que trois choix.
- **À changer :** facile.

### 1.18 Ce qui s'affiche mis en forme en plus de la liste du cahier des charges

- **Choisi :** les listes numérotées (« 1. ») s'affichent avec leur numéro et le texte ~~barré~~ s'affiche barré. Il n'y a pas de bouton pour en créer, et les numéros ne sont pas recalculés quand on ajoute une ligne (Entrée donne bien le numéro suivant).
- **Pourquoi :** ces notes existent déjà sur ton serveur ; les montrer avec leurs symboles aurait été moins lisible.
- **À changer :** facile de les montrer en texte brut ; moyen d'ajouter un bouton « liste numérotée ».

### 1.19 Une note en lecture seule

- **Choisi :** une note que le serveur interdit de modifier s'ouvre avec « Lecture seule » dans l'en-tête, sans barre d'outils. On peut la lire, la copier, la partager.
- **À changer :** facile.

### 1.20 Les icônes propres à l'app

- **Choisi :** l'étoile, la corbeille, l'étiquette, les icônes de la barre d'outils… sont dessinées dans l'app, dans le style du kit (trait de 1,8, bouts ronds).
- **Pourquoi :** le kit n'a que les icônes communes à toutes les apps.
- **À changer :** facile, icône par icône.

### 1.21 Pas d'animation entre les écrans

- **Choisi :** un écran remplace l'autre d'un coup.
- **Pourquoi :** le plus simple, sans bibliothèque de navigation.
- **À changer :** facile (un fondu), moyen (un glissement).

### 1.22 De petites choses

- La recherche vide montre toutes les notes ; « Créer la note … » n'apparaît qu'après avoir tapé quelque chose.
- L'accueil filtré sans résultat dit « Aucune note ne correspond à ce filtre. »
- En sélection multiple, l'étoile retire le favori si toutes les notes choisies sont déjà favorites.
- Dans « À propos », l'adresse du code source est écrite sous le titre de la ligne (elle ne tenait pas à droite) ; la ligne du crédit Nextcloud Notes ouvre son dépôt.
- Le bouton « Écrire » disparaît pendant la sélection de plusieurs notes, et sur l'écran « Aucune note » (qui a son propre bouton).
- **À changer :** facile pour chacune.

---

## 2. Le comportement

### 2.1 Le titre d'une note est sa première ligne

- **Choisi :** comme sur le serveur, le titre est la première ligne de la note (sans ses symboles). Une note vide s'appelle « Nouvelle note ».
- **À changer :** coûteux (c'est la règle du serveur Nextcloud).

### 2.2 Une nouvelle note vide n'est pas gardée

- **Choisi :** « Écrire » puis retour sans rien taper ne crée rien.
- **Autres possibilités :** garder une note vide.
- **À changer :** facile.

### 2.3 Quand la note s'enregistre

- **Choisi :** une demi-seconde après la dernière frappe, et tout de suite en quittant la note ou l'app.
- **Autres possibilités :** à chaque frappe (plus d'écritures), ou seulement en quittant (risque de perte si l'app est tuée).
- **À changer :** facile.

### 2.4 Quand l'app se synchronise

- **Choisi :** à l'ouverture, 4 secondes après le dernier changement, au retour du réseau, et en tirant l'accueil vers le bas.
- **Changé à ta demande :** **jamais en arrière-plan.** La première version se réveillait environ toutes les heures ; tu as préféré que l'app ne fasse rien quand elle est fermée.
- **Ce que ça change pour toi :** rien ne tourne quand l'app est fermée, donc aucune batterie dépensée. En échange, un changement fait hors ligne juste avant de fermer l'app ne part qu'à l'ouverture suivante, et les notes changées ailleurs n'arrivent qu'à l'ouverture.
- **Autres possibilités :** toutes les heures, ou toutes les 15 minutes (le minimum d'Android).
- **À changer :** moyen (il faut remettre la bibliothèque qui réveille l'app, voir 3.3).

### 2.5 Une note changée des deux côtés : l'app te demande laquelle garder

- **Changé à ta demande :** une fenêtre « Cette note a changé à deux endroits » montre, pour chaque version, d'où elle vient, de quand elle date et la première ligne qui diffère. Trois réponses : « Garder les deux », « Garder celle du téléphone », « Garder celle du serveur ». La première version gardait les deux sans demander.
- **Comment c'est fait, pour ne rien perdre :** avant même de poser la question, la note garde le texte du téléphone et le texte du serveur est mis à l'abri dans une copie « titre (autre version) ». Ta réponse ne fait que supprimer la copie (« téléphone »), ou donner son texte à la note puis la supprimer (« serveur »). **Si tu fermes la fenêtre ou l'app sans répondre, les deux versions restent.**
- **Ce que ça change pour toi :** tu choisis en voyant ce qui diffère. La copie peut apparaître un instant sur tes autres appareils avant de disparaître, le temps que tu répondes.
- **Petits choix faits en route :** s'il y a plusieurs notes en conflit, une fenêtre à la fois ; la fenêtre ne s'ouvre jamais pendant que tu écris dans une note, elle attend que tu en sortes ; quand les deux lignes commencent pareil, leur début est coupé pour montrer tout de suite la différence.
- **Autres possibilités :** garder toujours les deux sans demander ; garder toujours le téléphone, ou toujours le serveur.
- **À changer :** facile de revenir à « toujours les deux » (il suffit de ne plus ouvrir la fenêtre).

### 2.6 Les autres cas où l'app préfère garder

- Une note **supprimée ici mais changée ailleurs** entre-temps n'est pas supprimée : elle revient, avec un bandeau.
- Une note **devenue en lecture seule** sur le serveur alors qu'elle a été changée ici : tes changements vont dans une copie.
- Une note **supprimée ailleurs pendant que tu y écris** est recréée avec ton texte.
- Une note **qui change ailleurs pendant qu'elle est ouverte ici** : l'écran se met à jour si tu n'écrivais pas. Si tu écrivais, **à ta demande**, la même fenêtre qu'en 2.5 s'ouvre quand tu quittes la note (la version arrivée est à l'abri dans une copie en attendant).
- **À changer :** moyen pour chacun.

### 2.7 Supprimer et annuler

- **Choisi :** tu as 8 secondes pour annuler. Si tu fermes l'app pendant ce temps, la suppression est confirmée à l'ouverture suivante. Un deuxième bandeau confirme la suppression précédente.
- **À changer :** facile.

### 2.8 « Seulement en Wi-Fi »

- **Choisi :** « Wi-Fi » veut dire « réseau sans limite de données » d'après Android. Un partage de connexion marqué « limité » compte donc comme des données mobiles, et un câble réseau comme du Wi-Fi.
- **Pourquoi :** c'est le sens utile du réglage : ne pas dépenser le forfait.
- **À changer :** facile.

### 2.9 Le verrou de l'app

- **Choisi :** le code, le schéma ou l'empreinte du téléphone est demandé à l'ouverture, et au retour dans l'app après plus d'une minute. Quand le verrou est actif, les notes n'apparaissent ni dans les captures d'écran ni dans l'aperçu des apps récentes. Si le téléphone n'a aucun code, le réglage reste éteint et l'explique.
- **Pourquoi :** une minute évite de redemander le code quand on sort copier un texte dans une autre app.
- **Autres possibilités :** redemander à chaque retour ; un code propre à l'app (à retenir en plus).
- **À changer :** facile pour le délai et les captures d'écran ; coûteux pour un code propre à l'app.

### 2.10 Se déconnecter

- **Choisi :** les notes sont effacées du téléphone ; les réglages et les couleurs des catégories sont gardés. Si le réseau est là, l'app demande au serveur de retirer son mot de passe d'application.
- **Autres possibilités :** tout remettre à zéro.
- **À changer :** facile.

### 2.11 Se reconnecter

- **Choisi :** si le serveur refuse la connexion (mot de passe d'application retiré), « Se reconnecter » relance la connexion sans effacer les notes. Se connecter à un **autre** compte efface les notes du précédent.
- **Limite connue :** si le serveur donne ton nom tantôt comme un courriel, tantôt comme un identifiant, l'app croit à un autre compte et efface les notes pas encore envoyées.
- **À changer :** moyen.

### 2.12 La connexion

- **Choisi :** seules les adresses en `https://` sont acceptées (ajouté tout seul si tu ne le tapes pas). L'app attend jusqu'à 20 minutes que tu termines dans le navigateur, même si elle est fermée entre-temps.
- **Pourquoi :** en `http://`, le mot de passe d'application voyagerait en clair.
- **Ce que ça change pour toi :** un Nextcloud de maison sans `https` ne marche pas.
- **À changer :** facile, mais déconseillé.

### 2.13 La recherche

- **Choisi :** tous les mots tapés doivent être dans la note (titre, texte ou nom de catégorie), sans tenir compte des majuscules ni des accents (« creme » trouve « crème »). Trois tris : plus récentes, plus anciennes, de A à Z ; le tri choisi est gardé.
- **Autres possibilités :** un seul des mots suffit ; la phrase exacte.
- **À changer :** facile.

### 2.14 Recevoir un texte d'une autre app

- **Choisi :** « Partager » un texte depuis une autre app vers Indiana Notes ouvre une nouvelle note avec ce texte. Ce n'était pas dans le cahier des charges ; l'app d'origine le fait.
- **À changer :** facile à retirer.

### 2.15 « Partager le texte »

- **Choisi :** le texte part sans les symboles Markdown (les cases deviennent ☐ et ☑).
- **Autres possibilités :** envoyer le Markdown brut.
- **À changer :** facile.

### 2.16 Renommer une catégorie

- **Choisi :** changer le nom dans la fiche renomme la catégorie pour toutes ses notes (et ses sous-catégories) ; la couleur suit le nouveau nom.
- **À changer :** facile.

### 2.17 Les règles fines de l'éditeur

Elles viennent du prototype ; celles-ci n'étaient pas dans la liste du § 6.6 :

- Entrée à la fin d'un titre donne un paragraphe normal ; Entrée au tout début d'un titre le pousse vers le bas.
- Retour arrière au début d'un titre ou d'une citation le change en texte normal (comme pour une liste).
- Coller plusieurs lignes dans une liste crée un élément par ligne.
- Le bouton « bloc de code » sur plusieurs paragraphes sélectionnés en fait un seul bloc.
- Un appui sous un bloc de code qui termine la note ajoute une ligne de texte pour pouvoir continuer.
- **Le gras se met sur du texte sélectionné.** Il n'y a pas de « gras pour ce que je vais taper ».
- Annuler et rétablir remontent jusqu'à 200 actions ; les frappes qui se suivent comptent pour une action (une pause de 0,7 s en commence une autre). L'historique est oublié en quittant la note.
- Une adresse de lien tapée sans `https://` le reçoit.
- **À changer :** moyen pour chacune (les essais de l'éditeur sont à adapter).

### 2.18 Ce que l'éditeur ne comprend pas reste tel quel

- **Choisi :** tableaux, images, HTML, listes écrites avec `*`, titres soulignés, liens « de référence » : la ligne s'affiche en texte brut, avec ses symboles, et n'est **jamais réécrite** tant que tu n'y touches pas. Une ligne que tu ne modifies pas ressort identique au caractère près.
- **Pourquoi :** c'est la promesse « ouvrir puis refermer une note ne modifie pas son texte ».
- **Ce que ça change pour toi :** une liste écrite avec `*` dans une autre app s'affiche avec son étoile, pas avec une puce.
- **À changer :** moyen de reconnaître plus de formes (chaque forme en plus est un risque d'abîmer une note).

### 2.19 Ce que tu tapes est protégé

- **Choisi :** un symbole tapé (`#`, `*`, `_`, `[`…) est enregistré avec une barre devant (`\#`) pour rester du texte, seulement là où il aurait un effet. Une ligne de code qui commence par trois accents graves reçoit une espace devant.
- **À changer :** moyen.

### 2.20 La langue par défaut

- **Choisi :** l'app est en français sur un téléphone en français, en anglais partout ailleurs.
- **À changer :** facile.

---

## 3. La technique

### 3.1 La mise en forme du texte est écrite dans l'app, sans bibliothèque Markdown

- **Choisi :** l'app lit et écrit le Markdown elle-même. Chaque ligne garde son texte d'origine ; elle n'est réécrite que si tu la modifies, et l'app relit alors ce qu'elle vient d'écrire pour vérifier qu'elle retrouve la même chose.
- **Pourquoi :** les bibliothèques réécrivent toute la note à leur façon (une liste `*` devient `-`, etc.), ce qui casse la règle « pas un caractère changé ».
- **Autres possibilités :** une bibliothèque Markdown (commonmark, markwon) plus une couche de comparaison.
- **Ce que ça change pour toi :** des notes jamais abîmées ; en échange, moins de formes reconnues (voir 2.18).
- **À changer :** coûteux (c'est le cœur de l'app, avec plus de 100 essais).

### 3.2 L'éditeur est un seul champ de texte, habillé

- **Choisi :** toute la note est dans un seul champ de texte d'Android ; les puces, les cases, la barre des citations et le fond du code sont dessinés autour.
- **Pourquoi :** on peut sélectionner sur plusieurs paragraphes, et le clavier, la correction et le copier-coller marchent comme partout.
- **Autres possibilités :** un champ par paragraphe (sélection impossible d'un paragraphe à l'autre) ; une page web cachée dans l'app (comme le prototype, mais plus lourd et moins bien intégré).
- **Limites connues :** une note très longue (des dizaines de pages) peut ralentir la frappe ; le retour arrière du clavier tactile tout au début de la note ne peut pas changer une liste en texte (il faut passer par la barre d'outils) ; le retour à la ligne s'affiche comme une espace invisible en fin de paragraphe.
- **À changer :** coûteux.

### 3.3 Peu de bibliothèques

- **Choisi :** pas de Room (la base est écrite à la main), pas d'OkHttp ni de Retrofit (les appels réseau utilisent ce qu'Android fournit), pas de bibliothèque de navigation, pas de bibliothèque d'icônes, pas de bibliothèque d'empreinte digitale (l'app parle directement à Android). Sont utilisés : Kotlin, Jetpack Compose et Material 3, kotlinx.serialization (lecture des réponses du serveur), le kit graphisme. WorkManager (les réveils en arrière-plan) a été retiré avec la synchronisation en arrière-plan (2.4).
- **Pourquoi :** moins de code des autres à surveiller et à mettre à jour, un APK plus léger, aucune dépendance à Google.
- **Ce que ça change pour toi :** rien de visible.
- **À changer :** moyen pour chacune.

### 3.4 Le mot de passe d'application est chiffré par le téléphone

- **Choisi :** il est chiffré avec une clé gardée par Android (« Keystore »), que l'app elle-même ne peut pas lire. Si un téléphone ne sait pas le faire, rien n'est écrit et il faut se reconnecter à chaque lancement.
- **À changer :** moyen.

### 3.5 Les notes ne sont pas dans les sauvegardes d'Android

- **Choisi :** la sauvegarde automatique d'Android est coupée pour l'app.
- **Pourquoi :** les notes sont déjà sur ton serveur ; les copier ailleurs serait contraire à « rien d'autre ne sort du téléphone ».
- **Ce que ça change pour toi :** sur un nouveau téléphone, tu te reconnectes et les notes reviennent du serveur ; les couleurs des catégories sont à refaire.
- **À changer :** facile.

### 3.6 Versions d'Android

- **Choisi :** Android 8.0 au minimum, comme The French Tchou.
- **À changer :** facile de monter, moyen de descendre.

### 3.7 Le nom technique de l'app et l'APK d'essai

- **Choisi :** l'app s'appelle `io.github.auborddulit.indiananotes`. Sans la vraie clé de signature (demandes de fusion), l'APK est l'app « ….indiananotes.dev », signée avec la clé d'essai publique du kit : elle s'installe **à côté** de la vraie. Les versions sont numérotées 0.1.N (N = numéro de fabrication).
- **À changer :** **coûteux** une fois l'app publiée : changer le nom technique ou la clé oblige tout le monde à désinstaller puis réinstaller.

### 3.8 La clé de signature de la vraie app

- **Choisi :** la fabrication attend quatre secrets GitHub, comme The French Tchou : `INDIANA_KEYSTORE_BASE64`, `INDIANA_KEYSTORE_PASSWORD`, `INDIANA_KEY_ALIAS`, et le mot de passe de la clé (le même que celui du fichier). Ils existent, et l'empreinte de la clé est notée dans le workflow : un APK signé autrement n'est pas publié.
- **À changer :** **coûteux** après la première publication (voir 3.7).

### 3.9 La protection contre les conflits dépend du serveur

- **Choisi :** l'app demande au serveur de refuser un envoi si la note a changé entre-temps. Cela n'existe que dans l'app serveur Notes assez récente (API 1.2 et plus). Sur un serveur plus ancien, le dernier envoi gagne, comme dans l'app d'origine.
- **À changer :** rien à changer côté app.

### 3.10 Les essais automatiques

- **Choisi :** tout ce qui ne dépend pas d'Android (Markdown, éditeur, recherche, dates, synchronisation) est séparé des écrans et essayé seul (`outils/tests-jvm`, 252 essais). Les écrans, la base, les réglages et le démarrage de l'app sont essayés sur un « faux Android » (Robolectric), qui dessine aussi chaque écran en image (Roborazzi). Ces deux bibliothèques ne servent qu'aux essais : elles ne sont pas dans l'APK. La fabrication utilise Java 21.
- **À changer :** facile.

### 3.11 Divers

- L'app se présente au serveur sous le nom « Indiana Notes (Android) ».
- L'app n'écrit rien dans le journal du téléphone : ni adresse, ni mot de passe, ni contenu de note.
- Les réglages et les couleurs des catégories sont dans un petit fichier de préférences du téléphone ; les notes dans une base SQLite, lues d'un coup au lancement.
- L'APK n'est pas « réduit » (pas de R8) : il pèse environ 8 Mo. Le réduire demanderait des essais sur téléphone.
- Le kit est branché en sous-module Git, à sa version du jour.
- **À changer :** facile pour chacun.

---

## 4. Les écarts

### 4.1 Ce qui diffère des maquettes

| Maquette | Écart | Pourquoi |
|---|---|---|
| 4 (bulle) | La bulle a une deuxième ligne (Couper, Copier, Coller, Tout sélectionner) quand Android propose ces actions. | Voir 1.1. |
| 4, 5 (cases) | Les cases de l'éditeur ont des coins un peu plus ronds, et leur zone d'appui fait 48 dp de large mais seulement la hauteur de la ligne. | Deux cases qui se suivent ne doivent pas se chevaucher. C'est en dessous de la règle des 48 dp en hauteur. |
| 7 (Markdown) | Pas d'espace en plus au-dessus des titres, et la barre verticale des citations n'est pas dessinée : la ligne est seulement en italique gris. | Le mode Markdown montre le texte brut, ligne à ligne. |
| 8 (catégorie) | Le champ « Nom » est gris avec un contour, pas blanc. | Un seul modèle de champ de saisie dans toute l'app. |
| 9, 11, 13, 15 | Le panneau d'une note, le bandeau, À propos et l'accueil vide suivent les maquettes 14 à 20 du kit. | Voir § 7. |
| 14 (connexion) | Le champ d'adresse est vide, avec `https://cloud.exemple.org` en exemple grisé. | Une adresse d'exemple ne doit pas être envoyée par erreur. |

Les autres écrans ont été comparés aux maquettes à partir d'images fabriquées par les essais (clair et sombre), pas sur un téléphone.

### 4.2 Ce qui diffère du cahier des charges

- **§ 8.2 Synchronisation « de temps en temps en arrière-plan » :** retirée à ta demande (2.4).
- **§ 9.1 Taille du texte :** l'éditeur seulement (1.15).
- **§ 6.2 :** les listes numérotées et le texte barré sont mis en forme en plus (1.18).
- **§ 6.5 :** la bulle contient aussi couper, copier, coller (1.1).
- **§ 11 (zones d'appui de 48 dp) :** les cases à cocher de l'éditeur font la hauteur de leur ligne (4.1).
- **En plus du cahier des charges :** recevoir un texte partagé (2.14), les captures d'écran bloquées quand le verrou est actif (2.9).

### 4.3 Ce qui manque au kit (contourné dans l'app, tickets à ouvrir)

Les tickets restants sont rédigés dans [`TICKETS-KIT.md`](TICKETS-KIT.md), prêts à être ouverts dans le dépôt du kit. Aucun n'a été ouvert.

Le kit n'a pas été modifié. Chaque contournement prend ses couleurs dans le kit et porte un commentaire dans le code.

1. **Carte teintée** : ticket existant `kit-graphisme-app#10`. Contournée par le composant `TuileNote`.
2. **Couleur de surlignage** (recherche) : la teinte douce « Genêt » en attendant.
3. **Icônes** : étoile pleine, fermer, liste, tuiles, lien, code, citation, case, annuler, rétablir, hors ligne, verrou.

### 4.4 Ce qui n'est pas fait, ou pas vérifié

- **Rien n'a tourné sur un vrai téléphone**, ni contre un vrai serveur Nextcloud. Tout a été vérifié par des essais automatiques et par des images des écrans.
- Le vrai clavier d'un téléphone (correction automatique, saisie par glissement, dictée) n'a pas été essayé avec l'éditeur. C'est le plus grand risque.
- Le verrou (code, empreinte), le chiffrement du mot de passe d'application et l'ouverture du navigateur pour la connexion ne peuvent pas être essayés hors d'un téléphone.
- La fenêtre « Cette note a changé à deux endroits » a été essayée bouton par bouton et contre un faux serveur, mais pas dans une vraie situation de conflit sur un téléphone.
- TalkBack et les très grandes tailles de police n'ont pas été essayés ; les descriptions des boutons sont en place.
- Les adresses tapées dans une note ne sont pas cliquables tant qu'on n'en fait pas un lien.
- Pas de mise en page particulière pour tablette ou pour le téléphone couché.
- Pas de widget, pas de pièces jointes, pas d'images affichées (hors cahier des charges).

## 5. La palette Conflent (31 décembre 2026)

- **Choisi :** le propriétaire a changé les 6 accents du kit : Grenat, Abricot, Genêt, Sapin, Torrent, Gentiane. Une couleur déjà choisie, pour l'app ou pour une catégorie, devient celle qui la remplace : Sarcelle → Torrent, Bleu → Gentiane, Prune → Grenat, Cuivre → Abricot, Ocre → Genêt, Vert → Sapin.
- **Pourquoi :** les anciennes couleurs étaient ternes en thème clair, et certaines trop proches. Sans la conversion, les catégories auraient perdu leur couleur.
- **À savoir :** les images de `docs/maquettes/` montrent encore l'ancienne palette.
- **À changer :** facile, dans le kit.

## 6. La connexion du kit (31 décembre 2026)

- **Choisi :** la connexion à Nextcloud est maintenant celle du kit (`kit-nextcloud`, guide § 10), écrans et textes compris. L'app garde seulement ce qui est propre aux notes : vérifier que l'app Notes est sur le serveur, et effacer les notes quand on passe à un autre compte.
- **Pourquoi :** la même connexion pour toutes les apps. Indiana Notes est la première à s'en servir.
- **Personne n'a à se reconnecter :** le coffre garde son nom (`coffre`) et sa clé (`indiana_coffre`), et le kit relit l'ancien format.
- **Ce qui change à l'écran :** « Rouvrir la page » est un bouton secondaire, le nom du serveur s'affiche pendant l'attente, et deux messages sont nouveaux (adresse sans `https://`, délai de vingt minutes passé).
- **Sécurité :** les certificats que l'utilisateur a installés lui-même sur le téléphone sont acceptés, pour les serveurs de maison. C'est la règle du kit, décidée par le propriétaire le 30 décembre 2026.
- **Gardé dans l'app :** la carte d'état de l'accueil, qui sert aussi pour le hors ligne et les pannes, et le champ de saisie des liens et des catégories.
- **À changer :** coûteux, puisque le mécanisme de l'app a été retiré.

## 7. Les écrans communs du kit (31 décembre 2026)

- **Choisi :** À propos, « Quoi de neuf », la langue, le bandeau, le panneau du bas, l'accueil vide et la rangée de filtres viennent du kit, d'après ses maquettes 14 à 20, validées par le propriétaire.
- **Pourquoi :** les mêmes écrans dans toutes les apps. Indiana Notes est la première à s'en servir.
- **Ce qui change à l'écran :**
  - le filtre choisi prend la couleur de sa catégorie (demandé par le propriétaire) ;
  - les bibliothèques se déplient dans À propos, au lieu d'un écran à part ;
  - le bandeau reste 8 secondes au lieu de 6 quand il propose « Annuler », se chasse du doigt, et le bouton « Écrire » remonte au-dessus ;
  - sans aucune note, l'accueil n'a plus la rangée de filtres, et le bouton « Écrire » du coin remplace celui du milieu ;
  - le panneau d'une note montre sa catégorie et sa date sous le titre.
- **Chasser le bandeau du doigt confirme la suppression**, comme quand il part tout seul.
- **Gardé dans l'app :** la liste des catégories, avec son crayon et son bouton « Nouvelle catégorie », dans un panneau du kit.
- **À changer :** facile pour les textes ; le reste se change dans le kit.

## 8. La fabrication du kit (31 décembre 2026)

- **Choisi :** la version, la signature, la copie du journal et les réglages communs viennent du kit (`gradle/commun/app.gradle`). L'app garde seulement son nom, ses versions d'Android et ses bibliothèques.
- **Pourquoi :** 17 apps avaient chacune leur version de ce code.
- **Ce qui change :** rien dans l'app. Un texte sans sa traduction arrête la fabrication. L'APK d'essai a une nouvelle clé d'essai : un ancien APK d'essai se désinstalle avant d'installer le nouveau. La vraie app garde sa clé.
- **À changer :** facile.
