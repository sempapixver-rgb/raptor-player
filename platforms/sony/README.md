# Sony TV / Google TV / TCL — módulo separado

Esta pasta contém **somente o app Android TV / Google TV**. É um módulo Gradle independente (`:platforms:sony`).

- **Código:** `platforms/sony/src/main/java/com/raptor/player/`
- **Manifesto:** `platforms/sony/src/main/AndroidManifest.xml`
- **Build:** `.github/workflows/build-platform-modules.yml` (GitHub Actions, artefato `Raptor-sony-modulo`)
- **Pacote:** `com.raptor.player.sony`, minSdk 23, targetSdk 35
- **Downloader:** código **3825898** → `sony-latest` (`Raptor-SonyTV.apk`, somente Sony/TCL/Google TV)
- **Obs.:** o TCL do usuário é Google TV e usa este flavor, não Vega.

## Origem do código
Copiado do flavor `sony` commitado (`app/src/firetv` + `app/src/shared` + `app/src/common`), sem alterações de comportamento. `BuildConfig.FLAVOR = "sony"` reproduz exatamente o build antigo.
