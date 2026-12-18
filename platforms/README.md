# Plataformas Raptor

Separação do projeto por plataforma. Cada pasta descreve **onde está o código**, **qual workflow compila** e **onde fica o artefato**. O código-fonte continua nos caminhos originais para não quebrar os builds; esta é a camada de organização/documentação por plataforma.

| Plataforma | Pasta | Código | Workflow de build | Artefato (Actions) | Release/Downloader |
|---|---|---|---|---|---|
| Android (celular) | `platforms/android` | `app/` (flavor `mobile`) | `build.yml`, `build-cloud.yml` | `Raptor-debug`, `raptor-apks-test` | sem release (removido) |
| Fire TV / Fire OS | `platforms/firetv` | `app/` (flavor `firetv`) | `build.yml`, `build-cloud.yml`, `android-store.yml` | `raptor-apks-test`, `Raptor-Android-Store` | sem release (removido) |
| Sony / Google TV / TCL | `platforms/sony` | `app/` (flavor `sony`) | `build.yml`, `build-cloud.yml` | `raptor-apks-test` | sem release (removido) |
| LG webOS | `platforms/webos` | `tv-webos/` | `webos.yml`, `webos-store.yml` | `Raptor-webOS`, `Raptor-webOS-Store` | sem release (removido) |
| Samsung Tizen | `platforms/tizen` | `tv-tizen/` | `tizen.yml`, `tizen-store.yml` | `Raptor-Tizen`, `Raptor-Tizen-Store` | sem upload (loja) |
| Roku | `platforms/roku` | `tv-roku/` (incompleto) | — | — | sem release |
| Vega | `platforms/vega` | `vega/` | `build-vega.yml` | `Raptor-Vega-vpkg` | não reenviar sem autorização |
| Xbox | `platforms/xbox` | `xbox/` | `build-xbox.yml` | `Raptor-Xbox-MSIX` | sem release |
| iOS | `platforms/ios` | `ios/` | — | — | sem release |
| Loja Android | `platforms/store` | `store/`, `app/` (flavor `store`) | `android-store.yml` | `Raptor-Android-Store` | `store-review` (intocado) |

> **Downloader:** os assets de `apk-latest` e `webos-latest` foram removidos em 18/12/2026. Nada é publicado automaticamente nesta branch. `store-review` permanece intacto.
