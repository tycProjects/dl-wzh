# Rapport de tests — UNIVERSAL 0.4

## Tests exécutés

- Compilation Kotlin isolée de `GameFileAuditor`, `GameDetector` et des modèles de console avec des doubles minimaux pour les API Android `ContentResolver` et `Uri` : réussie.
- Lecture d'un fichier de test avec signature NES : réussie.
- Vérification du nombre total d'octets lus : réussie.
- Comparaison du SHA-256 avec le résultat attendu : réussie.
- Détection d'une console différente de celle de la bibliothèque : l'avertissement est correctement déclenché.
- Rejet d'un fichier vide : réussi.

## Limites de validation

- Le projet Android complet n'a pas pu être compilé ici : aucun Android SDK/Android Studio ni exécutable Gradle n'est disponible dans cet environnement, et l'archive source ne contient pas le Gradle Wrapper JAR.
- Aucun test sur téléphone Android réel n'a été effectué.
- Aucun moteur d'émulation n'est inclus dans cette version : elle ne lance pas encore de jeux. Le pont de manette reste une interface prête à être reliée à un moteur futur.

## Conclusion

Les tests ciblés de l'inspecteur de fichiers passent. La compilation Android complète et les essais sur appareil restent à effectuer dans Android Studio.

## 0.6 — vérifications

- Équilibre des accolades/parenthèses contrôlé sur tous les fichiers Kotlin.
- Compilation Android et essai sur téléphone : non effectués ici (pas de SDK/Gradle). À valider dans Android Studio.
- Points à surveiller au premier build : `LocalLifecycleOwner` (lifecycle-runtime-compose 2.8.6), `setPerformanceMode` (API 26+), signature du listener audio de `NESView`.

## 0.7 — vérifications

- Équilibre des accolades/parenthèses contrôlé sur tous les fichiers Kotlin.
- Import ZIP : extraction, détection et suppression des copies non testés sur appareil.
- Compilation et lancement réel de PPSSPP / DuckStation / NetherSX2 : non effectués ici (pas de SDK, pas d'appareil). À valider sur téléphone, avec chaque émulateur installé.
- Points à surveiller : noms d'activité et extra `bootPath` selon la version de l'émulateur ; transmission de l'URI du fichier (droit de lecture) pour les gros ISO.

## 0.8 — vérifications

- Équilibre des accolades/parenthèses contrôlé sur tous les fichiers Kotlin ; aucun compilateur Kotlin ni SDK Android disponible ici.
- Non testés sur appareil : import multiple, annulation d'extraction, lecture aux offsets Xbox (`UriRangeReader`), détection de vrais disques Xbox / Xbox 360 (aucun disque disponible ici).
- Les offsets XDVDFS (0, 0x18300000, 0xFD90000, 0x2090000) et le descripteur de volume (racine à 0x14 / taille à 0x18) suivent le format publié ; à confirmer avec de vrais dumps.

## 0.9 — vérifications

- Tests JUnit écrits (`DetectionTest`, `XboxProbeTest`) mais **non exécutés ici** : pas de compilateur Kotlin ni de Gradle. Leurs résultats attendus ont été vérifiés à la main contre le code.
- Équilibre des accolades contrôlé sur tous les fichiers Kotlin.
- Non testés sur appareil : import de dossier (SAF), grille, avance rapide NES, lancement de Dolphin / melonDS / Flycast.
- À surveiller au premier build : surcharges `items` (liste + grille) dans `Screens.kt`, `produceState`, `GridItemSpan`.

## 1.0 bêta — vérifications

- Équilibre des accolades, parenthèses et crochets contrôlé sur tous les fichiers Kotlin (script).
- Tests JUnit ajoutés (`DetectionTest`) : Game Gear / Master System, en-tête SNES, Famicom Disk System, Wii U / Switch / GCZ par extension, types d'archives (ZIP, 7z, GZ). **Non exécutés ici** : pas de compilateur Kotlin ni de Gradle ; résultats vérifiés à la main contre le code.
- Non testés (ni compilés) : extraction 7z, import GZ, import par partage / « Ouvrir avec », jaquettes, « Retirer les jeux introuvables », lancement de chaque émulateur Nintendo / SEGA ajouté.
- À surveiller au premier build : `SevenZFile(SeekableByteChannel)` (déprécié mais présent dans commons-compress 1.26), `IntentCompat.getParcelableArrayListExtra`, `produceState` dans `Cover`, résolution de `com.suzukiplan:nes-emulator-android` sur le dépôt Verve.
