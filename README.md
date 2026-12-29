# Indiana Notes

<img src="docs/icon.png" alt="" width="96">

Une app Android pour écrire et retrouver tes notes, rangées sur ton serveur Nextcloud, **sans Google**.

*Sa place est dans un carnet !*

> **Première version, pas encore essayée sur de vrais téléphones.** Garde une copie de tes notes importantes tant qu'elle n'a pas fait ses preuves.

## Ce qu'elle fait

- Des notes en tuiles ou en liste, colorées par catégorie.
- Un éditeur de texte riche : titres, gras, listes, cases à cocher, sans symboles à apprendre. Un mode Markdown reste là pour qui le veut.
- Tout marche hors ligne ; les notes se synchronisent avec ton serveur Nextcloud au retour du réseau.

- Une recherche dans toutes les notes, des favoris, un verrou par le code ou l'empreinte du téléphone.
- Thème clair ou sombre, en français et en anglais.

Le détail est dans [`docs/CAHIER-DES-CHARGES.md`](docs/CAHIER-DES-CHARGES.md), les maquettes dans [`docs/maquettes/`](docs/maquettes/), les choix faits en route dans [`docs/CHOIX.md`](docs/CHOIX.md) et les nouveautés dans [`CHANGELOG.md`](CHANGELOG.md).

## Installer

Il faut Android 8 ou plus récent, et un serveur Nextcloud où l'app **Notes** est installée.

Les APK publiés seront sur la page [Versions](https://github.com/auborddulit/indiana-notes/releases) du dépôt. Chaque demande de fusion fabrique aussi un APK d'essai (« apk-essai »), qui s'installe à côté de la vraie app.

## Fabriquer et essayer

```bash
git clone --recurse-submodules https://github.com/auborddulit/indiana-notes
```

```bash
./gradlew testReleaseUnitTest assembleRelease
```

Ce qui ne dépend pas d'Android (lecture et écriture du Markdown, éditeur, recherche, synchronisation) s'essaie aussi sans SDK Android :

```bash
cd outils/tests-jvm && gradle test
```

## Vie privée

Tes notes vont vers ton serveur Nextcloud, pour les synchroniser entre tes appareils. Rien d'autre ne sort du téléphone : pas de statistiques, pas de publicité.

## Licence

GPL-3.0 ou ultérieure, voir [`LICENSE`](LICENSE).

Indiana Notes est une app non officielle, faite d'après [Nextcloud Notes pour Android](https://github.com/nextcloud/notes-android) (GPL-3.0) et ses contributeurs. Elle n'est ni proposée ni soutenue par Nextcloud.

Le dessin de l'icône (`branding/arcticons/`) est sous CC BY-SA 4.0.

---

## English

An Android app to write and find your notes, stored on your own Nextcloud server, **without Google**.

*It belongs in a notebook!*

**First version, not yet tried on real phones.** Tiles or list, colour-coded categories, a rich text editor with no symbols to learn (and a Markdown mode), search, favourites, offline first, light and dark themes, English and French. It needs Android 8 or newer and a Nextcloud server with the **Notes** app. The specification and design notes are in French, in `docs/`.

Unofficial app, based on [Nextcloud Notes for Android](https://github.com/nextcloud/notes-android) (GPL-3.0) and its contributors. Not affiliated with or endorsed by Nextcloud. Licence: GPL-3.0 or later.
