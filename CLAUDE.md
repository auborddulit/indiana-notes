# Règles pour les conversations de développement

Indiana Notes est une app Android de notes pour Nextcloud, écrite en Kotlin et Jetpack Compose avec le kit graphisme d'auborddulit. Le propriétaire du dépôt **n'est pas développeur** : il travaille depuis le navigateur et essaie les APK sur son téléphone (CalyxOS, sans services Google).

## À lire avant de coder

1. `docs/CAHIER-DES-CHARGES.md` : ce que l'app doit faire. Les maquettes sont dans `docs/maquettes/`, le prototype de l'éditeur dans `docs/prototype-editeur/`.
2. `docs/CHOIX.md` (quand il existe) : les choix déjà faits, pour ne pas les défaire sans le dire.
3. Dans le kit (`kit-graphisme-app/`, sous-module Git) : `GUIDE-DE-STYLE.md` et `BRANCHER-LE-KIT.md`.

## Parler au propriétaire

- En **français simple**, sans jargon. Un mot technique nécessaire est expliqué en une demi-phrase.
- **Un choix à confirmer se pose par clic** : des réponses à cliquer, celle qui est recommandée en premier avec « (recommandé) », une explication claire de ce que chaque réponse change pour lui, et une maquette quand le choix se voit à l'écran.
- **Compte rendu en fin de tâche** : ce qui change pour l'utilisateur, ce qui a été vérifié, ce qui ne l'a pas été, ce qu'il doit essayer sur son téléphone.

## À respecter

- **Tout choix qui n'était pas écrit** dans le cahier des charges ou dans un ticket s'ajoute à `docs/CHOIX.md` : ce qui a été choisi, pourquoi, les autres possibilités, facile ou coûteux à changer.
- **Une maquette validée avant tout changement d'écran** qui n'a pas déjà sa maquette.
- **Aucune couleur écrite dans un écran** : tout vient du kit.
- **Aucun service Google**, uniquement des bibliothèques libres.
- **Textes en anglais et en français**, qui tutoient l'utilisateur. Aucun texte en dur dans le code.
- **Dépôt public** : aucun secret, aucune donnée personnelle. Données fictives dans les tests et les exemples. Jamais de mot de passe ni de contenu de note dans les journaux.
- **En français** : messages de commit (à l'impératif, une idée par commit), tickets et demandes de fusion.
- **Une demande de fusion par ticket ou par tâche**, qui dit ce qui a été testé et ce qui ne l'a pas été. La fabrication GitHub Actions doit être verte ; ne jamais affaiblir un test pour la faire passer.
- **Journal `CHANGELOG.md`** : tout changement visible par l'utilisateur y a sa ligne, sous `### Français` et sous `### English`.
- Le kit ne se modifie pas depuis ce dépôt. Un manque du kit devient un ticket dans `auborddulit/kit-graphisme-app`.

## Compiler et tester

S'il n'y a pas de SDK Android dans l'environnement de travail, les écrans ne se compilent que par la vérification de la demande de fusion (« Fabrication »). Ce qui ne dépend pas d'Android (lecture et écriture du Markdown, règles de synchronisation) se teste sur place : garder ce code séparé des écrans pour que ce soit possible, comme le fait The French Tchou avec `outils/tests-jvm/`.
