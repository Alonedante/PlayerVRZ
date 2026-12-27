package io.playervrz.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.vrzDataStore: DataStore<Preferences> by preferencesDataStore(name = "playervrz_settings")

class PlayerVrzStore(private val context: Context) {

    private object K {
        val RESUME = booleanPreferencesKey("resume_playback")
        val OPEN_IN = stringPreferencesKey("open_videos_in")
        val REMEMBER_FMT = booleanPreferencesKey("remember_vr_fmt")
        val AUTOPLAY = booleanPreferencesKey("autoplay_next")
        val COUNTDOWN = booleanPreferencesKey("autoplay_countdown")
        val SAVE_DATA = booleanPreferencesKey("save_data")
        val SPEED = floatPreferencesKey("default_speed")
        val SKIP_SEC = intPreferencesKey("time_skip_sec")
        val HIDE_SEC = intPreferencesKey("controls_hide_sec")
        val SCREEN = stringPreferencesKey("default_screen")
        val STEREO = stringPreferencesKey("default_stereo")
        val PROJ = stringPreferencesKey("default_proj")
        val ASPECT = stringPreferencesKey("default_aspect")
        val EYE_SWAP = booleanPreferencesKey("eye_swap")
        val ANAGLYPH = booleanPreferencesKey("anaglyph")
        val ANAGLYPH_COLOR = booleanPreferencesKey("anaglyph_color")

        val QUALITY = stringPreferencesKey("picture_quality")
        val STEP_DOWN = booleanPreferencesKey("thermal_step_down")
        val ENV = stringPreferencesKey("vr_env")
        val ENV_BRIGHT = intPreferencesKey("env_brightness")
        val FILM_LIGHT = stringPreferencesKey("film_light")
        val ROOM_DIM = booleanPreferencesKey("room_dim")
        val BG = stringPreferencesKey("bg_hex")
        val ZOOM = intPreferencesKey("screen_zoom")
        val DIST = intPreferencesKey("screen_distance_cm")
        val CURVE = intPreferencesKey("screen_curve")
        val PANO_DEG = intPreferencesKey("custom_pano_deg")
        val DEPTH_2D3D = booleanPreferencesKey("depth_3d_from_2d")
        val AUTOFOCUS = booleanPreferencesKey("vr_autofocus")

        val MENU_POS = stringPreferencesKey("vr_menu_pos")
        val MENU_OPEN = stringPreferencesKey("vr_menu_open")
        val MENU_SIZE = stringPreferencesKey("vr_menu_size")
        val MENU_DIST = floatPreferencesKey("vr_menu_dist")
        val MENU_TILT = intPreferencesKey("vr_menu_tilt")

        val HEADSET_ID = stringPreferencesKey("headset_id")
        val DISTORTION_ON = booleanPreferencesKey("lens_distortion")
        val CHROMATIC = intPreferencesKey("chromatic_aberration")
        val SOFT_EDGE = booleanPreferencesKey("lens_soft_edge")
        val EYE_WINDOW = intPreferencesKey("eye_window_pct")
        val EYE_SCALE = intPreferencesKey("eye_scale_pct")
        val EYE_SHIFT = intPreferencesKey("eye_shift_pct")
        val SPACING_MM = intPreferencesKey("lens_spacing_mm")
        val SCREEN_DIST_MM = intPreferencesKey("lens_screen_dist_mm")
        val VERT_DIST_MM = intPreferencesKey("lens_vert_dist_mm")
        val VERT_ALIGN = stringPreferencesKey("lens_vert_align")
        val FOV_DEG = intPreferencesKey("lens_fov_deg")
        val FOV_PER_SIDE = booleanPreferencesKey("lens_fov_per_side")
        val FOV_OUTER = intPreferencesKey("lens_fov_outer")
        val FOV_INNER = intPreferencesKey("lens_fov_inner")
        val FOV_BOTTOM = intPreferencesKey("lens_fov_bottom")
        val FOV_TOP = intPreferencesKey("lens_fov_top")
        val K1 = intPreferencesKey("lens_k1")
        val K2 = intPreferencesKey("lens_k2")
        val K3 = intPreferencesKey("lens_k3")

        val GYRO = booleanPreferencesKey("gyro_enabled")
        val INVERT_VERT_LOOK = booleanPreferencesKey("invert_vertical_look")
        val DRIFT = booleanPreferencesKey("idle_drift_corr")
        val HOLD_FRONT = booleanPreferencesKey("hold_front")
        val AUTO_RECENTER = intPreferencesKey("auto_recenter_sec")
        val TRACK_PRESET = stringPreferencesKey("tracking_preset")
        val POSE_PRED = intPreferencesKey("pose_prediction_ms")
        val SMOOTH = intPreferencesKey("tracking_smoothing")
        val FPS_LIMIT = intPreferencesKey("vr_fps_limit")
        val ASYNC_REPROJ = booleanPreferencesKey("async_reprojection")

        val START_MUTED = booleanPreferencesKey("start_muted")
        val DOWNMIX = stringPreferencesKey("audio_downmix")
        val SURROUND = booleanPreferencesKey("headphone_surround")
        val GAIN_DB = intPreferencesKey("audio_gain_db")
        val AUDIO_DELAY = intPreferencesKey("audio_delay_ms")
        val SUB_SIZE = intPreferencesKey("sub_size")
        val SUB_COLOR = stringPreferencesKey("sub_color")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val SUB_BG = intPreferencesKey("sub_bg")
        val SUB_OUTLINE = intPreferencesKey("sub_outline")
        val SUB_HEIGHT = intPreferencesKey("sub_height")
        val SUB_DELAY = intPreferencesKey("sub_delay_ms")

        val USE_FUSE = booleanPreferencesKey("use_fuse")
        val FUSE_MS = intPreferencesKey("fuse_ms")
        val CROSSHAIR = booleanPreferencesKey("crosshair")
        val BUFFER_IND = booleanPreferencesKey("buffer_ind")
        val TAP_ACTION = stringPreferencesKey("tap_action")
        val DOUBLE_TAP = stringPreferencesKey("double_tap_action")
        val LONG_PRESS = stringPreferencesKey("long_press_action")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val CTRL_PROFILE = stringPreferencesKey("ctrl_profile")
        val CTRL_HAPTICS = booleanPreferencesKey("ctrl_haptics")
        val MOUSE_MODE = stringPreferencesKey("mouse_mode")
        val MOUSE_SPEED = intPreferencesKey("mouse_speed")
        val MOUSE_INV_Y = booleanPreferencesKey("mouse_inv_y")
        val MOUSE_SEEK = intPreferencesKey("mouse_seek")

        val WEB_HOME = stringPreferencesKey("browser_home")
        val WEB_ZOOM = intPreferencesKey("browser_zoom")
        val WEB_DARK = booleanPreferencesKey("browser_dark")
        val WEB_CLEAR = booleanPreferencesKey("browser_clear_exit")
        val WEB_FIND_NO_PLAY = booleanPreferencesKey("browser_find_without_play")
        val WEB_REDIRECT_NOTICE = booleanPreferencesKey("browser_redirect_notice")
        val WEB_PAGE_VR = booleanPreferencesKey("browser_web_page_vr")
        val WEB_DESKTOP = booleanPreferencesKey("browser_desktop_default")
        val WEB_CONFIRM_NEW_PAGE = booleanPreferencesKey("browser_confirm_new_page")
        val ADBLOCK_LEVEL = stringPreferencesKey("adblock_level")
        val DL_QUOTA = intPreferencesKey("dl_quota_gb")

        val PRIVATE_SESSION = booleanPreferencesKey("private_session")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val BIO_ON = booleanPreferencesKey("bio_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")

        val LAST_URI = stringPreferencesKey("last_uri")
        val LAST_TITLE = stringPreferencesKey("last_title")
        val LAST_POS = longPreferencesKey("last_pos")
        val LAST_SCREEN = stringPreferencesKey("last_screen")
        val LAST_STEREO = stringPreferencesKey("last_stereo")
        val SOURCES_JSON = stringPreferencesKey("sources_json")
        val FORMAT_MEM_JSON = stringPreferencesKey("format_mem_json")
    }

    val settingsFlow: Flow<PlayerVrzSettings> = context.vrzDataStore.data.map { p ->
        val lastUri = p[K.LAST_URI].orEmpty()
        val lastPlayed = if (lastUri.isNotBlank()) {
            LastPlayedMedia(
                uri = lastUri,
                title = p[K.LAST_TITLE].orEmpty().ifBlank { "Último vídeo" },
                positionMs = p[K.LAST_POS] ?: 0L,
                screenType = enumByKey(p[K.LAST_SCREEN], ScreenType.DOME_180) { it.key },
                stereoType = enumByKey(p[K.LAST_STEREO], StereoType.SBS) { it.key }
            )
        } else null

        PlayerVrzSettings(
            resumePlayback = p[K.RESUME] ?: true,
            openVideosIn = enumByKey(p[K.OPEN_IN], OpenVideosIn.VR) { it.key },
            rememberMediaVrFormat = p[K.REMEMBER_FMT] ?: true,
            autoplayNext = p[K.AUTOPLAY] ?: false,
            autoplayCountdown = p[K.COUNTDOWN] ?: true,
            saveData = p[K.SAVE_DATA] ?: false,
            defaultSpeed = p[K.SPEED] ?: 1.0f,
            timeSkipSec = p[K.SKIP_SEC] ?: 10,
            controlsAutoHideSec = p[K.HIDE_SEC] ?: 4,
            defaultScreenType = enumByKey(p[K.SCREEN], ScreenType.DOME_180) { it.key },
            defaultStereoType = enumByKey(p[K.STEREO], StereoType.SBS) { it.key },
            defaultProjection = enumByKey(p[K.PROJ], ProjectionKind.NORMAL) { it.key },
            defaultAspect = enumByKey(p[K.ASPECT], AspectMode.SOURCE) { it.key },
            eyeSwap = p[K.EYE_SWAP] ?: false,
            anaglyphEnabled = p[K.ANAGLYPH] ?: false,
            anaglyphByColour = p[K.ANAGLYPH_COLOR] ?: true,

            pictureQuality = enumByKey(p[K.QUALITY], PictureQuality.BALANCED) { it.key },
            vrThermalStepDown = p[K.STEP_DOWN] ?: true,
            environment = enumByKey(p[K.ENV], VrEnvironment.CINEMA) { it.key },
            envBrightness = p[K.ENV_BRIGHT] ?: 100,
            filmLight = enumByKey(p[K.FILM_LIGHT], FilmLight.LOW) { it.key },
            roomDim = p[K.ROOM_DIM] ?: true,
            backgroundPreset = enumByKey(p[K.BG], BackgroundPreset.BLACK) { it.hex },
            screenZoomPercent = p[K.ZOOM] ?: 100,
            screenDistanceCm = p[K.DIST] ?: 495,
            screenCurvature = p[K.CURVE] ?: 25,
            customPanoDeg = p[K.PANO_DEG] ?: 190,
            depth3dFrom2d = p[K.DEPTH_2D3D] ?: false,
            vrAutofocus = p[K.AUTOFOCUS] ?: false,

            vrMenuPosition = enumByKey(p[K.MENU_POS], VrMenuPosition.BELOW) { it.key },
            vrMenuOpen = enumByKey(p[K.MENU_OPEN], VrMenuOpen.TAP) { it.key },
            vrMenuSize = enumByKey(p[K.MENU_SIZE], VrMenuSize.M) { it.key },
            vrMenuDistanceM = p[K.MENU_DIST] ?: 3.0f,
            vrMenuTiltDeg = p[K.MENU_TILT] ?: 0,

            headsetProfileId = p[K.HEADSET_ID] ?: "cardboard_2015",
            lensDistortionEnabled = p[K.DISTORTION_ON] ?: true,
            chromaticAberration = p[K.CHROMATIC] ?: 0,
            lensSoftEdge = p[K.SOFT_EDGE] ?: false,
            eyeWindowPercent = p[K.EYE_WINDOW] ?: 100,
            eyeScalePercent = p[K.EYE_SCALE] ?: 100,
            eyeShiftPercent = p[K.EYE_SHIFT] ?: 0,
            lensSpacingMm = p[K.SPACING_MM] ?: 64,
            lensScreenDistanceMm = p[K.SCREEN_DIST_MM] ?: 39,
            lensVerticalDistanceMm = p[K.VERT_DIST_MM] ?: 35,
            lensVerticalAlign = enumByKey(p[K.VERT_ALIGN], LensVerticalAlign.BOTTOM) { it.key },
            lensFovDeg = p[K.FOV_DEG] ?: 70,
            lensFovPerSide = p[K.FOV_PER_SIDE] ?: false,
            lensFovOuter = p[K.FOV_OUTER] ?: 70,
            lensFovInner = p[K.FOV_INNER] ?: 70,
            lensFovBottom = p[K.FOV_BOTTOM] ?: 70,
            lensFovTop = p[K.FOV_TOP] ?: 70,
            lensK1Milli = p[K.K1] ?: 340,
            lensK2Milli = p[K.K2] ?: 550,
            lensK3Milli = p[K.K3] ?: 0,

            gyroscopeEnabled = p[K.GYRO] ?: true,
            invertVerticalLook = p[K.INVERT_VERT_LOOK] ?: false,
            idleDriftCorrection = p[K.DRIFT] ?: true,
            holdFront = p[K.HOLD_FRONT] ?: false,
            autoRecenterSec = p[K.AUTO_RECENTER] ?: 0,
            trackingPreset = enumByKey(p[K.TRACK_PRESET], TrackingPreset.BALANCED) { it.key },
            posePredictionMs = p[K.POSE_PRED] ?: 30,
            trackingSmoothing = p[K.SMOOTH] ?: 40,
            vrFrameLimitFps = p[K.FPS_LIMIT] ?: 60,
            asyncReprojection = p[K.ASYNC_REPROJ] ?: true,

            startMuted = p[K.START_MUTED] ?: false,
            audioDownmix = enumByKey(p[K.DOWNMIX], AudioDownmix.AUTO) { it.key },
            headphoneSurround = p[K.SURROUND] ?: false,
            audioGainDb = p[K.GAIN_DB] ?: 0,
            audioDelayMs = p[K.AUDIO_DELAY] ?: 0,
            subtitleSizePercent = p[K.SUB_SIZE] ?: 100,
            subtitleColor = enumByKey(p[K.SUB_COLOR], SubtitleColor.WHITE) { it.key },
            subtitleBold = p[K.SUB_BOLD] ?: false,
            subtitleBgOpacity = p[K.SUB_BG] ?: 0,
            subtitleOutlinePercent = p[K.SUB_OUTLINE] ?: 100,
            subtitleHeightPercent = p[K.SUB_HEIGHT] ?: 5,
            subtitleDelayMs = p[K.SUB_DELAY] ?: 0,

            useFuseGaze = p[K.USE_FUSE] ?: true,
            fuseTimeoutMs = p[K.FUSE_MS] ?: 1500,
            showCrosshair = p[K.CROSSHAIR] ?: true,
            showBufferingIndicator = p[K.BUFFER_IND] ?: true,
            tapEmptyAction = enumByKey(p[K.TAP_ACTION], TapAction.RECENTER) { it.key },
            doubleTapAction = enumByKey(p[K.DOUBLE_TAP], TapAction.PLAY_PAUSE) { it.key },
            longPressAction = enumByKey(p[K.LONG_PRESS], TapAction.MENU) { it.key },
            reducedMotion = p[K.REDUCED_MOTION] ?: false,
            highContrast = p[K.HIGH_CONTRAST] ?: false,
            controllerProfile = enumByKey(p[K.CTRL_PROFILE], ControllerProfile.STANDARD) { it.key },
            controllerHaptics = p[K.CTRL_HAPTICS] ?: true,
            mouseMode = enumByKey(p[K.MOUSE_MODE], MouseMode.OFF) { it.key },
            mouseSpeedPercent = p[K.MOUSE_SPEED] ?: 100,
            mouseInvertY = p[K.MOUSE_INV_Y] ?: false,
            mouseWheelSeekSec = p[K.MOUSE_SEEK] ?: 10,

            browserHomepage = p[K.WEB_HOME] ?: "https://duckduckgo.com",
            browserTextZoom = p[K.WEB_ZOOM] ?: 100,
            browserDarkenPages = p[K.WEB_DARK] ?: false,
            browserClearOnExit = p[K.WEB_CLEAR] ?: false,
            browserFindWithoutPlay = p[K.WEB_FIND_NO_PLAY] ?: true,
            browserRedirectNotice = p[K.WEB_REDIRECT_NOTICE] ?: true,
            browserWebPageVrViews = p[K.WEB_PAGE_VR] ?: true,
            browserDesktopDefault = p[K.WEB_DESKTOP] ?: false,
            browserConfirmNewPage = p[K.WEB_CONFIRM_NEW_PAGE] ?: true,
            adBlockLevel = enumByKey(p[K.ADBLOCK_LEVEL], AdBlockLevel.STRICT) { it.key },
            downloadQuotaGb = p[K.DL_QUOTA] ?: 0,

            privateSession = p[K.PRIVATE_SESSION] ?: false,
            appLockEnabled = p[K.APP_LOCK] ?: false,
            biometricEnabled = p[K.BIO_ON] ?: true,
            pinHash = p[K.PIN_HASH].orEmpty(),
            pinSalt = p[K.PIN_SALT].orEmpty(),

            lastPlayed = lastPlayed,
            sources = decodeSources(p[K.SOURCES_JSON]),
            formatMemoryJson = p[K.FORMAT_MEM_JSON] ?: "{}"
        )
    }

    suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.vrzDataStore.edit(block)
    }

    suspend fun applyHeadsetPreset(profile: HeadsetProfile) = update { p ->
        p[K.HEADSET_ID] = profile.id
        p[K.SPACING_MM] = profile.lensSpacingMm
        p[K.SCREEN_DIST_MM] = profile.screenDistanceMm
        p[K.VERT_DIST_MM] = profile.verticalDistanceMm
        p[K.VERT_ALIGN] = profile.verticalAlign.key
        p[K.FOV_DEG] = profile.fovDeg
        p[K.FOV_PER_SIDE] = profile.fovPerSide
        p[K.FOV_OUTER] = profile.fovOuter
        p[K.FOV_INNER] = profile.fovInner
        p[K.FOV_BOTTOM] = profile.fovBottom
        p[K.FOV_TOP] = profile.fovTop
        p[K.K1] = profile.k1Milli
        p[K.K2] = profile.k2Milli
        p[K.K3] = profile.k3Milli
    }

    suspend fun saveLensSettings(s: PlayerVrzSettings) = update { p ->
        p[K.HEADSET_ID] = s.headsetProfileId
        p[K.DISTORTION_ON] = s.lensDistortionEnabled
        p[K.CHROMATIC] = s.chromaticAberration.coerceIn(-60, 60)
        p[K.SOFT_EDGE] = s.lensSoftEdge
        p[K.EYE_WINDOW] = s.eyeWindowPercent.coerceIn(80, 100)
        p[K.EYE_SCALE] = s.eyeScalePercent.coerceIn(70, 100)
        p[K.EYE_SHIFT] = s.eyeShiftPercent.coerceIn(-10, 10)
        p[K.SPACING_MM] = s.lensSpacingMm.coerceIn(40, 80)
        p[K.SCREEN_DIST_MM] = s.lensScreenDistanceMm.coerceIn(20, 80)
        p[K.VERT_DIST_MM] = s.lensVerticalDistanceMm.coerceIn(20, 70)
        p[K.VERT_ALIGN] = s.lensVerticalAlign.key
        p[K.FOV_DEG] = s.lensFovDeg.coerceIn(30, 110)
        p[K.FOV_PER_SIDE] = s.lensFovPerSide
        p[K.FOV_OUTER] = s.lensFovOuter.coerceIn(30, 110)
        p[K.FOV_INNER] = s.lensFovInner.coerceIn(30, 110)
        p[K.FOV_BOTTOM] = s.lensFovBottom.coerceIn(30, 110)
        p[K.FOV_TOP] = s.lensFovTop.coerceIn(30, 110)
        p[K.K1] = s.lensK1Milli.coerceIn(-900, 900)
        p[K.K2] = s.lensK2Milli.coerceIn(-900, 900)
        p[K.K3] = s.lensK3Milli.coerceIn(-300, 300)
        p[K.ZOOM] = s.screenZoomPercent.coerceIn(50, 250)
        p[K.DIST] = s.screenDistanceCm.coerceIn(250, 800)
        p[K.CURVE] = s.screenCurvature.coerceIn(-120, 120)
        p[K.PANO_DEG] = s.customPanoDeg.coerceIn(60, 360)
        p[K.ENV] = s.environment.key
        p[K.ENV_BRIGHT] = s.envBrightness.coerceIn(0, 200)
        p[K.FILM_LIGHT] = s.filmLight.key
        p[K.ROOM_DIM] = s.roomDim
        p[K.BG] = s.backgroundPreset.hex
        p[K.QUALITY] = s.pictureQuality.key
        p[K.STEP_DOWN] = s.vrThermalStepDown
    }

    suspend fun saveAdBlockLevel(level: AdBlockLevel) = update { p ->
        p[K.ADBLOCK_LEVEL] = level.key
    }

    suspend fun saveInvertVerticalLook(invert: Boolean) = update { p ->
        p[K.INVERT_VERT_LOOK] = invert
    }

    suspend fun saveAllSettings(s: PlayerVrzSettings) = update { p ->
        p[K.RESUME] = s.resumePlayback
        p[K.OPEN_IN] = s.openVideosIn.key
        p[K.REMEMBER_FMT] = s.rememberMediaVrFormat
        p[K.AUTOPLAY] = s.autoplayNext
        p[K.COUNTDOWN] = s.autoplayCountdown
        p[K.SAVE_DATA] = s.saveData
        p[K.SPEED] = s.defaultSpeed
        p[K.SKIP_SEC] = s.timeSkipSec.coerceIn(5, 100)
        p[K.HIDE_SEC] = s.controlsAutoHideSec.coerceIn(2, 15)
        p[K.SCREEN] = s.defaultScreenType.key
        p[K.STEREO] = s.defaultStereoType.key
        p[K.PROJ] = s.defaultProjection.key
        p[K.ASPECT] = s.defaultAspect.key
        p[K.EYE_SWAP] = s.eyeSwap
        p[K.ANAGLYPH] = s.anaglyphEnabled
        p[K.ANAGLYPH_COLOR] = s.anaglyphByColour
        p[K.DEPTH_2D3D] = s.depth3dFrom2d
        p[K.AUTOFOCUS] = s.vrAutofocus
        p[K.MENU_POS] = s.vrMenuPosition.key
        p[K.MENU_OPEN] = s.vrMenuOpen.key
        p[K.MENU_SIZE] = s.vrMenuSize.key
        p[K.MENU_DIST] = s.vrMenuDistanceM.coerceIn(2f, 4.5f)
        p[K.MENU_TILT] = s.vrMenuTiltDeg.coerceIn(-45, 45)
        p[K.GYRO] = s.gyroscopeEnabled
        p[K.INVERT_VERT_LOOK] = s.invertVerticalLook
        p[K.DRIFT] = s.idleDriftCorrection
        p[K.HOLD_FRONT] = s.holdFront
        p[K.AUTO_RECENTER] = s.autoRecenterSec
        p[K.TRACK_PRESET] = s.trackingPreset.key
        p[K.POSE_PRED] = s.posePredictionMs.coerceIn(0, 60)
        p[K.SMOOTH] = s.trackingSmoothing.coerceIn(0, 100)
        p[K.FPS_LIMIT] = s.vrFrameLimitFps.coerceIn(24, 240)
        p[K.ASYNC_REPROJ] = s.asyncReprojection
        p[K.START_MUTED] = s.startMuted
        p[K.DOWNMIX] = s.audioDownmix.key
        p[K.SURROUND] = s.headphoneSurround
        p[K.GAIN_DB] = s.audioGainDb.coerceIn(-12, 12)
        p[K.AUDIO_DELAY] = s.audioDelayMs.coerceIn(-2000, 2000)
        p[K.SUB_SIZE] = s.subtitleSizePercent.coerceIn(50, 300)
        p[K.SUB_COLOR] = s.subtitleColor.key
        p[K.SUB_BOLD] = s.subtitleBold
        p[K.SUB_BG] = s.subtitleBgOpacity.coerceIn(0, 100)
        p[K.SUB_OUTLINE] = s.subtitleOutlinePercent.coerceIn(0, 300)
        p[K.SUB_HEIGHT] = s.subtitleHeightPercent.coerceIn(0, 40)
        p[K.SUB_DELAY] = s.subtitleDelayMs.coerceIn(-10000, 10000)
        p[K.USE_FUSE] = s.useFuseGaze
        p[K.FUSE_MS] = s.fuseTimeoutMs.coerceIn(500, 3000)
        p[K.CROSSHAIR] = s.showCrosshair
        p[K.BUFFER_IND] = s.showBufferingIndicator
        p[K.TAP_ACTION] = s.tapEmptyAction.key
        p[K.DOUBLE_TAP] = s.doubleTapAction.key
        p[K.LONG_PRESS] = s.longPressAction.key
        p[K.REDUCED_MOTION] = s.reducedMotion
        p[K.HIGH_CONTRAST] = s.highContrast
        p[K.CTRL_PROFILE] = s.controllerProfile.key
        p[K.CTRL_HAPTICS] = s.controllerHaptics
        p[K.MOUSE_MODE] = s.mouseMode.key
        p[K.MOUSE_SPEED] = s.mouseSpeedPercent.coerceIn(10, 300)
        p[K.MOUSE_INV_Y] = s.mouseInvertY
        p[K.MOUSE_SEEK] = s.mouseWheelSeekSec.coerceIn(1, 60)
        p[K.WEB_HOME] = s.browserHomepage
        p[K.WEB_ZOOM] = s.browserTextZoom.coerceIn(50, 250)
        p[K.WEB_DARK] = s.browserDarkenPages
        p[K.WEB_CLEAR] = s.browserClearOnExit
        p[K.WEB_FIND_NO_PLAY] = s.browserFindWithoutPlay
        p[K.WEB_REDIRECT_NOTICE] = s.browserRedirectNotice
        p[K.WEB_PAGE_VR] = s.browserWebPageVrViews
        p[K.WEB_DESKTOP] = s.browserDesktopDefault
        p[K.WEB_CONFIRM_NEW_PAGE] = s.browserConfirmNewPage
        p[K.ADBLOCK_LEVEL] = s.adBlockLevel.key
        p[K.DL_QUOTA] = s.downloadQuotaGb
        p[K.PRIVATE_SESSION] = s.privateSession
        p[K.APP_LOCK] = s.appLockEnabled
        p[K.BIO_ON] = s.biometricEnabled
        p[K.PIN_HASH] = s.pinHash
        p[K.PIN_SALT] = s.pinSalt
    }

    suspend fun saveLastPlayed(media: LastPlayedMedia) = update { p ->
        if (p[K.PRIVATE_SESSION] == true) return@update
        p[K.LAST_URI] = media.uri
        p[K.LAST_TITLE] = media.title
        p[K.LAST_POS] = media.positionMs
        p[K.LAST_SCREEN] = media.screenType.key
        p[K.LAST_STEREO] = media.stereoType.key
    }

    suspend fun rememberMediaFormat(uri: String, screen: ScreenType, stereo: StereoType, eyeSwap: Boolean) = update { p ->
        if (p[K.REMEMBER_FMT] == false) return@update
        val obj = runCatching { JSONObject(p[K.FORMAT_MEM_JSON] ?: "{}") }.getOrDefault(JSONObject())
        obj.put(uri, JSONObject().put("s", screen.key).put("t", stereo.key).put("e", eyeSwap))
        p[K.FORMAT_MEM_JSON] = obj.toString()
    }

    fun lookupMediaFormat(rawJson: String, uri: String): MediaFormatMemory? {
        return runCatching {
            val obj = JSONObject(rawJson)
            if (!obj.has(uri)) return null
            val entry = obj.getJSONObject(uri)
            MediaFormatMemory(
                screenType = enumByKey(entry.optString("s"), ScreenType.DOME_180) { it.key },
                stereoType = enumByKey(entry.optString("t"), StereoType.SBS) { it.key },
                eyeSwap = entry.optBoolean("e", false)
            )
        }.getOrNull()
    }

    suspend fun saveSources(sources: List<SavedSource>) = update { p ->
        val arr = JSONArray()
        sources.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("title", s.title)
                    .put("url", s.url)
                    .put("type", s.typeLabel)
                    .put("screen", s.screenType.key)
                    .put("stereo", s.stereoType.key)
                    .put("server", s.isServer)
                    .put("queue", s.isQueue)
            )
        }
        p[K.SOURCES_JSON] = arr.toString()
    }

    suspend fun clearHistory() = update { p ->
        p.remove(K.LAST_URI)
        p.remove(K.LAST_TITLE)
        p.remove(K.LAST_POS)
        p.remove(K.LAST_SCREEN)
        p.remove(K.LAST_STEREO)
        p.remove(K.FORMAT_MEM_JSON)
    }

    private fun decodeSources(raw: String?): List<SavedSource> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedSource(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            url = o.optString("url"),
                            typeLabel = o.optString("type", "Stream"),
                            screenType = enumByKey(o.optString("screen"), ScreenType.DOME_180) { it.key },
                            stereoType = enumByKey(o.optString("stereo"), StereoType.SBS) { it.key },
                            isServer = o.optBoolean("server", false),
                            isQueue = o.optBoolean("queue", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private inline fun <reified T : Enum<T>> enumByKey(key: String?, fallback: T, selector: (T) -> String): T {
        if (key.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { selector(it) == key } ?: fallback
    }
}
