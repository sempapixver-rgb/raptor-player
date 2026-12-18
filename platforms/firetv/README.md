# Fire TV / Fire OS — módulo separado

Esta pasta contém **somente o app do Fire TV / Fire OS**. É um módulo Gradle independente (`:platforms:firetv`).

- **Código:** `platforms/firetv/src/main/java/com/raptor/player/` (código Fire TV + compartilhado, sem código mobile)
- **Manifesto:** `platforms/firetv/src/main/AndroidManifest.xml`
- **Build:** `.github/workflows/build-firetv-module.yml` (GitHub Actions, artefato `Raptor-FireTV-modulo`)
- **Pacote:** `com.raptor.player.firetv`, minSdk 21 (Fire Stick antigo), targetSdk 35
- **Downloader:** código **6644756** → release `apk-latest` (`Raptor-FireTV.apk`)

## Correção do travamento
Mecânica dos APKs de referência (`base.apk` e Smart IPTV), obtida por jadx headless:
- buffers curtos 2500/15000,
- sem reload automático no erro/watchdog,
- cookies `ACCEPT_ORIGINAL_SERVER` + User-Agent,
- retomada preservada antes do `release()`.
