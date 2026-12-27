package io.playervrz.app.data

// Complete parameter taxonomy mirroring the reference VR player & browser architecture

enum class ScreenType(val key: String, val label: String, val shortLabel: String) {
    FLAT("flat", "Tela Plana", "Plana"),
    DOME_180("dome180", "Domo 180°", "180°"),
    DOME_220("dome220", "Domo 220°", "220°"),
    DOME_270("dome270", "Domo 270°", "270°"),
    SPHERE_360("sphere", "Esfera 360°", "360°"),
    EAC_360("eac", "EAC 360°", "EAC"),
    CUSTOM("custom", "Pano Personalizado", "Custom")
}

enum class StereoType(val key: String, val label: String, val shortLabel: String) {
    MONO("mono", "2D (Mono)", "2D"),
    SBS("sbs", "3D Lado a Lado (SBS)", "SBS"),
    TB("tb", "3D Topo/Base (TB)", "T/B")
}

enum class ProjectionKind(val key: String, val label: String) {
    NORMAL("normal", "Padrão"),
    FISHEYE("fisheye", "Olho de Peixe")
}

enum class AspectMode(val key: String, val label: String) {
    SOURCE("source", "Auto (fonte)"),
    RATIO_16_9("16_9", "16:9"),
    RATIO_4_3("4_3", "4:3"),
    HALF_WIDTH("half_width", "Um olho de 3D"),
    HALF_HEIGHT("half_height", "Meia altura (T/B como 2D)")
}

enum class OpenVideosIn(val key: String, val label: String) {
    ASK("ask", "Perguntar sempre"),
    VR("vr", "Modo VR"),
    FLAT("flat", "Player 2D"),
    GLASSES("glasses", "Óculos (dividido)")
}

enum class PictureQuality(val key: String, val label: String, val fboScale: Float) {
    COOLER("cooler", "Mais frio (economia)", 0.72f),
    BALANCED("balanced", "Equilibrado", 1.0f),
    SHARPEST("sharpest", "Mais nítido", 1.25f)
}

enum class VrEnvironment(val key: String, val label: String) {
    NONE("none", "Vazio OLED"),
    CINEMA("cinema", "Cinema"),
    CINEMA_EMBER("cinema_ember", "Cinema Âmbar"),
    THEATER("theater", "Teatro"),
    THEATER_MIDNIGHT("theater_midnight", "Teatro Meia-Noite"),
    HOME_THEATER("home_theater", "Home Theater"),
    LOUNGE_DUSK("lounge_dusk", "Lounge Crepúsculo"),
    CAVE_EMBER("cave_ember", "Caverna Âmbar"),
    AMBIENT("ambient", "Ambiente Suave")
}

enum class BackgroundPreset(
    val hex: String,
    val label: String,
    val colorLong: Long,
    val glowColorLong: Long = 0x00000000
) {
    BLACK("#000000", "Preto OLED", 0xFF000000, 0x00000000),
    DARK_GREY("#121212", "Cinza Escuro", 0xFF121212, 0x00000000),
    SOFT_GREY("#2E323C", "Cinza Claro", 0xFF2E323C, 0x33667799),
    WARM_WHITE("#E8E5DF", "Branco Suave", 0xFFE8E5DF, 0x44FFFFFF),
    MIDNIGHT_BLUE("#061229", "Azul Noite", 0xFF061229, 0x442255AA),
    DEEP_RED("#22060B", "Vinho Suave", 0xFF22060B, 0x44AA2233),
    AURORA_GLOW("#050B18", "Efeito Aurora", 0xFF050B18, 0x883882F6),
    EMBER_GLOW("#120804", "Efeito Âmbar", 0xFF120804, 0x88F97316),
    WHITE_HALO("#0B0D12", "Brilho Branco", 0xFF0B0D12, 0x77E2E8F0)
}

enum class FilmLight(val key: String, val label: String, val strength: Float) {
    OFF("off", "Desligada", 0f),
    LOW("low", "Baixa", 0.30f),
    MEDIUM("medium", "Média", 0.60f),
    HIGH("high", "Alta", 0.90f)
}

enum class LensVerticalAlign(val key: String, val label: String) {
    BOTTOM("bottom", "Base"),
    CENTER("center", "Centro"),
    TOP("top", "Topo")
}

enum class TrackingPreset(
    val key: String,
    val label: String,
    val predictionMs: Int,
    val smoothing: Int
) {
    BALANCED("balanced", "Equilibrado", 30, 40),
    STABLE("stable", "Estável", 15, 70),
    RESPONSIVE("responsive", "Responsivo", 45, 20),
    CUSTOM("custom", "Personalizado", 30, 40)
}

enum class AudioDownmix(val key: String, val label: String) {
    AUTO("auto", "Automático"),
    STEREO("stereo", "Estéreo"),
    MONO("mono", "Mono")
}

enum class SubtitleColor(val key: String, val label: String, val colorLong: Long) {
    WHITE("white", "Branco", 0xFFFFFFFF),
    YELLOW("yellow", "Amarelo", 0xFFFFE066),
    CYAN("cyan", "Ciano", 0xFF66F2FF),
    GREEN("green", "Verde", 0xFF73EB8C)
}

enum class TapAction(val key: String, val label: String) {
    RECENTER("recenter", "Recentralizar"),
    MENU("menu", "Abrir/fechar menu"),
    PLAY_PAUSE("play_pause", "Play / Pause"),
    NONE("none", "Nenhuma")
}

enum class ControllerProfile(val key: String, val label: String) {
    STANDARD("standard", "Gamepad padrão"),
    LEFT_HANDED("left_handed", "Canhoto (seek)"),
    MEDIA_REMOTE("media_remote", "Controle de mídia")
}

enum class MouseMode(val key: String, val label: String) {
    OFF("off", "Desligado"),
    POINTER("pointer", "Ponteiro"),
    HEAD("head", "Mover cabeça"),
    CONTROLLER("controller", "Controle"),
    LOOK("look", "Olhar")
}

enum class VrMenuPosition(val key: String, val label: String) {
    BELOW("below", "Abaixo da tela"),
    ABOVE("above", "Acima da tela")
}

enum class VrMenuOpen(val key: String, val label: String) {
    LOOK("look", "Olhar"),
    LOOK_STAYS("look_stays", "Olhar (permanece)"),
    TAP("tap", "Toque")
}

enum class VrMenuSize(val key: String, val label: String) {
    S("s", "Pequeno"),
    M("m", "Médio"),
    L("l", "Grande"),
    XL("xl", "Extra grande")
}

enum class NetworkServerType(val label: String) {
    SMB("SMB2/3"),
    SFTP("SFTP"),
    WEBDAV("WebDAV"),
    JELLYFIN("Jellyfin"),
    PLEX("Plex"),
    DLNA("DLNA")
}

// Built-in browser ad/popup/overlay blocking levels (mirrors reference browser_blocking_*)
enum class AdBlockLevel(val key: String, val label: String, val summary: String) {
    OFF("off", "Desligado", "Nada é bloqueado"),
    LIGHT("light", "Leve", "Bloqueia domínios de anúncio e rastreio sem ocultar elementos"),
    BALANCED("balanced", "Equilibrado", "Bloqueia anúncios, popups e oculta caixas de anúncio"),
    STRICT("strict", "Estrito", "Padrão: inclui banners fixos, overlays invisíveis e redirecionamentos"),
    AGGRESSIVE("aggressive", "Agressivo", "Também bloqueia scripts e iframes de terceiros suspeitos")
}

data class HeadsetProfile(
    val id: String,
    val name: String,
    val lensSpacingMm: Int,
    val screenDistanceMm: Int,
    val verticalDistanceMm: Int,
    val verticalAlign: LensVerticalAlign,
    val fovDeg: Int,
    val fovPerSide: Boolean = false,
    val fovOuter: Int = 70,
    val fovInner: Int = 70,
    val fovBottom: Int = 70,
    val fovTop: Int = 70,
    val k1Milli: Int,
    val k2Milli: Int,
    val k3Milli: Int = 0
) {
    companion object {
        val presets = listOf(
            HeadsetProfile(
                id = "cardboard_2015",
                name = "Cardboard 2015 (v2)",
                lensSpacingMm = 63,
                screenDistanceMm = 39,
                verticalDistanceMm = 35,
                verticalAlign = LensVerticalAlign.CENTER,
                fovDeg = 80,
                k1Milli = 120,
                k2Milli = 40,
                k3Milli = 0
            ),
            HeadsetProfile(
                id = "cardboard_2014",
                name = "Cardboard 2014 (v1)",
                lensSpacingMm = 60,
                screenDistanceMm = 42,
                verticalDistanceMm = 35,
                verticalAlign = LensVerticalAlign.BOTTOM,
                fovDeg = 60,
                k1Milli = 441,
                k2Milli = 156,
                k3Milli = 0
            ),
            HeadsetProfile(
                id = "bobovr_z4",
                name = "BoboVR Z4 / Z6",
                lensSpacingMm = 63,
                screenDistanceMm = 38,
                verticalDistanceMm = 36,
                verticalAlign = LensVerticalAlign.CENTER,
                fovDeg = 92,
                k1Milli = 260,
                k2Milli = 140,
                k3Milli = 0
            ),
            HeadsetProfile(
                id = "homido",
                name = "Homido / VR Box",
                lensSpacingMm = 62,
                screenDistanceMm = 44,
                verticalDistanceMm = 35,
                verticalAlign = LensVerticalAlign.CENTER,
                fovDeg = 82,
                k1Milli = 300,
                k2Milli = 180,
                k3Milli = 0
            )
        )
    }
}

data class MediaFormatMemory(
    val screenType: ScreenType,
    val stereoType: StereoType,
    val eyeSwap: Boolean
)

data class LocalVideoItem(
    val id: Long,
    val uri: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val folderName: String,
    val mimeType: String
)

data class SavedSource(
    val id: String,
    val title: String,
    val url: String,
    val typeLabel: String,
    val screenType: ScreenType = ScreenType.DOME_180,
    val stereoType: StereoType = StereoType.SBS,
    val isServer: Boolean = false,
    val isQueue: Boolean = false
)

data class LastPlayedMedia(
    val uri: String,
    val title: String,
    val positionMs: Long,
    val screenType: ScreenType,
    val stereoType: StereoType
)

data class BrowserBookmark(
    val id: String,
    val title: String,
    val url: String
)

data class DetectedStream(
    val url: String,
    val label: String,
    val kind: String,
    val headers: Map<String, String> = emptyMap(),
    val likelyAd: Boolean = false,
    val capturePriority: Int = 1
)

data class BlockedRequest(
    val url: String,
    val host: String,
    val reason: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class PendingNavigation(
    val url: String,
    val reason: String,
    val likelyAd: Boolean,
    val fromPopup: Boolean
)

data class PlayerVrzSettings(
    // Playback
    val resumePlayback: Boolean = true,
    val openVideosIn: OpenVideosIn = OpenVideosIn.VR,
    val rememberMediaVrFormat: Boolean = true,
    val autoplayNext: Boolean = false,
    val autoplayCountdown: Boolean = true,
    val saveData: Boolean = false,
    val defaultSpeed: Float = 1.0f,
    val timeSkipSec: Int = 10,
    val controlsAutoHideSec: Int = 4,
    val defaultScreenType: ScreenType = ScreenType.FLAT,
    val defaultStereoType: StereoType = StereoType.MONO,
    val defaultProjection: ProjectionKind = ProjectionKind.NORMAL,
    val defaultAspect: AspectMode = AspectMode.SOURCE,
    val eyeSwap: Boolean = false,
    val anaglyphEnabled: Boolean = false,
    val anaglyphByColour: Boolean = true,

    // VR Display & Environment (Pure OLED Black default matching reference VR comfort)
    val pictureQuality: PictureQuality = PictureQuality.BALANCED,
    val vrThermalStepDown: Boolean = true,
    val environment: VrEnvironment = VrEnvironment.NONE,
    val envBrightness: Int = 100,
    val filmLight: FilmLight = FilmLight.LOW,
    val roomDim: Boolean = true,
    val backgroundPreset: BackgroundPreset = BackgroundPreset.BLACK,
    val screenZoomPercent: Int = 125,
    val screenDistanceCm: Int = 520,
    val screenCurvature: Int = 20,
    val customPanoDeg: Int = 190,
    val depth3dFrom2d: Boolean = false,
    val vrAutofocus: Boolean = false,

    // VR Menu
    val vrMenuPosition: VrMenuPosition = VrMenuPosition.BELOW,
    val vrMenuOpen: VrMenuOpen = VrMenuOpen.TAP,
    val vrMenuSize: VrMenuSize = VrMenuSize.M,
    val vrMenuDistanceM: Float = 3.0f,
    val vrMenuTiltDeg: Int = 0,
    val vrShowStatus: Boolean = false,
    val vrCornerStatus: Boolean = false,
    val vrMenuFlat3d: Boolean = false,

    // Headset & Manual Lens Calibration (gentle optics to prevent double vision / nausea)
    val headsetProfileId: String = "cardboard_2015",
    val lensDistortionEnabled: Boolean = true,
    val chromaticAberration: Int = 0,
    val lensSoftEdge: Boolean = false,
    val eyeWindowPercent: Int = 100,
    val eyeScalePercent: Int = 100,
    val eyeShiftPercent: Int = 0,
    val manualLensEnabled: Boolean = true,
    val lensSpacingMm: Int = 63,
    val lensScreenDistanceMm: Int = 39,
    val lensVerticalDistanceMm: Int = 35,
    val lensVerticalAlign: LensVerticalAlign = LensVerticalAlign.CENTER,
    val lensFovDeg: Int = 80,
    val lensFovPerSide: Boolean = false,
    val lensFovOuter: Int = 80,
    val lensFovInner: Int = 80,
    val lensFovBottom: Int = 80,
    val lensFovTop: Int = 80,
    val lensK1Milli: Int = 120,
    val lensK2Milli: Int = 40,
    val lensK3Milli: Int = 0,

    // Head Tracking & Stability
    val gyroscopeEnabled: Boolean = true,
    val invertVerticalLook: Boolean = false,
    val idleDriftCorrection: Boolean = true,
    val holdFront: Boolean = false,
    val autoRecenterSec: Int = 0,
    val trackingPreset: TrackingPreset = TrackingPreset.BALANCED,
    val posePredictionMs: Int = 30,
    val trackingSmoothing: Int = 40,
    val vrFrameLimitFps: Int = 60,
    val asyncReprojection: Boolean = true,

    // Audio & Subtitles
    val startMuted: Boolean = false,
    val audioDownmix: AudioDownmix = AudioDownmix.AUTO,
    val headphoneSurround: Boolean = false,
    val audioGainDb: Int = 0,
    val audioDelayMs: Int = 0,
    val subtitleSizePercent: Int = 100,
    val subtitleColor: SubtitleColor = SubtitleColor.WHITE,
    val subtitleBold: Boolean = false,
    val subtitleBgOpacity: Int = 0,
    val subtitleOutlinePercent: Int = 100,
    val subtitleHeightPercent: Int = 5,
    val subtitleDelayMs: Int = 0,

    // Controls, Remote & Mouse
    val useFuseGaze: Boolean = true,
    val fuseTimeoutMs: Int = 1500,
    val showCrosshair: Boolean = true,
    val showBufferingIndicator: Boolean = true,
    val tapEmptyAction: TapAction = TapAction.RECENTER,
    val doubleTapAction: TapAction = TapAction.PLAY_PAUSE,
    val longPressAction: TapAction = TapAction.MENU,
    val reducedMotion: Boolean = false,
    val highContrast: Boolean = false,
    val controllerProfile: ControllerProfile = ControllerProfile.STANDARD,
    val controllerHaptics: Boolean = true,
    val mouseMode: MouseMode = MouseMode.OFF,
    val mouseSpeedPercent: Int = 100,
    val mouseInvertY: Boolean = false,
    val mouseWheelSeekSec: Int = 10,

    // Browser, AdBlock & Downloads
    val browserHomepage: String = "https://duckduckgo.com",
    val browserTextZoom: Int = 100,
    val browserDarkenPages: Boolean = false,
    val browserClearOnExit: Boolean = false,
    val browserFindWithoutPlay: Boolean = true,
    val browserRedirectNotice: Boolean = true,
    val browserWebPageVrViews: Boolean = true,
    val browserDesktopDefault: Boolean = false,
    val browserConfirmNewPage: Boolean = true,
    val adBlockLevel: AdBlockLevel = AdBlockLevel.STRICT,
    val downloadQuotaGb: Int = 0,

    // Privacy & App Lock (100% unlocked, zero paywall)
    val privateSession: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val pinHash: String = "",
    val pinSalt: String = "",

    // Data
    val lastPlayed: LastPlayedMedia? = null,
    val sources: List<SavedSource> = emptyList(),
    val formatMemoryJson: String = "{}"
)
