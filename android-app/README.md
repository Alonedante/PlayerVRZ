# PlayerVRZ — Android Nativo (Reconstruído a partir dos dois ZIPs)

Aplicativo Android nativo original em **Kotlin + Jetpack Compose (Material 3 OLED) + Media3 ExoPlayer + OpenGL ES**, projetado com base em **todos os parâmetros reais, fluxos e padrões** extraídos de `resources.zip` e `sources.zip` — **100% livre de anúncios, rastreadores, cobranças e travas de licença (`pairip`)**.

## O que foi removido totalmente
- AdMob (`APPLICATION_ID`, `AdActivity`, `AdService`, `MobileAdsInitProvider`, `AdGateActivity`).
- Proteção/licenciamento Play (`com.pairip.application`, `LicenseActivity`, `CHECK_LICENSE`).
- Cobrança (`Google Play Billing`, `BILLING`, `ProxyBillingActivity` e bloqueios *Premium* de App Lock e Downloads).
- Telemetria (`Firebase Analytics`, `Crashlytics`, `Measurement`, `AD_ID`, `ACCESS_ADSERVICES_*`).

## Principais módulos e parâmetros reais implementados
- **7 formatos de tela VR**: `flat`, `dome180`, `dome220`, `dome270`, `sphere` (360°), `eac` (EAC 360°), `custom` (60°–360°).
- **Estéreo & 3D**: `mono`, `sbs`, `tb`, `eye_swap`, `half_width`/`half_height` e **Anáglifo vermelho/ciano** em shader GLSL.
- **Óptica manual (Brown-Conrady)**: K1 (`-900..900`), K2 (`-900..900`), K3 (`-300..300`), IPD (`40–80 mm`), distância tela→lente (`20–80 mm`), distância vertical (`20–70 mm`), **FOV global e por lado (`30°–110°`)**, janela/escala/deslocamento por olho, **aberração cromática (`-60..+60`)** e borda suave.
- **Tracking & estabilidade**: presets (`balanced`, `stable`, `responsive`, `custom`), predição de pose (`0–60 ms`), suavização (`0–100%`), correção de drift parado, FPS (`24–240`).
- **Biblioteca, Rede, Web & Offline**: MediaStore local, SMB2/3, SFTP, WebDAV, Jellyfin, Plex, DLNA, HLS/DASH/RTSP, Downloads offline desbloqueados (`DownloadManager`), navegador sandbox (`duckduckgo.com`), Watch Party, Sessão Privada (tema violeta) e Bloqueio Biometria/PIN SHA-256 com salt.

## Como compilar o `.apk`
1. Envie/sincronize este repositório para o GitHub.
2. Abra **Actions → Build PlayerVRZ APK → Run workflow**.
3. Baixe o artefato **`PlayerVRZ-debug-apk`**, extraia o `app-debug.apk` e instale no Android (mínimo Android 8.0 / API 26).
