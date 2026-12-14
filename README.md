# UNIVERSAL — Android 1.0 bêta

Base Android native en Kotlin + Jetpack Compose pour une plateforme multi-systèmes. **Pour obtenir l'APK : voir `BUILD_APK.md`.**

## Nouveautés 1.0 bêta — tous les jeux Nintendo, plus d'imports, corrections

**Nintendo complet**
- Consoles ajoutées : Famicom Disk System, Virtual Boy, Wii U (en plus de NES, SNES, Game Boy / Color / Advance, DS, 3DS, N64, GameCube, Wii, Switch). Game Gear (SEGA) est maintenant reconnue au lieu d'être refusée.
- Moteurs externes pilotés (un émulateur par console, à installer séparément) : Snes9x EX+ (SNES), GBC.emu / mGBA (GB, GBC), GBA.emu / mGBA / Pizza Boy (GBA), NES.emu (FDS), Mupen64Plus FZ (N64), Azahar / Lime3DS / Citra (3DS), Eden ou équivalent (Switch), MD.emu (Master System, Game Gear, Mega Drive), Saturn.emu / Yaba Sanshiro 2 (Saturn), en plus de Dolphin, melonDS, PPSSPP, DuckStation, NetherSX2 et Flycast. La NES reste jouable dans l'app.
- Wii U et Virtual Boy : importées et classées, pas d'émulateur Android à piloter pour l'instant.
- Détection par le contenu : en-tête SNES (somme de contrôle, avec ou sans en-tête de copieur), Famicom Disk System, Wii U (WUD / WUX), Game Gear / Master System (code de région). Nouvelles extensions : FDS, VB, WUD, WUX, RPX, WUA, GCZ, TGC, WAD, DSi, NDD, NRO, NSO, NCA, NSZ, XCZ, CDI, GG.
- Le nom du lanceur est celui de l'émulateur réellement installé (si plusieurs sont possibles).
- **« Ouvrir avec une autre application… »** sur chaque jeu non NES : sélecteur Android, pour n'importe quel émulateur non listé.

**Imports**
- Archives **7z** et fichiers **GZ** (en plus du ZIP) : fichiers, dossiers, sélection multiple.
- **« Ouvrir avec UNIVERSAL »** et **« Partager »** depuis un gestionnaire de fichiers : le jeu est copié dans l'app (accès temporaire sinon) puis détecté.
- Menu **Importer** : fichiers / dossier entier / rescanner le dossier.
- **Jaquettes** : image choisie par jeu (JPG, PNG, WebP), recadrée en carré, affichée en liste et en grille.
- Réglages : **« Retirer les jeux introuvables »** (fichier supprimé ou accès perdu).
- Un CUE sélectionné avec son BIN n'affiche plus d'erreur ; plusieurs jeux avec CUE dans une même archive ne perdent plus leurs pistes.

**Corrections**
- Un fichier illisible pendant un import multiple pouvait faire planter l'app ; chaque fichier est maintenant isolé et signalé.
- Messages d'erreur d'archive : mot de passe, corrompue, mémoire insuffisante, format non géré.
- Vérification du fichier : le bouton ne reste plus bloqué après un redémarrage de l'app.
- Manifeste : sauvegarde automatique désactivée (la bibliothèque et les copies de jeux n'ont pas à partir dans le cloud), grosse mémoire autorisée pour les archives volumineuses, lancement unique de l'activité.
- Build : signature release avec la clé de debug (APK installable), lint non bloquant, exclusions de doublons META-INF, workflow GitHub Actions, lanceur `gradlew` sans jar.

**À valider sur téléphone** (non testé ici : pas de SDK ni d'appareil) : noms de paquets et intents de chaque émulateur (tous dans `data/Engine.kt`), extraction 7z, partage depuis un gestionnaire de fichiers, compilation au premier build.

## Nouveautés 0.9 — plus de consoles, dossiers, grille, tests

- **Moteurs externes ajoutés** : Dolphin (GameCube / Wii), melonDS (Nintendo DS), Flycast (Dreamcast). `ExternalEngine` est généralisé (action, activité optionnelle, extras avec `{uri}`) ; si l'intent propre à l'émulateur échoue, un second essai ouvre le fichier avec « Ouvrir avec » restreint à son paquet, puis l'émulateur seul.
- **Import de dossier** : choisis un dossier, tous les jeux et ZIP des sous-dossiers sont importés ; « Rescanner » (Réglages) n'ajoute que les nouveautés.
- **Doublons par empreinte** (taille + 1 Mo de début + 1 Mo de fin) : le même jeu sous un autre nom ou un autre chemin est repéré.
- **Stockage** (Réglages) : espace occupé par les copies extraites des ZIP, nettoyage des copies inutiles.
- **Bibliothèque** : affichage en grille ou en liste (mémorisé), temps de jeu total.
- **NES** : avance rapide ×3 (bouton dans la barre du haut, sans son), option « Inverser A et B » pour les manettes.
- **Tests unitaires** (`app/src/test`) : détection des consoles, disques Xbox / Xbox 360 simulés, nettoyage des titres, empreinte. Lancement : `./gradlew test` après ajout du Gradle Wrapper.

**À valider sur téléphone** : les intents de Dolphin (`AutoStartFile`), melonDS (`LAUNCH_ROM`, extra `uri`) et Flycast sont issus de conventions de lanceurs connues, non testés ici ; ils sont tous dans `data/Engine.kt`.

## Nouveautés 0.8 — import renforcé, Xbox, corrections

**Import**
- Sélection multiple : plusieurs fichiers (ISO, ZIP, ROM…) en une fois, traités l'un après l'autre, avec un seul message de bilan (ajoutés / déjà présents / refusés).
- ZIP : progression en Mo, bouton **Annuler** (tout ce qui a été extrait est supprimé), contrôle de l'espace disque, message clair pour une archive protégée par mot de passe ou corrompue, ZIP renommé reconnu par sa signature.
- Titres nettoyés : « Game_Name (USA) [!].iso » devient « Game Name » ; les mentions Disc/CD sont gardées.
- Avertissement si Android ne conserve pas l'accès à un fichier après redémarrage.

**Xbox / Xbox 360**
- Les disques XDVDFS sont reconnus même quand leur repère est loin dans le fichier (images « redump », XGD1/XGD2/XGD3) : lecture ciblée aux offsets 0x10000, 0x18300000, 0xFD90000 et 0x2090000.
- La génération est déduite du fichier racine du disque : `default.xbe` → Xbox, `default.xex` → Xbox 360.
- `.xbe` (signature `XBEH`), `.xex`, `.xiso` et conteneurs Games on Demand reconnus ; les ZIP contenant ces jeux sont pris en charge ; Xbox / Xbox 360 proposées dans le choix manuel pour un disque inconnu.
- Il n'y a pas encore de moteur Xbox : le jeu est importé, classé et vérifiable (SHA-256).

**Corrections**
- Sauvegarde de la bibliothèque : deux sauvegardes concurrentes pouvaient s'écraser dans le mauvais ordre (perte de jeux ou de temps de jeu) ; elles sont maintenant sérialisées et non annulées à la fermeture de l'écran.
- Plusieurs imports lancés en même temps pouvaient se marcher dessus ; message d'import écrasé par le suivant ; ces cas sont réglés par la file séquentielle.
- Les dossiers extraits d'un import interrompu (app tuée) sont nettoyés au démarrage.
- La vérification de fichier ne signale plus « console différente » pour un disque Xbox dont la génération est ambiguë.

## Nouveautés 0.7 — PSP, PS1 et PS2 (moteurs externes)

UNIVERSAL ne contient pas d'émulateur PlayStation intégré : ce sont de gros projets natifs (C++), avec leurs propres licences et BIOS. Cette version les **pilote** : depuis la fiche d'un jeu, un bouton lance l'émulateur installé sur le téléphone et lui transmet le fichier.

| Console | Émulateur externe | BIOS |
|---|---|---|
| PSP | PPSSPP (gratuit ou Gold) | non |
| PS1 | DuckStation | recommandé |
| PS2 | NetherSX2 / AetherSX2 | obligatoire |

- Nouveau `ExternalEngine` + `ExternalLauncher` : détection de l'émulateur installé, lancement par intent (URI du fichier + droit de lecture), repli vers l'ouverture de l'émulateur seul si l'activité attendue est introuvable.
- Étiquettes « Jouable (externe) » / « Émulateur à installer » dans la bibliothèque et la page Consoles ; statut d'installation dans Réglages (rafraîchi au retour dans l'app).
- Temps de jeu estimé : durée entre le lancement et le retour dans UNIVERSAL.
- **Import de ZIP** : un `.zip` est extrait dans le stockage de l'app (`files/games/`), chaque jeu reconnu est détecté et ajouté (plusieurs jeux par archive possibles ; CUE + plusieurs BIN : seule la plus grosse piste est gardée). Les jeux extraits sont transmis aux émulateurs via un `FileProvider`. Retirer un jeu supprime sa copie extraite, jamais l'archive. Les autres archives (7z, rar…) restent refusées.
- Détection : les exécutables PS1 (`PS-X EXE`) sont reconnus.
- Manifest : déclaration `<queries>` (Android 11+) pour voir si les émulateurs sont installés.

**À valider sur téléphone** : les noms d'activité et d'extras (`bootPath`) viennent de conventions connues des lanceurs de jeux, mais n'ont pas pu être testés ici ; ils peuvent varier selon la version de l'émulateur. Ils sont regroupés dans `data/Engine.kt` (un seul endroit à ajuster).

## Nouveautés 0.6 — corrections, moteur NES, commandes, UI

**Bugs corrigés**
- `Engine.kt` : accolade en trop qui empêchait toute compilation.
- Touches : une source d'entrée ne peut plus en écraser une autre (tactile, manette, joystick). Avant, le joystick à zéro relâchait une direction tenue au doigt.
- Touches : croix directionnelle tactile unique (glisser entre directions, diagonales), A+B simultanés, multi-touch réel.
- Touches : la croix « hat » des manettes est prise en charge ; touches inconnues (ex. Retour) non avalées ; plus aucune touche bloquée en quittant l'app.
- Lecteur : plus de plantage possible à la rotation (vue NES réutilisée dans un autre parent) ; état de chargement/erreur non restauré à tort.
- Lecteur : l'écran de jeu n'est plus dans une page scrollable (le défilement annulait les appuis).
- Navigation : le bouton Retour revient à la liste au lieu de quitter l'app.
- Bibliothèque : « dernière partie » et temps de jeu sont enfin enregistrés ; un import fait pendant le chargement n'est plus écrasé.

**Moteur NES**
- Cadence fixe 60,0988 Hz (l'ancienne boucle `delay(16)` ajoutait ce délai au temps de calcul).
- Pause automatique (vidéo, audio, entrées) en arrière-plan et pendant les réglages.
- Audio : faible latence, erreurs de fermeture ignorées, aucune écriture bloquante en pause.
- Écran maintenu allumé, paysage et portrait.

**UI**
- 3 onglets au lieu de 5 + 3 pages fusionnées : Jeux, Consoles, Réglages.
- Carte de jeu entière cliquable, menu ⋮ pour retirer, bouton « Importer » flottant.
- Lecteur plein écran ; taille, opacité et vibration des commandes réglables en direct.

**Mapping manette** : bouton du bas = B NES, bouton de droite = A NES ; L1 = Select, R1 = Start.

## Nouveautés 0.5 — premier moteur réel

- Intégration du moteur open-source **NES Emulator for Android (Cycloa)** via sa bibliothèque Android.
- Premier lancement réel ciblé : ROM NES au format `.nes` avec en-tête iNES valide.
- Boucle d'émulation et affichage vidéo dans l'écran de jeu.
- Sortie audio reliée à `AudioTrack` (PCM mono 44,1 kHz).
- Commandes tactiles NES : croix directionnelle, boutons B et A, Select et Start.
- Appui maintenu et relâchement transmis au moteur ; prise en compte des entrées de manettes Android via `InputBridge`.
- Les autres consoles restent dans la bibliothèque mais n'ont pas encore de moteur.

## Moteur et compatibilité

Le moteur NES est fourni comme dépendance Gradle : `com.suzukiplan:nes-emulator-android:1.5.1`, récupérée depuis le dépôt Maven Verve. Le code amont est GPL-3.0 et repose sur Cycloa. La compatibilité dépend du format de ROM et des mappers pris en charge par cette version du moteur ; tous les jeux NES ne sont donc pas garantis.

Aucun jeu n'est inclus. Importez uniquement des fichiers de jeu que vous êtes autorisé à utiliser (par exemple des copies de vos propres disques). Aucun BIOS ou firmware propriétaire n'est fourni : pour PS1 et PS2, utilisez le BIOS extrait de votre propre console.

## Ouvrir et construire

1. Installer Android Studio, le SDK Android 34 et un JDK 17.
2. Ouvrir le dossier `UNIVERSAL`.
3. Laisser Gradle synchroniser les dépendances (connexion Internet nécessaire pour récupérer le moteur NES).
4. Lancer sur Android 8.0 / API 26 minimum.

Pour l'APK sans Android Studio : voir `BUILD_APK.md` (GitHub Actions, ou `./gradlew assembleDebug`).

Le projet ne contient pas de Gradle Wrapper JAR (`gradlew` télécharge Gradle lui-même). Utilisez une installation Gradle compatible dans Android Studio ou ajoutez le wrapper depuis votre environnement Android Studio avant de construire en ligne de commande.

## Tests effectués dans l'environnement de génération

- Vérification statique de la structure du projet, de la déclaration de dépendance et des composants de commandes.
- Test unitaire isolé du calcul des bits de la manette NES (A, B, Select, Start et directions).
- Vérification de l'archive ZIP et des fichiers de configuration.

**Limite de validation :** Android SDK/Gradle ne sont pas installés dans l'environnement de génération. Le projet n'a donc pas pu être compilé en APK ni exécuté sur un appareil ici. La résolution réelle de la dépendance Maven et le fonctionnement sur téléphone restent à confirmer dans Android Studio.

## Licence

Voir `THIRD_PARTY_NOTICES.md`. La dépendance NES est GPL-3.0 : avant toute distribution d'une application combinée, il faut respecter les obligations GPL-3.0, notamment les notices et la mise à disposition du code source correspondant.
