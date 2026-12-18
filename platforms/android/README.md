# Android (celular / TV Box) — módulo separado

Esta pasta contém **somente o app Android**. É um módulo Gradle independente (`:platforms:android`).

- **Código:** `platforms/android/src/main/java/com/raptor/player/`
- **Manifesto:** `platforms/android/src/main/AndroidManifest.xml`
- **Build:** `.github/workflows/build-platform-modules.yml` (GitHub Actions, artefato `Raptor-android-modulo`)
- **Pacote:** `com.raptor.player`, minSdk 23, targetSdk 35
- **Downloader:** código **3334200** → `android-latest` (`Raptor-release.apk`, somente Android)

## Origem do código
Copiado do flavor `mobile` commitado (`app/src/mobile` + `app/src/shared` + `app/src/common`), sem alterações de comportamento. `BuildConfig.FLAVOR = "mobile"` reproduz exatamente o build antigo.
