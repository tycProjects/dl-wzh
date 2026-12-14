# Obtenir l'APK d'UNIVERSAL

L'APK ne peut pas être fourni tout fait : il doit être compilé avec le SDK Android. Trois voies, de la plus simple à la plus technique.

## 1. Depuis le téléphone ou un PC, sans rien installer (GitHub Actions)

1. Crée un dépôt GitHub (privé ou public) et envoie-y **le contenu du dossier `UNIVERSAL`** (le dossier `.github` doit être à la racine du dépôt).
2. Onglet **Actions** → **Construire l'APK** → **Run workflow** (il démarre aussi tout seul à chaque envoi).
3. Attends la fin (≈ 5 à 10 min). Ouvre l'exécution → **Artifacts** → télécharge **UNIVERSAL-apk**.
4. Dézippe, ouvre `app-debug.apk` (ou `app-release.apk`) sur le téléphone, autorise « installer des applications inconnues » pour ton navigateur ou ton gestionnaire de fichiers.

Les deux APK sont signés avec la clé de debug : installables directement, mais pas publiables sur le Play Store.

## 2. Android Studio

1. Installe Android Studio, ouvre le dossier `UNIVERSAL`, laisse Gradle se synchroniser (Internet requis).
2. **Build → Build Bundle(s) / APK(s) → Build APK(s)**. L'APK est dans `app/build/outputs/apk/debug/`.

## 3. Ligne de commande

Prérequis : JDK 17, SDK Android 34 (`ANDROID_HOME` défini).

```
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest  # tests de détection
```

`gradlew` télécharge Gradle 8.9 au premier lancement (pas de `gradle-wrapper.jar` nécessaire).

## Clé de signature personnelle (facultatif)

Définis avant `assembleRelease` : `UNIVERSAL_KEYSTORE` (chemin du .jks), `UNIVERSAL_KEYSTORE_PASSWORD`, `UNIVERSAL_KEY_ALIAS`, `UNIVERSAL_KEY_PASSWORD`. Sans ces variables, la clé de debug est utilisée.

## Si le build échoue

Copie-moi la dernière erreur affichée (dans Actions : l'étape en rouge). Ce projet n'a jamais été compilé dans l'environnement qui l'a généré : les premières erreurs sont normales et se corrigent vite.
