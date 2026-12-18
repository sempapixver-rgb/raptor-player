# Plataformas Raptor

Separação real por plataforma. Android, Fire TV e Sony/Google TV são **módulos Gradle independentes** (`platforms/<plataforma>`), cada um com seu próprio `src/` e build. As demais plataformas têm código em projetos próprios na raiz e suas pastas documentam/apontam para ele.

| Plataforma | Pasta | Código | Workflow de build | Release / Downloader |
|---|---|---|---|---|
| Android (celular/TV Box) | `platforms/android` | `platforms/android/src/main/` | `build-platform-modules.yml` | `android-latest` → `Raptor-release.apk` — código **3334200** |
| Fire TV / Fire OS | `platforms/firetv` | `platforms/firetv/src/main/` | `build-firetv-module.yml` | `firetv-latest` → `Raptor-FireTV.apk` — código **6644756** |
| Sony / Google TV / TCL | `platforms/sony` | `platforms/sony/src/main/` | `build-platform-modules.yml` | `sony-latest` → `Raptor-SonyTV.apk` — código **3825898** |
| LG webOS | `platforms/webos` | `tv-webos/` | `webos.yml`, `webos-store.yml` | sem IPK publicado (aguarda autorização/teste) |
| Samsung Tizen | `platforms/tizen` | `tv-tizen/` | `tizen.yml`, `tizen-store.yml` | sem upload (loja) |
| Roku | `platforms/roku` | `tv-roku/` (incompleto) | — | sem release |
| Vega | `platforms/vega` | `vega/` | `build-vega.yml` | não reenviar sem autorização |
| Xbox | `platforms/xbox` | `xbox/` | `build-xbox.yml` | sem release |
| iOS | `platforms/ios` | `ios/` | — | sem release |
| Loja Android | `platforms/store` | `app/` (flavor `store`) | `android-store.yml` | `store-review` (intocado) |
| PC | `platforms/pc` | `raptor_pc.py` | — | sem release |

## Downloads por plataforma

- **Fire TV / Fire Stick:** código `6644756` → baixa **somente** `Reptor-FireTV.apk` (alias do APK corrigido dentro de `apk-latest`). Também existe a release exclusiva `firetv-latest` com apenas `Raptor-FireTV.apk`.
- **Android:** código `3334200` → baixa **somente** `Raptor-release.apk` (`android-latest`).
- **Android TV / Google TV / TCL:** código `3825898` → baixa **somente** `Raptor-SonyTV.apk` (`sony-latest`).

> Códigos novos para as releases exclusivas exigem captcha no site da AFTVnews e não podem ser criados por automação. Os códigos atuais já apontam para um arquivo específico de cada plataforma.

> `store-review` permanece intacto. Netlify não foi mexida. Nada é publicado em lojas sem autorização.
